package expo.modules.lockin

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

/**
 * Percebe qual app está aberto e barra quando a regra manda. Lê só o nome do pacote:
 * a configuração do serviço não pede acesso ao conteúdo da tela.
 */
class BloqueioService : AccessibilityService(), Nucleo.Ouvinte {
  private lateinit var nucleo: Nucleo
  private lateinit var tela: TelaBloqueio
  private val principal = Handler(Looper.getMainLooper())
  private val fundo = Executors.newSingleThreadExecutor()
  private var atual: String? = null
  private var ultimaTentativa: Pair<String, Long>? = null
  private val avisados = mutableSetOf<String>()

  private val reavaliar = Runnable { atual?.let { avaliar(it, abriu = false) } }
  private val marcar = object : Runnable {
    override fun run() {
      val e = nucleo.estado()
      if (e.espera != null || e.focoFim != null || e.pausaFim != null || e.livresAte.isNotEmpty()) nucleo.marcar()
      principal.postDelayed(this, MINUTO)
    }
  }

  private val sistema = object : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
      when (i.action) {
        Intent.ACTION_SCREEN_OFF -> { tela.esconder(); principal.removeCallbacks(reavaliar) }
        Intent.ACTION_USER_PRESENT, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
          reavaliar.run()
          Widgets.atualizar(c, FOLGA_WIDGET)
        }
        Intent.ACTION_SHUTDOWN -> nucleo.marcar()
      }
    }
  }

  override fun onServiceConnected() {
    nucleo = Nucleo.de(this)
    tela = TelaBloqueio(this, nucleo)
    instancia = this
    nucleo.retomar()
    nucleo.ouvir(this)
    val filtro = IntentFilter().apply {
      addAction(Intent.ACTION_SCREEN_OFF)
      addAction(Intent.ACTION_USER_PRESENT)
      addAction(Intent.ACTION_TIME_CHANGED)
      addAction(Intent.ACTION_TIMEZONE_CHANGED)
      addAction(Intent.ACTION_SHUTDOWN)
    }
    ContextCompat.registerReceiver(this, sistema, filtro, ContextCompat.RECEIVER_NOT_EXPORTED)
    principal.post(marcar)
    Widgets.atualizar(this)
  }

  override fun onUnbind(intent: Intent?): Boolean {
    if (instancia === this) {
      instancia = null
      nucleo.parar(this)
      tela.esconder()
      principal.removeCallbacksAndMessages(null)
      unregisterReceiver(sistema)
      fundo.shutdown()
    }
    return super.onUnbind(intent)
  }

  override fun onInterrupt() = Unit

  override fun onAccessibilityEvent(event: AccessibilityEvent) {
    if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
    val app = event.packageName?.toString() ?: return
    // A própria tela de bloqueio também gera eventos.
    if (app == packageName && tela.visivel) return
    if (!nucleo.apps.podeBloquear(app)) {
      // Teclado, barra de notificações e afins aparecem por cima sem trocar de app.
      if (app == packageName || nucleo.apps.ehInicio(app)) {
        atual = app
        principal.removeCallbacks(reavaliar)
        // Voltou para a tela inicial: é agora que os widgets ficam à vista.
        if (app != packageName) Widgets.atualizar(this, FOLGA_WIDGET)
      }
      return
    }
    val classe = event.className?.toString() ?: ""
    val ehTela = nucleo.apps.temTela(app, classe)
    // Bolhas, alças e outras janelas flutuantes não são o app em uso (ex.: a da Samsung Wallet).
    if (!ehTela && classe.startsWith("android")) return
    // Só uma tela de verdade de um app liberado (ex.: despertador) tira a tela de bloqueio da frente.
    if (tela.visivel && !ehTela) return
    val trocou = atual != app
    atual = app
    avaliar(app, abriu = trocou)
  }

  override fun mudou(eventos: List<Evento>) {
    if (tela.visivel) return
    reavaliar.run()
  }

  private fun avaliar(app: String, abriu: Boolean) {
    principal.removeCallbacks(reavaliar)
    if (nucleo.estado().regraDe(app).regra != Regra.LIMITE) return decidir(app, 0, abriu)
    fundo.execute {
      val usado = nucleo.uso.hoje().porApp[app] ?: 0
      principal.post { if (atual == app) decidir(app, usado, abriu) }
    }
  }

  private fun decidir(app: String, usoMs: Long, abriu: Boolean) {
    val motivo = nucleo.motivo(app, usoMs)
    if (motivo == null) {
      if (tela.visivel && !tela.previa) tela.esconder()
      return agendar(app, usoMs)
    }
    if (tela.visivel) return
    if (abriu) contar(app)
    // Sai do app por trás da tela, para vídeo e áudio pararem.
    tela.mostrar(app, motivo) { performGlobalAction(GLOBAL_ACTION_HOME) }
  }

  /** Alguns apps abrem várias telas seguidas; conta como uma tentativa só. */
  private fun contar(app: String) {
    val agora = SystemClock.elapsedRealtime()
    val repetida = ultimaTentativa?.let { it.first == app && agora - it.second < 5_000 } == true
    ultimaTentativa = app to agora
    if (!repetida) nucleo.registrarTentativa(app)
  }

  /** Marca a próxima checagem para o instante em que a situação do app pode mudar. */
  private fun agendar(app: String, usoMs: Long) {
    if (!nucleo.apps.podeBloquear(app)) return
    val e = nucleo.estado()
    val r = e.regraDe(app)
    val livreAte = e.livresAte[app]
    val esperas = mutableListOf<Long>()
    livreAte?.let { esperas += nucleo.faltaReal(it) }
    e.pausaFim?.let { esperas += nucleo.faltaReal(it) }
    if (e.protecao && livreAte == null) {
      if (r.regra == Regra.LIMITE) {
        val resta = r.lim * MINUTO - usoMs
        esperas += resta
        if (e.aviso) {
          if (resta > 5 * MINUTO) esperas += resta - 5 * MINUTO
          else if (avisados.add("$app ${Uso.inicioDoDia(0)}")) {
            Avisos.limitePerto(this, nucleo.apps.nome(app), ((resta + MINUTO - 1) / MINUTO).toInt())
          }
        }
      }
      val (dia, minuto) = Uso.diaEMinuto()
      Regras.minutosAteHorario(r.horarios, dia, minuto)?.let {
        esperas += it * MINUTO - System.currentTimeMillis() % MINUTO
      }
    }
    esperas.minOrNull()?.let { principal.postDelayed(reavaliar, it.coerceAtLeast(0) + 250) }
  }

  fun previa(app: String) {
    principal.post {
      val r = nucleo.estado().regraDe(app)
      val usado = nucleo.uso.hoje(10_000).porApp[app] ?: 0
      nucleo.motivo(app, if (r.regra == Regra.LIMITE) usado else 0)?.let { tela.mostrar(app, it, previa = true) }
    }
  }

  companion object {
    private const val FOLGA_WIDGET = 15_000L
    @Volatile var instancia: BloqueioService? = null
      private set
  }
}

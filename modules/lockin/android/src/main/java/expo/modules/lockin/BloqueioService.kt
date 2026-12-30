package expo.modules.lockin

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

/**
 * Percebe qual app está aberto e barra quando a regra manda. Pergunta ao Android pelo acesso ao uso,
 * e não por acessibilidade, porque apps de banco se recusam a abrir com um serviço desses ligado.
 */
class BloqueioService : Service(), Nucleo.Ouvinte {
  private lateinit var nucleo: Nucleo
  private lateinit var tela: TelaBloqueio
  private val principal = Handler(Looper.getMainLooper())
  private val fundo = Executors.newSingleThreadExecutor()
  private lateinit var vigia: Uso.Vigia
  private var acordado = false
  private var atual: String? = null
  /** O app da frente, se a regra o barrou. */
  private var barrado: String? = null
  private var ultimaTentativa: Pair<String, Long>? = null
  private val avisados = mutableSetOf<String>()

  private val reavaliar = Runnable { atual?.let { avaliar(it, abriu = false) } }
  private val conferirMeta = Runnable { atual?.let { conferirMeta(it) } }
  private val olhar: Runnable = Runnable {
    fundo.execute {
      val app = vigia.olhar()
      principal.post {
        if (!acordado) return@post
        notar(app)
        // A tela pode ter apagado e acendido durante a leitura, e isso já marcou outra.
        principal.removeCallbacks(olhar)
        principal.postDelayed(olhar, INTERVALO)
      }
    }
  }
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
        Intent.ACTION_SCREEN_OFF -> { tela.esconder(); dormir() }
        Intent.ACTION_SCREEN_ON -> acordar()
        Intent.ACTION_USER_PRESENT, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
          reavaliar.run()
          Widgets.atualizar(c, FOLGA_WIDGET)
        }
        Intent.ACTION_SHUTDOWN -> nucleo.marcar()
      }
    }
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    // Primeiro de tudo: o Android encerra o app se este aviso demorar.
    ServiceCompat.startForeground(this, Avisos.ID_ATIVO, Avisos.ativo(this),
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)
    nucleo = Nucleo.de(this)
    tela = TelaBloqueio(this, nucleo)
    vigia = nucleo.uso.Vigia()
    instancia = this
    nucleo.retomar()
    nucleo.ouvir(this)
    val filtro = IntentFilter().apply {
      addAction(Intent.ACTION_SCREEN_OFF)
      addAction(Intent.ACTION_SCREEN_ON)
      addAction(Intent.ACTION_USER_PRESENT)
      addAction(Intent.ACTION_TIME_CHANGED)
      addAction(Intent.ACTION_TIMEZONE_CHANGED)
      addAction(Intent.ACTION_SHUTDOWN)
    }
    ContextCompat.registerReceiver(this, sistema, filtro, ContextCompat.RECEIVER_NOT_EXPORTED)
    principal.post(marcar)
    if (getSystemService(PowerManager::class.java).isInteractive) acordar()
    Widgets.atualizar(this)
  }

  /** Se o Android encerrar o serviço por falta de memória, ele volta sozinho. */
  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

  override fun onDestroy() {
    instancia = null
    acordado = false
    nucleo.parar(this)
    tela.esconder()
    principal.removeCallbacksAndMessages(null)
    unregisterReceiver(sistema)
    fundo.shutdown()
    super.onDestroy()
  }

  private fun acordar() {
    if (acordado) return
    acordado = true
    principal.post(olhar)
  }

  /** Com a tela apagada não há o que vigiar, e parar poupa bateria. */
  private fun dormir() {
    acordado = false
    atual = null
    barrado = null
    principal.removeCallbacks(olhar)
    principal.removeCallbacks(reavaliar)
    principal.removeCallbacks(conferirMeta)
  }

  private fun notar(app: String?) {
    if (app == atual) {
      // Se o app barrado não saiu da frente, fechar a tela de bloqueio não pode liberá-lo.
      if (app != null && app == barrado && !tela.visivel) avaliar(app, abriu = false)
      return
    }
    atual = app
    barrado = null
    principal.removeCallbacks(reavaliar)
    principal.removeCallbacks(conferirMeta)
    if (app == null) return
    // Saiu do app sem tocar nos botões: o lembrete da meta era sobre ele.
    if (tela.lembrete != null && tela.lembrete != app) tela.esconder()
    if (app == packageName) {
      // Aberto por uma notificação, por trás da tela de bloqueio. A prévia fica: ela aparece por cima do Lock!n.
      if (tela.visivel && !tela.previa) tela.esconder()
      return
    }
    if (nucleo.apps.podeBloquear(app)) avaliar(app, abriu = true)
    // Voltou para a tela inicial: é agora que os widgets ficam à vista.
    else if (nucleo.apps.ehInicio(app)) Widgets.atualizar(this, FOLGA_WIDGET)
  }

  override fun mudou(eventos: List<Evento>) {
    if (tela.visivel && tela.lembrete == null) return
    reavaliar.run()
  }

  private fun avaliar(app: String, abriu: Boolean) {
    principal.removeCallbacks(reavaliar)
    val e = nucleo.estado()
    if (e.alvosDe(app).none { e.regraDe(it).regra == Regra.LIMITE }) return decidir(app, emptyMap(), abriu)
    fundo.execute {
      val porApp = nucleo.uso.hoje().porApp
      principal.post { if (atual == app) decidir(app, porApp, abriu) }
    }
  }

  private fun decidir(app: String, porApp: Map<String, Long>, abriu: Boolean) {
    val barreira = nucleo.barreira(app, porApp)
    barrado = app.takeIf { barreira != null }
    if (barreira == null) {
      if (tela.visivel && !tela.previa && tela.lembrete == null) tela.esconder()
      conferirMeta(app)
      return agendar(app, porApp)
    }
    // Sem a permissão, o Android recusa a janela com um erro.
    if ((tela.visivel && tela.lembrete == null) || !Settings.canDrawOverlays(this)) return
    if (abriu) contar(app)
    // Sai do app por trás da tela, para vídeo e áudio pararem.
    tela.mostrar(app, barreira) { irParaInicio() }
  }

  private fun irParaInicio() =
    startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

  /** Só com um app livre na frente: a tela de bloqueio tem prioridade sobre o lembrete. */
  private fun conferirMeta(app: String) {
    principal.removeCallbacks(conferirMeta)
    nucleo.estado().let { if (!it.avisoMeta || !it.configurado) return }
    fundo.execute {
      val usoMs = nucleo.usoDeHoje()
      principal.post { if (atual == app && barrado == null) lembrarDaMeta(app, usoMs) }
    }
  }

  private fun lembrarDaMeta(app: String, usoMs: Long) {
    val meta = nucleo.estado().meta
    val dia = Uso.chaveDoDia(0)
    principal.removeCallbacks(conferirMeta)
    principal.postDelayed(conferirMeta, Metas.falta(usoMs, meta) + 250)
    val marco = Metas.aMostrar(usoMs, meta, dia, nucleo.estado().marcoVisto) ?: return
    nucleo.registrarMarco(MarcoVisto(dia, meta, marco))
    if (tela.visivel) return
    val total = Math.round(usoMs / MINUTO.toDouble()).toInt()
    // Sem a permissão ou no meio de uma chamada, a tela vira notificação.
    if (!Metas.temTela(marco) || tela.emChamada || !Settings.canDrawOverlays(this)) return Avisos.meta(this, total, meta)
    tela.lembrar(app, total, meta) { irParaInicio() }
  }

  /** Alguns apps abrem várias telas seguidas; conta como uma tentativa só. */
  private fun contar(app: String) {
    val agora = SystemClock.elapsedRealtime()
    val repetida = ultimaTentativa?.let { it.first == app && agora - it.second < 5_000 } == true
    ultimaTentativa = app to agora
    if (!repetida) nucleo.registrarTentativa(app)
  }

  /** Marca a próxima checagem para o instante em que a situação do app pode mudar. */
  private fun agendar(app: String, porApp: Map<String, Long>) {
    if (!nucleo.apps.podeBloquear(app)) return
    val e = nucleo.estado()
    val esperas = mutableListOf<Long>()
    e.pausaFim?.let { esperas += nucleo.faltaReal(it) }
    for (alvo in e.alvosDe(app)) {
      val livreAte = e.livresAte[alvo]
      if (livreAte != null) esperas += nucleo.faltaReal(livreAte)
      else if (e.protecao) esperas += proximas(e, alvo, Regras.usoDe(e, alvo, porApp))
    }
    esperas.minOrNull()?.let { principal.postDelayed(reavaliar, it.coerceAtLeast(0) + 250) }
  }

  /** Quanto falta, em ms, para a regra do alvo pedir algo: avisar, bater o limite ou entrar num horário. */
  private fun proximas(e: Estado, alvo: String, usoMs: Long): List<Long> = buildList {
    val r = e.regraDe(alvo)
    if (r.regra == Regra.LIMITE) {
      val resta = r.lim * MINUTO - usoMs
      add(resta)
      if (e.aviso) {
        if (resta > 5 * MINUTO) add(resta - 5 * MINUTO)
        else if (avisados.add("$alvo ${Uso.inicioDoDia(0)}")) {
          Avisos.limitePerto(this@BloqueioService, e.grupo(alvo)?.nome ?: nucleo.apps.nome(alvo), ((resta + MINUTO - 1) / MINUTO).toInt())
        }
      }
    }
    val (dia, minuto) = Uso.diaEMinuto()
    Regras.minutosAteHorario(r.horarios, dia, minuto)?.let { add(it * MINUTO - System.currentTimeMillis() % MINUTO) }
  }

  fun previa(app: String) {
    principal.post {
      nucleo.barreira(app, nucleo.uso.hoje(10_000).porApp)?.let { tela.mostrar(app, it, previa = true) }
    }
  }

  companion object {
    private const val FOLGA_WIDGET = 15_000L
    private const val INTERVALO = 1_000L
    @Volatile var instancia: BloqueioService? = null
      private set

    /** Liga o bloqueio, se ainda não estiver ligado e as permissões existirem. */
    fun ligar(c: Context) {
      if (instancia != null || !Settings.canDrawOverlays(c) || !Nucleo.de(c).uso.permitido()) return
      try {
        ContextCompat.startForegroundService(c, Intent(c, BloqueioService::class.java))
      } catch (_: IllegalStateException) { /* em segundo plano o Android pode recusar; abrir o app liga */ }
    }
  }
}

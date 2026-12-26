package expo.modules.lockin

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import java.util.Calendar

/** Lê do Android quanto tempo cada app ficou aberto. */
class Uso(private val contexto: Context, private val loja: Loja) {
  private val gerente = contexto.getSystemService(UsageStatsManager::class.java)
  private var cache: Pair<Long, Sessoes.Uso>? = null
  private var historico: Map<String, Map<String, Int>>? = null

  fun permitido(): Boolean {
    val ops = contexto.getSystemService(AppOpsManager::class.java)
    @Suppress("DEPRECATION")
    val modo = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), contexto.packageName)
    return modo == AppOpsManager.MODE_ALLOWED
  }

  @Synchronized
  fun hoje(idadeMaxima: Long = 0): Sessoes.Uso {
    val agora = System.currentTimeMillis()
    cache?.takeIf { agora - it.first in 0..idadeMaxima && it.first >= inicioDoDia(0) }?.let { return it.second }
    return entre(inicioDoDia(0), agora).also { cache = agora to it }
  }

  /** Minutos por app em cada dia encerrado, por [chaveDoDia]. Completa o que falta enquanto o Android ainda tem os eventos. */
  @Synchronized
  fun historico(): Map<String, Map<String, Int>> {
    val atual = historico ?: loja.lerHistorico().also { historico = it }
    if (!permitido()) return atual
    val faltam = (DIAS_DO_ANDROID downTo 1).filter { chaveDoDia(it) !in atual }
    if (faltam.isEmpty()) return atual
    val limite = chaveDoDia(DIAS_GUARDADOS)
    val novo = atual.filterKeys { it >= limite } + faltam.associate { atras ->
      chaveDoDia(atras) to entre(inicioDoDia(atras), inicioDoDia(atras - 1)).porApp
        .mapValues { Math.round(it.value / MINUTO.toDouble()).toInt() }.filterValues { it > 0 }
    }
    loja.salvarHistorico(novo)
    historico = novo
    return novo
  }

  /** Minutos por app nos 6 dias anteriores, do mais antigo para ontem. */
  fun semana(): List<Map<String, Int>> = historico().let { h -> (6 downTo 1).map { h[chaveDoDia(it)] ?: emptyMap() } }

  private fun entre(inicio: Long, fim: Long): Sessoes.Uso {
    if (!permitido()) return Sessoes.Uso(emptyMap(), emptyMap())
    // Começa antes para pegar um app que já estava aberto na virada do dia.
    val eventos: UsageEvents? = gerente.queryEvents(inicio - 3 * 60 * MINUTO, fim)
    val registros = sequence {
      if (eventos == null) return@sequence
      val e = UsageEvents.Event()
      while (eventos.getNextEvent(e)) {
        val tipo = when (e.eventType) {
          ACTIVITY_RESUMED -> Sessoes.Tipo.ABRIU
          ACTIVITY_PAUSED -> Sessoes.Tipo.FECHOU
          SCREEN_NON_INTERACTIVE, KEYGUARD_SHOWN, DEVICE_SHUTDOWN -> Sessoes.Tipo.TELA_APAGOU
          else -> continue
        }
        yield(Sessoes.Registro(tipo, e.packageName ?: "", e.className ?: "", e.timeStamp))
      }
    }
    return Sessoes.somar(registros, inicio, fim)
  }

  companion object {
    // Valores de UsageEvents.Event; as constantes só existem a partir da API 28/29.
    private const val ACTIVITY_RESUMED = 1
    private const val ACTIVITY_PAUSED = 2
    private const val SCREEN_NON_INTERACTIVE = 16
    private const val KEYGUARD_SHOWN = 17
    private const val DEVICE_SHUTDOWN = 26

    /** O Android guarda os eventos por poucos dias. */
    const val DIAS_DO_ANDROID = 6

    private fun dia(atras: Int): Calendar = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
      add(Calendar.DAY_OF_MONTH, -atras)
    }

    fun inicioDoDia(atras: Int): Long = dia(atras).timeInMillis

    /** "2026-12-26": em ordem alfabética, fica em ordem de data. */
    fun chaveDoDia(atras: Int): String =
      dia(atras).let { "%04d-%02d-%02d".format(it[Calendar.YEAR], it[Calendar.MONTH] + 1, it[Calendar.DAY_OF_MONTH]) }

    /** Dia da semana (0 = domingo) e minuto do dia. */
    fun diaEMinuto(): Pair<Int, Int> = Calendar.getInstance().let {
      it[Calendar.DAY_OF_WEEK] - 1 to it[Calendar.HOUR_OF_DAY] * 60 + it[Calendar.MINUTE]
    }
  }
}

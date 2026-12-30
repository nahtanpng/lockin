package expo.modules.lockin

/** O último lembrete da meta que já apareceu. Trocar a meta ou virar o dia recomeça a conta. */
data class MarcoVisto(val dia: String, val meta: Int, val marco: Int)

/**
 * Quando lembrar da meta do dia. Um marco é a distância até ela em minutos de uso: negativo antes, positivo depois.
 * É só lembrete: nada aqui bloqueia nem libera um app.
 */
object Metas {
  private const val PERTO = -10
  private const val ALEM = 10
  private const val REPETE = 30
  private val ATE_A_META = listOf(-30, PERTO, 0)

  /** Os outros marcos são só notificação. */
  fun temTela(marco: Int) = marco == PERTO || marco >= ALEM

  /** O último marco alcançado, ou nulo se a meta ainda está longe. */
  fun alcancado(usoMs: Long, meta: Int): Int? {
    val alem = usoMs - meta * MINUTO
    if (alem >= ALEM * MINUTO) return ALEM + ((alem / MINUTO - ALEM) / REPETE).toInt() * REPETE
    return possiveis(meta).lastOrNull { alem >= it * MINUTO }
  }

  /** O marco a mostrar agora. Se vários passaram juntos, só o último; nulo se ele já apareceu hoje. */
  fun aMostrar(usoMs: Long, meta: Int, dia: String, visto: MarcoVisto?): Int? {
    val marco = alcancado(usoMs, meta) ?: return null
    val jaViu = visto != null && visto.dia == dia && visto.meta == meta && visto.marco >= marco
    return marco.takeUnless { jaViu }
  }

  /** Quanto uso falta, em ms, para o próximo marco. */
  fun falta(usoMs: Long, meta: Int): Long {
    val atual = alcancado(usoMs, meta)
    val proximo = if (atual != null && atual >= ALEM) atual + REPETE
      else possiveis(meta).firstOrNull { atual == null || it > atual } ?: ALEM
    return (meta + proximo) * MINUTO - usoMs
  }

  /** Com a meta em 30 minutos, o primeiro marco cairia antes de o dia começar. */
  private fun possiveis(meta: Int) = ATE_A_META.filter { meta + it > 0 }
}

package expo.modules.lockin

const val BLOCOS = 96
const val BLOCO = 15 * MINUTO

/** Cálculo puro do uso a partir dos eventos do sistema. */
object Sessoes {
  enum class Tipo { ABRIU, FECHOU, TELA_APAGOU }
  data class Registro(val tipo: Tipo, val app: String, val tela: String, val quando: Long)

  class Uso(val porApp: Map<String, Long>, val blocos: Map<String, LongArray>)

  /**
   * A última tela que abriu e ainda não fechou, a partir da que já estava na frente.
   * Reler eventos já vistos dá o mesmo resultado, então as leituras podem se sobrepor.
   */
  fun frente(antes: Registro?, registros: Sequence<Registro>): Registro? = registros.fold(antes) { atual, r ->
    when (r.tipo) {
      Tipo.ABRIU -> r
      Tipo.FECHOU -> atual?.takeUnless { it.app == r.app && it.tela == r.tela }
      Tipo.TELA_APAGOU -> null
    }
  }

  /** Soma o tempo em primeiro plano entre `inicio` e `fim`. */
  fun somar(registros: Sequence<Registro>, inicio: Long, fim: Long): Uso {
    val porApp = HashMap<String, Long>()
    val blocos = HashMap<String, LongArray>()
    var app: String? = null
    var tela = ""
    var desde = 0L

    fun fechar(quando: Long) {
      val atual = app ?: return
      app = null
      var t = maxOf(desde, inicio)
      val ate = minOf(quando, fim)
      if (ate <= t) return
      porApp[atual] = (porApp[atual] ?: 0) + (ate - t)
      val dele = blocos.getOrPut(atual) { LongArray(BLOCOS) }
      while (t < ate) {
        val i = ((t - inicio) / BLOCO).toInt()
        val corte = minOf(ate, inicio + (i + 1) * BLOCO)
        dele[i.coerceAtMost(BLOCOS - 1)] += corte - t
        t = corte
      }
    }

    for (r in registros) when (r.tipo) {
      Tipo.ABRIU -> {
        if (app != r.app) { fechar(r.quando); app = r.app; desde = r.quando }
        tela = r.tela
      }
      // Uma tela que fecha depois de outra do mesmo app abrir não encerra a sessão.
      Tipo.FECHOU -> if (app == r.app && tela == r.tela) fechar(r.quando)
      Tipo.TELA_APAGOU -> fechar(r.quando)
    }
    fechar(fim)
    return Uso(porApp, blocos)
  }
}

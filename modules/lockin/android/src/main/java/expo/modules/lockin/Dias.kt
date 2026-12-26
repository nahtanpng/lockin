package expo.modules.lockin

/** Quantos dias de histórico ficam guardados. */
const val DIAS_GUARDADOS = 60

/** Um dia encerrado: minutos de tela, a meta que valia nele e as tentativas de abrir app bloqueado. */
data class Dia(val total: Int, val meta: Int, val tentativas: Int) {
  val naMeta get() = total <= meta
}

/** Contas puras sobre os dias. As listas vão do dia mais recente para o mais antigo. */
object Dias {
  /** Dias seguidos dentro da meta, contados de ontem para trás. Passar da meta hoje zera; um dia sem registro encerra. */
  fun sequencia(anteriores: List<Dia?>, minutosHoje: Int, meta: Int): Int =
    if (minutosHoje > meta) 0 else anteriores.takeWhile { it != null && it.naMeta }.size
}

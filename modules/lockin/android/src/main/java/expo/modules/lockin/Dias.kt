package expo.modules.lockin

import java.util.Calendar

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

  /** Posição na semana que começa na segunda (0) e termina no domingo (6). `dia` tem 0 = domingo. */
  fun posicao(dia: Int) = (dia + 6) % 7

  /**
   * Minutos a mais (ou a menos) que na semana anterior, só nos dias já encerrados das duas:
   * comparar um dia pela metade com um inteiro sempre pareceria melhora. Nulo se faltar algum dia.
   */
  fun diferenca(atual: List<Dia?>, anterior: List<Dia?>, encerrados: Int): Int? {
    if (encerrados == 0) return null
    val pares = (0 until encerrados).map { (atual.getOrNull(it) ?: return null) to (anterior.getOrNull(it) ?: return null) }
    return pares.sumOf { (a, b) -> a.total - b.total }
  }

  /** O próximo domingo às 20h, depois de `agora`. */
  fun proximoResumo(agora: Calendar): Long = (agora.clone() as Calendar).run {
    set(Calendar.HOUR_OF_DAY, 20); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    while (this[Calendar.DAY_OF_WEEK] != Calendar.SUNDAY || timeInMillis <= agora.timeInMillis) add(Calendar.DAY_OF_MONTH, 1)
    timeInMillis
  }
}

/** Uma semana de segunda a domingo. Dias sem registro ou que ainda não chegaram são nulos. */
class Semana(
  val dias: List<Dia?>,
  /** Quantos já terminaram. */
  val encerrados: Int,
  val diferenca: Int?,
  /** Minutos por app na semana toda, do maior para o menor. */
  val apps: List<Pair<App, Int>>,
) {
  val total get() = dias.sumOf { it?.total ?: 0 }
  val comRegistro get() = dias.count { it != null }
  val naMeta get() = dias.count { it?.naMeta == true }
  val tentativas get() = dias.sumOf { it?.tentativas ?: 0 }
}

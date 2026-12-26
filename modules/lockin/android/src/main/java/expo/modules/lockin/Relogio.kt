package expo.modules.lockin

/**
 * Tempo próprio do Lock!n, em ms. Anda com o relógio interno do aparelho, então mudar a hora não
 * adianta nenhuma contagem. Após reiniciar, continua do último ponto salvo.
 */
class Relogio(
  private val ligadoHa: () -> Long,
  private val inicializacao: Int,
  salvo: Ponto?,
) {
  /** `base` é o tempo do Lock!n quando o aparelho estava ligado há `ref` ms. */
  data class Ponto(val base: Long, val ref: Long, val inicializacao: Int, val fator: Int = 1)

  private var ponto: Ponto = when {
    salvo == null -> Ponto(0, ligadoHa(), inicializacao)
    salvo.inicializacao == inicializacao && salvo.ref <= ligadoHa() -> salvo
    else -> Ponto(salvo.base, 0, inicializacao, salvo.fator)
  }

  val fator get() = ponto.fator

  fun agora(): Long = ponto.base + (ligadoHa() - ponto.ref) * ponto.fator

  fun marcar(): Ponto {
    ponto = Ponto(agora(), ligadoHa(), inicializacao, ponto.fator)
    return ponto
  }

  fun acelerar(fator: Int) {
    ponto = marcar().copy(fator = fator)
  }

  /** Quanto falta, em ms reais, para o instante chegar. */
  fun faltaReal(instante: Long): Long = ((instante - agora()).coerceAtLeast(0) + ponto.fator - 1) / ponto.fator
}

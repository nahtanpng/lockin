package expo.modules.lockin

import expo.modules.lockin.Sessoes.Registro
import expo.modules.lockin.Sessoes.Tipo.*
import org.junit.Assert.*
import org.junit.Test

class TempoTest {
  @Test fun `relogio continua do ponto salvo apos reiniciar`() {
    var ligado = 1_000L
    val r = Relogio({ ligado }, 1, null)
    assertEquals(0L, r.agora())
    ligado += 10 * MINUTO
    val ponto = r.marcar()
    ligado += 5 * MINUTO
    assertEquals(15 * MINUTO, r.agora())
    // Mesmo processo morto e reaberto, sem reiniciar o aparelho: nada se perde.
    assertEquals(15 * MINUTO, Relogio({ ligado }, 1, ponto).agora())
    // Aparelho reiniciado há 2 s: conta a partir do último ponto salvo.
    assertEquals(10 * MINUTO + 2_000, Relogio({ 2_000L }, 2, ponto).agora())
  }

  @Test fun `modo rapido nao da salto e converte a falta em tempo real`() {
    var ligado = 0L
    val r = Relogio({ ligado }, 1, null)
    ligado = MINUTO
    r.acelerar(60)
    assertEquals(MINUTO, r.agora())
    ligado += 1_000
    assertEquals(2 * MINUTO, r.agora())
    assertEquals(1_000L, r.faltaReal(3 * MINUTO))
    assertEquals(0L, r.faltaReal(0))
  }

  private fun somar(vararg r: Registro, inicio: Long = 0, fim: Long = 1440 * MINUTO) = Sessoes.somar(r.asSequence(), inicio, fim)

  @Test fun `troca de tela dentro do app nao quebra a sessao`() {
    val u = somar(
      Registro(ABRIU, "a", "1", 0), Registro(ABRIU, "a", "2", 5 * MINUTO), Registro(FECHOU, "a", "1", 5 * MINUTO + 10),
      Registro(FECHOU, "a", "2", 20 * MINUTO),
    )
    assertEquals(20 * MINUTO, u.porApp["a"])
    assertEquals(15 * MINUTO, u.blocos["a"]!![0])
    assertEquals(5 * MINUTO, u.blocos["a"]!![1])
  }

  @Test fun `tela apagada encerra e outro app substitui`() {
    val u = somar(
      Registro(ABRIU, "a", "1", 0), Registro(ABRIU, "b", "1", 2 * MINUTO), Registro(FECHOU, "a", "1", 2 * MINUTO + 5),
      Registro(TELA_APAGOU, "", "", 3 * MINUTO), Registro(FECHOU, "b", "1", 50 * MINUTO),
    )
    assertEquals(2 * MINUTO, u.porApp["a"])
    assertEquals(MINUTO, u.porApp["b"])
  }

  @Test fun `sessao cortada na meia-noite e ainda aberta no fim`() {
    val u = somar(Registro(ABRIU, "a", "1", 0), inicio = 10 * MINUTO, fim = 12 * MINUTO)
    assertEquals(2 * MINUTO, u.porApp["a"])
  }

  @Test fun `textos da tela de bloqueio`() {
    val h = Horario(22 * 60, 7 * 60 + 30, setOf(1))
    assertEquals("X está bloqueado das 22h às 7h30. Você tentou abrir 1 vez hoje.", Textos.bloqueio("X", Motivo.NoHorario(h), 30, 1, 0))
    assertEquals("Você já usou os 1h05 de X de hoje. Você tentou abrir 2 vezes hoje.", Textos.bloqueio("X", Motivo.Limite, 65, 2, 0))
  }
}

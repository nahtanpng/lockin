package expo.modules.lockin

import expo.modules.lockin.Sessoes.Registro
import expo.modules.lockin.Sessoes.Tipo.*
import org.junit.Assert.*
import org.junit.Test

class TempoTest {
  @Test fun `sequencia conta de ontem para tras e zera ao passar da meta`() {
    val bom = Dia(100, 120, 0)
    val ruim = Dia(200, 120, 3)
    assertEquals(2, Dias.sequencia(listOf(bom, bom, ruim, bom), 50, 120))
    assertEquals(0, Dias.sequencia(listOf(bom, bom), 121, 120))
    assertEquals(2, Dias.sequencia(listOf(bom, bom, null, bom), 120, 120))
    assertEquals(0, Dias.sequencia(emptyList(), 0, 120))
    // Cada dia usa a meta que valia nele: aumentar a de hoje não conserta o passado.
    assertEquals(0, Dias.sequencia(listOf(ruim), 50, 600))
    assertEquals(1, Dias.sequencia(listOf(Dia(0, 120, 0)), 0, 120))
  }

  @Test fun `semana compara so os dias encerrados das duas`() {
    fun d(total: Int) = Dia(total, 120, 1)
    val passada = List(7) { d(100) }
    val atual = listOf(d(80), d(130), d(5), null, null, null, null)
    assertEquals(10, Dias.diferenca(atual, passada, 2))
    assertNull(Dias.diferenca(atual, passada, 0))
    assertNull(Dias.diferenca(atual, listOf(null) + passada.drop(1), 2))
    assertNull(Dias.diferenca(listOf(null) + atual.drop(1), passada, 2))
    assertEquals(listOf(6, 0, 5), listOf(0, 1, 6).map(Dias::posicao))

    val s = Semana(atual, 2, 10, emptyList())
    assertEquals(listOf(215, 3, 2, 3), listOf(s.total, s.comRegistro, s.naMeta, s.tentativas))
    assertEquals("2 de 3 dias na meta. 10 min a mais que na semana passada.", Textos.semana(s))
    assertEquals("2 de 3 dias na meta. 1h05 a menos que na semana passada, até sábado.", Textos.semana(Semana(atual, 6, -65, emptyList())))
    assertEquals("2 de 3 dias na meta.", Textos.semana(Semana(atual, 0, null, emptyList())))
  }

  @Test fun `resumo cai no proximo domingo as 20h`() {
    fun em(dia: Int, hora: Int) = java.util.GregorianCalendar(2026, 11, dia, hora, 0)
    val domingo = em(27, 20).timeInMillis
    assertEquals(domingo, Dias.proximoResumo(em(26, 23)))
    assertEquals(domingo, Dias.proximoResumo(em(27, 19)))
    assertEquals(java.util.GregorianCalendar(2027, 0, 3, 20, 0).timeInMillis, Dias.proximoResumo(em(27, 20)))
  }

  @Test fun `dias sobrevivem ao JSON`() {
    val dias = mapOf("2026-12-25" to Dia(100, 120, 2), "2026-12-26" to Dia(0, 240, 0))
    assertEquals(dias, Json.dias(org.json.JSONObject(Json.dias(dias).toString())))
  }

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

  @Test fun `app da frente e o ultimo que abriu e nao fechou`() {
    fun frente(antes: Registro?, vararg r: Registro) = Sessoes.frente(antes, r.asSequence())
    val a1 = Registro(ABRIU, "a", "1", 0)
    val a2 = Registro(ABRIU, "a", "2", 5)
    val b = Registro(ABRIU, "b", "1", 10)
    val fechaA1 = Registro(FECHOU, "a", "1", 6)
    assertEquals(a2, frente(null, a1, a2, fechaA1))
    assertEquals(b, frente(a2, b, Registro(FECHOU, "a", "2", 11)))
    assertNull(frente(a1, fechaA1))
    assertNull(frente(a1, Registro(TELA_APAGOU, "", "", 7)))
    assertEquals(a1, frente(a1))
    // Leituras sobrepostas: reler o fim não muda nada.
    assertEquals(a2, frente(frente(null, a1, a2, fechaA1), a2, fechaA1))
    assertNull(frente(frente(a1, fechaA1), fechaA1))
  }

  @Test fun `textos da tela de bloqueio`() {
    val h = Horario(22 * 60, 7 * 60 + 30, setOf(1))
    assertEquals("X está bloqueado das 22h às 7h30. Você tentou abrir 1 vez hoje.", Textos.bloqueio("X", null, Motivo.NoHorario(h), 30, 1, 0))
    assertEquals("Você já usou os 1h05 de X de hoje. Você tentou abrir 2 vezes hoje.", Textos.bloqueio("X", null, Motivo.Limite, 65, 2, 0))
    assertTrue(Textos.bloqueio("Vídeos", "Redes", Motivo.Limite, 45, 0, 0).startsWith("Você já usou os 45 min de Redes de hoje."))
    assertTrue(Textos.bloqueio("Vídeos", "Redes", Motivo.Bloqueado, 45, 0, 0).startsWith("Vídeos está bloqueado pelo grupo Redes."))
  }
}

package expo.modules.lockin

import org.junit.Assert.*
import org.junit.Test

class RegrasTest {
  private val noite = Horario(22 * 60, 7 * 60, setOf(0, 1, 2, 3, 4, 5, 6))
  private val manha = Horario(9 * 60, 12 * 60, setOf(1, 2, 3, 4, 5))
  private val app = "com.exemplo"

  private fun com(r: RegraApp, base: Estado = Estado()) = base.copy(apps = mapOf(app to r))
  private fun mudar(e: Estado, m: Mudanca, agora: Long = 0, daTela: Boolean = false, id: String = app) =
    Regras.mudar(e, id, "Exemplo", m, daTela, agora)

  @Test fun `horario comum respeita dia e limites`() {
    assertNotNull(Regras.horarioAtivo(listOf(manha), 1, 9 * 60))
    assertNull(Regras.horarioAtivo(listOf(manha), 1, 12 * 60))
    assertNull(Regras.horarioAtivo(listOf(manha), 6, 10 * 60))
  }

  @Test fun `horario que cruza a meia-noite pertence ao dia em que comeca`() {
    val sexta = Horario(22 * 60, 7 * 60, setOf(5))
    assertNotNull(Regras.horarioAtivo(listOf(sexta), 5, 23 * 60))
    assertNotNull(Regras.horarioAtivo(listOf(sexta), 6, 6 * 60 + 59))
    assertNull(Regras.horarioAtivo(listOf(sexta), 6, 7 * 60))
    assertNull(Regras.horarioAtivo(listOf(sexta), 5, 6 * 60))
    // Sábado à noite vira a semana para o domingo.
    assertNotNull(Regras.horarioAtivo(listOf(Horario(22 * 60, 7 * 60, setOf(6))), 0, 60))
  }

  @Test fun `cobertura concorda com horario ativo em todos os minutos da semana`() {
    val lista = listOf(manha, Horario(22 * 60, 7 * 60, setOf(5, 6)))
    val c = Regras.cobertura(lista)
    for (d in 0..6) for (m in 0 until 1440) assertEquals(Regras.horarioAtivo(lista, d, m) != null, c[d * 1440 + m])
  }

  @Test fun `minutos ate o proximo horario`() {
    assertEquals(60, Regras.minutosAteHorario(listOf(manha), 1, 8 * 60))
    assertEquals(0, Regras.minutosAteHorario(listOf(manha), 1, 10 * 60))
    assertEquals(1440 + 9 * 60, Regras.minutosAteHorario(listOf(manha), 0, 0))
    assertNull(Regras.minutosAteHorario(emptyList(), 0, 0))
  }

  @Test fun `so afrouxar conta como afrouxar`() {
    val lim30 = RegraApp(Regra.LIMITE, 30, listOf(noite))
    assertTrue(Regras.afrouxa(lim30, lim30.copy(lim = 45)))
    assertFalse(Regras.afrouxa(lim30, lim30.copy(lim = 15)))
    assertFalse(Regras.afrouxa(lim30, lim30.copy(regra = Regra.BLOQUEADO)))
    assertTrue(Regras.afrouxa(lim30, lim30.copy(regra = Regra.LIVRE)))
    assertTrue(Regras.afrouxa(lim30, lim30.copy(horarios = emptyList())))
    assertFalse(Regras.afrouxa(lim30, lim30.copy(horarios = listOf(noite, manha))))
    assertTrue(Regras.afrouxa(lim30, lim30.copy(horarios = listOf(noite.copy(ate = 6 * 60)))))
    // Trocar dois horários por um que cobre os dois não afrouxa.
    val partes = listOf(Horario(540, 600, setOf(1)), Horario(600, 660, setOf(1)))
    assertFalse(Regras.afrouxa(RegraApp(horarios = partes), RegraApp(horarios = listOf(Horario(540, 660, setOf(1))))))
  }

  @Test fun `motivo segue a ordem do design`() {
    val e = com(RegraApp(Regra.LIMITE, 30, listOf(manha)))
    assertNull(Regras.motivo(e, app, 29 * MINUTO, 1, 8 * 60, 0))
    assertEquals(Motivo.Limite, Regras.motivo(e, app, 30 * MINUTO, 1, 10 * 60, 0))
    assertEquals(Motivo.NoHorario(manha), Regras.motivo(e, app, 0, 1, 10 * 60, 0))
    assertEquals(Motivo.Bloqueado, Regras.motivo(com(RegraApp(Regra.BLOQUEADO)), app, 0, 1, 0, 0))
    assertNull(Regras.motivo(e.copy(protecao = false), app, 30 * MINUTO, 1, 10 * 60, 0))
    assertNull(Regras.motivo(e.copy(livresAte = mapOf(app to 10L)), app, 30 * MINUTO, 1, 10 * 60, 9))
    assertNotNull(Regras.motivo(e.copy(livresAte = mapOf(app to 10L)), app, 30 * MINUTO, 1, 10 * 60, 10))
  }

  @Test fun `apertar vale na hora e afrouxar espera 30 minutos`() {
    val aperta = mudar(Estado(), Mudanca(regra = Regra.BLOQUEADO))
    assertEquals(Resultado.APLICADA, aperta.resultado)
    val pede = mudar(aperta.estado, Mudanca(regra = Regra.LIVRE), agora = 1000)
    assertEquals(Resultado.ESPERA, pede.resultado)
    assertEquals(Regra.BLOQUEADO, pede.estado.regraDe(app).regra)

    val cedo = Regras.liberar(pede.estado, 1000 + DURACAO_ESPERA - 1)
    assertEquals(Resultado.RECUSADA, cedo.resultado)
    assertEquals(Resultado.RECUSADA, Regras.liberar15(pede.estado, 1000 + DURACAO_ESPERA - 1).resultado)
    val hora = Regras.liberar(pede.estado, 1000 + DURACAO_ESPERA)
    assertEquals(Regra.LIVRE, hora.estado.regraDe(app).regra)
    assertNull(hora.estado.espera)
  }

  @Test fun `uma espera por vez, sem reiniciar a contagem`() {
    val e = Estado(apps = mapOf(app to RegraApp(Regra.BLOQUEADO), "outro" to RegraApp(Regra.BLOQUEADO)))
    val primeira = mudar(e, Mudanca(regra = Regra.LIVRE), agora = 5).estado
    assertEquals(Resultado.OCUPADA, mudar(primeira, Mudanca(regra = Regra.LIVRE), agora = 9, id = "outro").resultado)
    val repetida = mudar(primeira, Mudanca(regra = Regra.LIVRE), agora = 9)
    assertEquals(Resultado.ESPERA, repetida.resultado)
    assertEquals(5L, repetida.estado.espera!!.inicio)
  }

  @Test fun `liberar 15 minutos volta sozinho`() {
    val e = mudar(com(RegraApp(Regra.BLOQUEADO)), Mudanca(regra = Regra.LIVRE)).estado
    val livre = Regras.liberar15(e, DURACAO_ESPERA).estado
    assertNull(Regras.motivo(livre, app, 0, 1, 0, DURACAO_ESPERA))
    val (depois, eventos) = Regras.avancar(livre, DURACAO_ESPERA + DURACAO_LIVRE)
    assertEquals(listOf(Evento.BloqueadoDeNovo(app)), eventos)
    assertEquals(Motivo.Bloqueado, Regras.motivo(depois, app, 0, 1, 0, DURACAO_ESPERA + DURACAO_LIVRE))
  }

  @Test fun `quinze minutos so quando o pedido era abrir agora`() {
    fun pode(m: Mudanca, daTela: Boolean = false, id: String = app) = Regras.podeQuinze(Espera(id, "", m, daTela, 0))
    assertTrue(pode(Mudanca(regra = Regra.LIVRE)))
    assertFalse(pode(Mudanca(regra = Regra.LIMITE, lim = 45)))
    assertFalse(pode(Mudanca(horarios = emptyList())))
    assertTrue(pode(Mudanca(horarios = emptyList()), daTela = true))
    assertTrue(pode(Mudanca(), id = ALVO_TUDO))
    assertFalse(pode(Mudanca(), id = ALVO_FOCO))
  }

  @Test fun `decisao vence depois de 30 minutos parada`() {
    val e = mudar(com(RegraApp(Regra.BLOQUEADO)), Mudanca(regra = Regra.LIVRE)).estado
    val (pronta, avisos) = Regras.avancar(e, DURACAO_ESPERA)
    assertEquals(listOf(Evento.EsperaPronta), avisos)
    assertTrue(Regras.avancar(pronta, DURACAO_ESPERA + 1).second.isEmpty())
    val fim = DURACAO_ESPERA + VALIDADE_DECISAO
    assertEquals(Resultado.RECUSADA, Regras.liberar(pronta, fim).resultado)
    val (vencida, eventos) = Regras.avancar(pronta, fim)
    assertNull(vencida.espera)
    assertEquals(listOf(Evento.EsperaExpirada), eventos)
  }

  @Test fun `protecao desliga so com espera, e a pausa volta`() {
    val pedido = Regras.desligarProtecao(Estado(), 0)
    assertTrue(pedido.estado.protecao)
    val pausada = Regras.liberar15(pedido.estado, DURACAO_ESPERA).estado
    assertFalse(pausada.protecao)
    val (volta, eventos) = Regras.avancar(pausada, DURACAO_ESPERA + DURACAO_LIVRE)
    assertTrue(volta.protecao)
    assertEquals(listOf(Evento.ProtecaoDeVolta), eventos)
    assertFalse(Regras.liberar(pedido.estado, DURACAO_ESPERA).estado.protecao)
  }

  @Test fun `timer nao recomeca, soma ate 60 e leva a espera junto ao acabar`() {
    val e = Regras.comecarFoco(Estado(), 45, 0).estado
    assertEquals(Resultado.RECUSADA, Regras.comecarFoco(e, 1, 0).resultado)
    assertEquals(50 * MINUTO, Regras.somarFoco(e, 0).estado.focoFim)
    assertEquals(60 * MINUTO, Regras.somarFoco(e.copy(focoFim = 58 * MINUTO), 0).estado.focoFim)
    val pedido = Regras.encerrarFoco(e, 0)
    assertEquals(Resultado.ESPERA, pedido.resultado)
    assertNotNull(pedido.estado.focoFim)
    val (fim, _) = Regras.avancar(pedido.estado.copy(espera = pedido.estado.espera!!.copy(avisada = true)), 45 * MINUTO)
    assertNull(fim.focoFim)
    assertNull(fim.espera)
  }

  @Test fun `horario invalido e recusado`() {
    assertEquals(Resultado.RECUSADA, mudar(Estado(), Mudanca(horarios = listOf(Horario(60, 60, setOf(1))))).resultado)
    assertEquals(Resultado.RECUSADA, mudar(Estado(), Mudanca(horarios = listOf(Horario(60, 90, emptySet())))).resultado)
  }

  @Test fun `proximo instante e o menor futuro`() {
    val e = Estado(focoFim = 50, livresAte = mapOf(app to 20L), pausaFim = 5)
    assertEquals(20L, Regras.proximoInstante(e, 10))
    assertNull(Regras.proximoInstante(Estado(), 0))
  }

  @Test fun `estado sobrevive ao JSON`() {
    val e = Estado(
      apps = mapOf(app to RegraApp(Regra.LIMITE, 45, listOf(noite, manha))),
      livresAte = mapOf(app to 99L),
      espera = Espera(app, "Exemplo", Mudanca(horarios = listOf(manha)), true, 7, true),
      focoFim = 1, protecao = false, pausaFim = 2, meta = 90, aviso = false, tema = "claro", configurado = true,
      tentativas = listOf(Tentativa(app, 123)),
    )
    assertEquals(e, Json.estado(org.json.JSONObject(Json.estado(e).toString())))
    assertEquals(Estado(), Json.estado(org.json.JSONObject(Json.estado(Estado()).toString())))
  }
}

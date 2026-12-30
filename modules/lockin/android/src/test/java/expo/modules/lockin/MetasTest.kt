package expo.modules.lockin

import org.junit.Assert.*
import org.junit.Test

class MetasTest {
  private fun em(minutos: Int, meta: Int = 120) = Metas.alcancado(minutos * MINUTO, meta)
  private fun falta(minutos: Int, meta: Int = 120) = Metas.falta(minutos * MINUTO, meta) / MINUTO
  private fun mostrar(minutos: Int, visto: MarcoVisto?, meta: Int = 120, dia: String = "2026-12-30") =
    Metas.aMostrar(minutos * MINUTO, meta, dia, visto)

  @Test fun `marcos antes e depois da meta`() {
    assertNull(em(89))
    assertEquals(listOf(-30, -30, -10, -10, 0, 0), listOf(90, 109, 110, 119, 120, 129).map { em(it) })
    assertEquals(listOf(10, 10, 40, 70), listOf(130, 159, 160, 190).map { em(it) })
    assertNull(Metas.alcancado(90 * MINUTO - 1, 120))
    assertEquals(0, Metas.alcancado(130 * MINUTO - 1, 120))
  }

  @Test fun `so perto e depois da meta tem tela`() {
    assertEquals(listOf(-10, 10, 40), listOf(-30, -10, 0, 10, 40).filter(Metas::temTela))
  }

  @Test fun `meta de 30 minutos pula o primeiro aviso`() {
    assertNull(em(0, meta = 30))
    assertEquals(20L, falta(0, meta = 30))
    assertEquals(-10, em(20, meta = 30))
  }

  @Test fun `falta leva sempre ao marco seguinte`() {
    assertEquals(listOf(90L, 1L, 20L, 10L, 10L, 30L, 1L), listOf(0, 89, 90, 110, 120, 130, 159).map { falta(it) })
    var uso = 0L
    val vistos = mutableListOf<Int>()
    while (vistos.size < 7) {
      uso += Metas.falta(uso, 120)
      vistos += Metas.alcancado(uso, 120)!!
    }
    assertEquals(listOf(-30, -10, 0, 10, 40, 70, 100), vistos)
  }

  @Test fun `cada marco aparece uma vez por dia e por meta`() {
    val visto = MarcoVisto("2026-12-30", 120, 10)
    assertNull(mostrar(80, null))
    assertEquals(10, mostrar(135, null)) // passou por vários de uma vez: só o último
    assertNull(mostrar(135, visto))
    assertEquals(40, mostrar(160, visto))
    assertEquals(10, mostrar(135, visto, dia = "2026-12-31"))
    assertEquals(-30, mostrar(135, visto, meta = 150))
  }

  @Test fun `estado guarda o marco e aceita regras salvas antes dele`() {
    val e = Estado(avisoMeta = false, marcoVisto = MarcoVisto("2026-12-30", 120, -10))
    val json = Json.estado(e)
    assertEquals(e, Json.estado(org.json.JSONObject(json.toString())))
    json.remove("avisoMeta")
    json.remove("marcoVisto")
    assertEquals(Estado(), Json.estado(json))
  }

  @Test fun `textos do lembrete`() {
    assertEquals("Faltam 30 min para a meta de hoje", Textos.lembrete(90, 120))
    assertEquals("Falta 1 min para a meta de hoje", Textos.lembrete(119, 120))
    assertEquals("Você chegou à meta de hoje", Textos.lembrete(120, 120))
    assertEquals("1h10 além da meta de hoje", Textos.lembrete(190, 120))
    assertEquals("1h50 de tela hoje, meta de 2h.", Textos.totalDeHoje(110, 120))
  }
}

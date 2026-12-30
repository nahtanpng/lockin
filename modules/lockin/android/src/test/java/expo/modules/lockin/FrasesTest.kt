package expo.modules.lockin

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class FrasesTest {
  private val cheio = DadosDaFrase(total = 1439, meta = 720, tentativas = 142, sequencia = 60, nome = "Nome de vinte letras", usoApp = 1439)
  private val folga = DadosDaFrase(total = 0, meta = 719, tentativas = 0, sequencia = 0)

  @Test fun `todas cabem e nenhuma se repete`() {
    val todas = (Frases.todas(cheio) + Frases.todas(folga)).distinct()
    assertTrue(todas.size >= 40)
    todas.forEach { assertTrue("$it (${it.length})", it.length <= Frases.MAXIMO) }
    assertEquals(Frases.todas(cheio).size, Frases.todas(cheio).toSet().size)
  }

  @Test fun `sem dados nao cita numero`() {
    val nada = DadosDaFrase(total = 0, meta = 5, tentativas = 1, sequencia = 1, nome = "X", usoApp = 9)
    repeat(300) {
      assertFalse(Frases.doBloqueio(nada, Random(it)).contains("X já levou"))
      assertFalse(Frases.daHora(nada, it.toLong()).contains("meta"))
    }
  }

  @Test fun `bloqueio nao repete a anterior e usa os numeros as vezes`() {
    val sorteio = Random(1)
    var anterior: String? = null
    val vistas = mutableSetOf<String>()
    repeat(500) {
      val f = Frases.doBloqueio(cheio, sorteio, anterior)
      assertNotEquals(anterior, f)
      vistas += f
      anterior = f
    }
    assertTrue(vistas.any { "23h59" in it } && vistas.size > 30)
  }

  @Test fun `frase da meta nao repete a anterior`() {
    for (passou in listOf(true, false)) {
      var anterior: String? = null
      repeat(100) { anterior = Frases.daMeta(passou, Random(it), anterior).also { f -> assertNotEquals(anterior, f) } }
    }
  }

  @Test fun `widget mantem a frase na hora mesmo com o uso andando`() {
    for (hora in 0L..200L) {
      val a = Frases.daHora(DadosDaFrase(100, 240, 0, 0), hora)
      val b = Frases.daHora(DadosDaFrase(101, 240, 1, 0), hora)
      assertEquals(a.replace(Regex("\\d+(h\\d*)?( min)?"), "#"), b.replace(Regex("\\d+(h\\d*)?( min)?"), "#"))
    }
    assertTrue((0L..200L).map { Frases.daHora(cheio, it) }.toSet().size > 15)
  }

  @Test fun `nome comprido vira este app`() {
    val d = DadosDaFrase(0, 5, 0, 0, nome = "Um nome de aplicativo comprido demais", usoApp = 20)
    assertTrue("Este app já levou 20 min do seu dia." in Frases.todas(d))
  }
}

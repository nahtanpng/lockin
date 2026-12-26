package expo.modules.lockin

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Desenha os widgets de verdade, sem celular, com dados inventados. As imagens ficam em
 * `build/widgets`; as `previa_*` são as do seletor de widgets (`npm run previas` copia para `res`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetTest {
  private val densidade = 3f
  private val pasta = File("build/widgets").apply { mkdirs() }

  private fun resumo(minutos: Int = 134, meta: Int = 180, tema: String = "escuro", permitido: Boolean = true, apps: List<AppUsado> = usados, sequencia: Int = 4): Resumo {
    val blocos = FloatArray(BLOCOS)
    mapOf(28 to 6f, 29 to 12f, 33 to 4f, 36 to 9f, 48 to 15f, 49 to 14f, 50 to 8f, 60 to 5f, 66 to 11f, 70 to 15f, 71 to 15f, 72 to 13f, 74 to 7f).forEach { (i, v) -> blocos[i] = v }
    return Resumo(permitido, minutos, meta, blocos, 75, setOf(52, 53, 62), apps, tema, 3, sequencia, 0, 7)
  }

  private fun desenho(tema: String) = DesenhoWidget(densidade, Visual.cores(tema), { Typeface.createFromFile("../../../assets/fonts/$it.ttf") }) { id ->
    Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also { b ->
      Canvas(b).drawRoundRect(0f, 0f, 96f, 96f, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.HSVToColor(floatArrayOf(id.hashCode().mod(360).toFloat(), 0.55f, 0.8f)) })
    }
  }

  private fun px(dp: Int) = (dp * densidade).toInt()

  private fun salvar(nome: String, b: Bitmap, tema: String) {
    val pronto = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
    Canvas(pronto).apply {
      drawRoundRect(0f, 0f, b.width.toFloat(), b.height.toFloat(), px(24).toFloat(), px(24).toFloat(), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Visual.cores(tema).fundo })
      drawBitmap(b, 0f, 0f, null)
    }
    File(pasta, "$nome.png").outputStream().use { pronto.compress(Bitmap.CompressFormat.PNG, 100, it) }
  }

  private fun cores(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }.toSet()

  @Test fun `desenha todos os tamanhos e estados`() {
    for (tema in listOf("escuro", "claro")) {
      val d = desenho(tema)
      salvar("hoje_2x2_$tema", d.hoje(px(165), px(180), resumo(tema = tema)), tema)
      salvar("frase_4x1_$tema", d.frase(px(345), px(82), resumo(tema = tema)), tema)
      salvar("apps_4x2_$tema", d.apps(px(345), px(180), resumo(258, 120, tema)), tema)
    }
    val d = desenho("escuro")
    salvar("hoje_grande", d.hoje(px(345), px(380), resumo(258, 120)), "escuro")
    salvar("apps_grande", d.apps(px(345), px(380), resumo()), "escuro")
    salvar("apps_estreito", d.apps(px(200), px(180), resumo()), "escuro")
    salvar("sem_uso", d.apps(px(345), px(180), resumo(0, 120, apps = emptyList())), "escuro")
    salvar("sem_acesso", d.hoje(px(165), px(180), resumo(permitido = false)), "escuro")
    salvar("minimo", d.hoje(px(110), px(110), resumo(1439, 30)), "escuro")
    salvar("frase_2x1", d.frase(px(165), px(82), resumo(sequencia = 0)), "escuro")
    salvar("frase_sem_acesso", d.frase(px(345), px(82), resumo(permitido = false)), "escuro")
    salvar("previa_frase", d.frase(px(345), px(82), resumo()), "escuro")
    salvar("previa_hoje", d.hoje(px(165), px(180), resumo()), "escuro")
    salvar("previa_apps", d.apps(px(345), px(165), resumo()), "escuro")
  }

  @Test fun `bloco de tentativa e uso acima da meta usam o acento`() {
    val azul = Visual.cores("escuro").acento
    assertTrue(azul in cores(desenho("escuro").hoje(px(165), px(165), resumo())))
  }

  @Test fun `nao quebra em tamanhos absurdos`() {
    for ((l, a) in listOf(1 to 1, 40 to 400, 1600 to 60)) {
      desenho("escuro").hoje(l, a, resumo())
      desenho("escuro").apps(l, a, resumo())
      desenho("escuro").frase(l, a, resumo())
    }
  }

  @Test fun `textos da meta e do leitor de tela`() {
    assertEquals("meta 2h", Textos.metaCurta(120, 120))
    assertEquals("+2h18", Textos.metaCurta(258, 120))
    assertEquals("4h18 de tela hoje, 2h18 além da meta.", Textos.widget(resumo(258, 120, apps = emptyList())))
    assertEquals("2h14 de tela hoje, meta de 3h. Vídeos 58 min, Mensagens 31 min.", Textos.widget(resumo(apps = usados.take(2))))
    assertEquals("2h14 hoje, 4 dias seguidos na meta", Textos.rodape(resumo()))
    assertEquals("2h14 hoje", Textos.rodape(resumo(sequencia = 0)))
    assertEquals(Textos.SEM_ACESSO, Textos.widget(resumo(permitido = false)))
  }

  private companion object {
    val usados = listOf(
      AppUsado("videos", "Vídeos", 58f, true), AppUsado("mensagens", "Mensagens", 31f, false), AppUsado("mapa", "Mapa", 22f, false),
      AppUsado("musica", "Música e podcasts da semana", 15f, false), AppUsado("fotos", "Fotos", 8f, false),
    )
  }
}

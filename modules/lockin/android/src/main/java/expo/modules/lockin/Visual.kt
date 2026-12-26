package expo.modules.lockin

import android.content.Context
import android.graphics.Typeface

/** Cores e fontes do que é desenhado sem o React. Os valores são os de `src/global.css`. */
object Visual {
  const val PRETO = 0xFF0B0B0B.toInt()
  const val OFF_WHITE = 0xFFF4F1EA.toInt()
  const val PRUSSIA = 0xFF003153.toInt()
  const val PRUSSIA_CLARO = 0xFF4890C2.toInt()

  class Cores(val fundo: Int, val texto: Int, val mudo: Int, val linha: Int, val baixo: Int, val acento: Int)

  private val escuro = Cores(PRETO, OFF_WHITE, 0xFFA09C93.toInt(), 0xFF45433F.toInt(), 0xFF1F1E1C.toInt(), PRUSSIA_CLARO)
  private val claro = Cores(OFF_WHITE, PRETO, 0xFF5E5A52.toInt(), 0xFFC8C2B4.toInt(), 0xFFE5E0D4.toInt(), PRUSSIA)
  fun cores(tema: String) = if (tema == "claro") claro else escuro

  private val fontes = HashMap<String, Typeface>()

  @Synchronized
  fun fonte(c: Context, nome: String): Typeface =
    fontes.getOrPut(nome) { Typeface.createFromAsset(c.assets, "fonts/$nome.ttf") }
}

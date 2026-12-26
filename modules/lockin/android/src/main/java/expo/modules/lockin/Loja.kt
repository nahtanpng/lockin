package expo.modules.lockin

import android.annotation.SuppressLint
import android.content.Context
import org.json.JSONObject

/** Guarda o estado, o ponto do relógio e os totais diários. */
class Loja(contexto: Context) {
  private val prefs = contexto.getSharedPreferences("lockin", Context.MODE_PRIVATE)

  fun lerEstado(): Estado = prefs.getString("estado", null)?.let { Json.estado(JSONObject(it)) } ?: Estado()

  fun lerPonto(): Relogio.Ponto? = prefs.getString("relogio", null)?.let { Json.ponto(JSONObject(it)) }

  // commit: uma regra salva precisa sobreviver se o processo morrer logo em seguida.
  @SuppressLint("ApplySharedPref")
  fun salvar(estado: Estado, ponto: Relogio.Ponto) {
    prefs.edit().putString("estado", Json.estado(estado).toString())
      .putString("relogio", Json.ponto(ponto).toString()).commit()
  }

  fun salvarPonto(ponto: Relogio.Ponto) =
    prefs.edit().putString("relogio", Json.ponto(ponto).toString()).apply()

  fun lerDias(): Map<String, Dia> = prefs.getString("dias", null)?.let { Json.dias(JSONObject(it)) } ?: emptyMap()

  fun salvarDias(dias: Map<String, Dia>) = prefs.edit().putString("dias", Json.dias(dias).toString()).apply()

  fun lerHistorico(): Map<String, Map<String, Int>> {
    val o = JSONObject(prefs.getString("historico", "{}")!!)
    return o.keys().asSequence().associateWith { dia ->
      val apps = o.getJSONObject(dia)
      apps.keys().asSequence().associateWith { apps.getInt(it) }
    }
  }

  fun salvarHistorico(h: Map<String, Map<String, Int>>) =
    prefs.edit().putString("historico", JSONObject(h.mapValues { JSONObject(it.value) }).toString()).apply()
}

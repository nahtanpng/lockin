package expo.modules.lockin

import org.json.JSONArray
import org.json.JSONObject

/** Leitura e escrita do estado em JSON, usada no disco e na ponte com o JavaScript. */
object Json {
  fun horarios(lista: List<Horario>) = JSONArray(lista.map { h ->
    JSONObject().put("de", h.de).put("ate", h.ate).put("dias", JSONArray(h.dias.sorted()))
  })

  fun horarios(a: JSONArray): List<Horario> = a.objetos().map { o ->
    val dias = o.getJSONArray("dias")
    Horario(o.getInt("de"), o.getInt("ate"), (0 until dias.length()).map { dias.getInt(it) }.toSet())
  }

  fun mudanca(m: Mudanca) = JSONObject().apply {
    m.regra?.let { put("regra", it.name) }
    m.lim?.let { put("lim", it) }
    m.horarios?.let { put("horarios", horarios(it)) }
    if (m.por.isNotEmpty()) put("por", JSONArray(m.por))
    if (m.tirar.isNotEmpty()) put("tirar", JSONArray(m.tirar))
  }

  fun mudanca(o: JSONObject) = Mudanca(
    regra = if (o.has("regra")) Regra.valueOf(o.getString("regra")) else null,
    lim = if (o.has("lim")) o.getInt("lim") else null,
    horarios = o.optJSONArray("horarios")?.let { horarios(it) },
    por = o.textos("por"),
    tirar = o.textos("tirar"),
  )

  fun estado(e: Estado) = JSONObject().apply {
    put("apps", JSONObject().also { apps ->
      e.apps.filterValues { !it.padrao }.forEach { (id, r) ->
        apps.put(id, JSONObject().put("regra", r.regra.name).put("lim", r.lim).put("horarios", horarios(r.horarios)))
      }
    })
    put("livresAte", JSONObject(e.livresAte))
    e.espera?.let {
      put("espera", JSONObject().put("id", it.id).put("nome", it.nome).put("para", mudanca(it.para))
        .put("daTela", it.daTela).put("inicio", it.inicio).put("avisada", it.avisada))
    }
    e.focoFim?.let { put("focoFim", it) }
    e.pausaFim?.let { put("pausaFim", it) }
    put("protecao", e.protecao).put("meta", e.meta).put("aviso", e.aviso).put("resumo", e.resumo).put("tema", e.tema).put("configurado", e.configurado)
    put("avisoMeta", e.avisoMeta)
    e.marcoVisto?.let { put("marcoVisto", JSONObject().put("dia", it.dia).put("meta", it.meta).put("marco", it.marco)) }
    put("tentativas", JSONArray(e.tentativas.map { JSONObject().put("app", it.app).put("quando", it.quando) }))
    put("grupos", JSONArray(e.grupos.map { JSONObject().put("id", it.id).put("nome", it.nome).put("membros", JSONArray(it.membros)) }))
  }

  fun estado(o: JSONObject): Estado {
    val apps = o.getJSONObject("apps")
    val livres = o.getJSONObject("livresAte")
    return Estado(
      apps = apps.keys().asSequence().associateWith { id ->
        val r = apps.getJSONObject(id)
        RegraApp(Regra.valueOf(r.getString("regra")), r.getInt("lim"), horarios(r.getJSONArray("horarios")))
      },
      livresAte = livres.keys().asSequence().associateWith { livres.getLong(it) },
      espera = o.optJSONObject("espera")?.let {
        Espera(it.getString("id"), it.getString("nome"), mudanca(it.getJSONObject("para")),
          it.getBoolean("daTela"), it.getLong("inicio"), it.getBoolean("avisada"))
      },
      focoFim = o.longOuNulo("focoFim"),
      protecao = o.getBoolean("protecao"),
      pausaFim = o.longOuNulo("pausaFim"),
      meta = o.getInt("meta"),
      aviso = o.getBoolean("aviso"),
      resumo = o.optBoolean("resumo", true),
      // Não existiam na versão 1.3.
      avisoMeta = o.optBoolean("avisoMeta", true),
      marcoVisto = o.optJSONObject("marcoVisto")?.let { MarcoVisto(it.getString("dia"), it.getInt("meta"), it.getInt("marco")) },
      tema = o.getString("tema"),
      configurado = o.optBoolean("configurado"),
      tentativas = o.getJSONArray("tentativas").objetos().map { Tentativa(it.getString("app"), it.getLong("quando")) },
      // Não existia na versão 1.1.
      grupos = o.optJSONArray("grupos")?.objetos().orEmpty().map { Grupo(it.getString("id"), it.getString("nome"), it.textos("membros")) },
    )
  }

  fun dias(d: Map<String, Dia>) = JSONObject(d.mapValues { (_, v) ->
    JSONObject().put("total", v.total).put("meta", v.meta).put("tentativas", v.tentativas)
  })

  fun dias(o: JSONObject): Map<String, Dia> = o.keys().asSequence().associateWith { dia ->
    o.getJSONObject(dia).let { Dia(it.getInt("total"), it.getInt("meta"), it.getInt("tentativas")) }
  }

  fun ponto(p: Relogio.Ponto) = JSONObject().put("base", p.base).put("ref", p.ref)
    .put("inicializacao", p.inicializacao).put("fator", p.fator)

  fun ponto(o: JSONObject) =
    Relogio.Ponto(o.getLong("base"), o.getLong("ref"), o.getInt("inicializacao"), o.getInt("fator"))

  private fun JSONArray.objetos() = (0 until length()).map { getJSONObject(it) }
  private fun JSONObject.textos(chave: String): Set<String> =
    optJSONArray(chave)?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet()
  private fun JSONObject.longOuNulo(chave: String) = if (has(chave)) getLong(chave) else null
}

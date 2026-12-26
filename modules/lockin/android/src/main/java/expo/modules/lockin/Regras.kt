package expo.modules.lockin

private const val DIA = 1440
private const val SEMANA = 7 * DIA

/** Regras puras do Lock!n. Quem afrouxa espera; quem aperta não. */
object Regras {
  data class Saida(val estado: Estado, val resultado: Resultado)

  fun horarioAtivo(horarios: List<Horario>, dia: Int, minuto: Int): Horario? = horarios.find { h ->
    if (h.de < h.ate) {
      dia in h.dias && minuto >= h.de && minuto < h.ate
    } else {
      (dia in h.dias && minuto >= h.de) || ((dia + 6) % 7 in h.dias && minuto < h.ate)
    }
  }

  fun cobertura(horarios: List<Horario>): BooleanArray {
    val minutos = BooleanArray(SEMANA)
    for (h in horarios) for (dia in h.dias) {
      val duracao = (h.ate - h.de + DIA) % DIA
      for (i in 0 until duracao) minutos[(dia * DIA + h.de + i) % SEMANA] = true
    }
    return minutos
  }

  /** Minutos até algum horário começar a valer, ou nulo se não houver nenhum. */
  fun minutosAteHorario(horarios: List<Horario>, dia: Int, minuto: Int): Int? {
    if (horarios.isEmpty()) return null
    val coberto = cobertura(horarios)
    return (0 until SEMANA).firstOrNull { coberto[(dia * DIA + minuto + it) % SEMANA] }
  }

  fun afrouxa(atual: RegraApp, nova: RegraApp): Boolean {
    if (nova.regra < atual.regra) return true
    if (nova.regra == Regra.LIMITE && atual.regra == Regra.LIMITE && nova.lim > atual.lim) return true
    val antes = cobertura(atual.horarios)
    val depois = cobertura(nova.horarios)
    return antes.indices.any { antes[it] && !depois[it] }
  }

  /** Por que o app está barrado agora, sem contar o timer. Nulo se estiver livre. */
  fun motivo(e: Estado, app: String, usoMs: Long, dia: Int, minuto: Int, agora: Long): Motivo? {
    if (!e.protecao || (e.livresAte[app] ?: 0) > agora) return null
    val r = e.regraDe(app)
    if (r.regra == Regra.BLOQUEADO) return Motivo.Bloqueado
    if (r.regra == Regra.LIMITE && usoMs >= r.lim * MINUTO) return Motivo.Limite
    return horarioAtivo(r.horarios, dia, minuto)?.let { Motivo.NoHorario(it) }
  }

  fun mudar(e: Estado, app: String, nome: String, m: Mudanca, daTela: Boolean, agora: Long): Saida {
    if (m.horarios?.any { !it.valido } == true) return Saida(e, Resultado.RECUSADA)
    val atual = e.regraDe(app)
    val nova = m.em(atual)
    if (e.protecao && afrouxa(atual, nova)) return pedir(e, Espera(app, nome, m, daTela, agora))
    // Só mexer em horário não encerra uma liberação temporária em curso.
    val livres = if (m.regra != null) e.livresAte - app else e.livresAte
    return Saida(e.copy(apps = e.apps + (app to nova), livresAte = livres), Resultado.APLICADA)
  }

  fun desligarProtecao(e: Estado, agora: Long): Saida {
    if (!e.protecao) return Saida(e, Resultado.APLICADA)
    return pedir(e, Espera(ALVO_TUDO, "proteção", Mudanca(), false, agora))
  }

  fun encerrarFoco(e: Estado, agora: Long): Saida {
    if (e.focoFim == null) return Saida(e, Resultado.RECUSADA)
    if (!e.protecao) return Saida(e.copy(focoFim = null), Resultado.APLICADA)
    return pedir(e, Espera(ALVO_FOCO, "timer", Mudanca(), false, agora))
  }

  private fun pedir(e: Estado, nova: Espera): Saida = when (e.espera?.id) {
    null -> Saida(e.copy(espera = nova), Resultado.ESPERA)
    nova.id -> Saida(e, Resultado.ESPERA)
    else -> Saida(e, Resultado.OCUPADA)
  }

  fun ligarProtecao(e: Estado) = e.copy(protecao = true, pausaFim = null)

  fun cancelar(e: Estado) = e.copy(espera = null)

  fun liberar(e: Estado, agora: Long): Saida {
    val esp = e.espera?.takeIf { it.pronta(agora) && !it.expirada(agora) } ?: return Saida(e, Resultado.RECUSADA)
    val base = e.copy(espera = null)
    val novo = when (esp.id) {
      ALVO_TUDO -> base.copy(protecao = false, pausaFim = null)
      ALVO_FOCO -> base.copy(focoFim = null)
      else -> base.copy(apps = e.apps + (esp.id to esp.para.em(e.regraDe(esp.id))), livresAte = e.livresAte - esp.id)
    }
    return Saida(novo, Resultado.APLICADA)
  }

  /** Liberar por 15 minutos só faz sentido quando o pedido era abrir o app agora. */
  fun podeQuinze(esp: Espera) = when {
    esp.id == ALVO_TUDO -> true
    esp.id == ALVO_FOCO -> false
    esp.para.regra == Regra.LIMITE -> false
    esp.para.regra == null -> esp.daTela
    else -> true
  }

  fun liberar15(e: Estado, agora: Long): Saida {
    val esp = e.espera?.takeIf { it.pronta(agora) && !it.expirada(agora) && podeQuinze(it) }
      ?: return Saida(e, Resultado.RECUSADA)
    val fim = agora + DURACAO_LIVRE
    val base = e.copy(espera = null)
    val novo = if (esp.id == ALVO_TUDO) base.copy(protecao = false, pausaFim = fim)
    else base.copy(livresAte = e.livresAte + (esp.id to fim))
    return Saida(novo, Resultado.APLICADA)
  }

  fun comecarFoco(e: Estado, minutos: Int, agora: Long): Saida {
    if (e.focoFim != null || minutos !in 1..60) return Saida(e, Resultado.RECUSADA)
    return Saida(e.copy(focoFim = agora + minutos * MINUTO), Resultado.APLICADA)
  }

  fun somarFoco(e: Estado, agora: Long): Saida {
    val fim = e.focoFim ?: return Saida(e, Resultado.RECUSADA)
    return Saida(e.copy(focoFim = minOf(agora + 60 * MINUTO, fim + 5 * MINUTO)), Resultado.APLICADA)
  }

  /** Encerra o que venceu. Chamado antes de qualquer leitura ou decisão. */
  fun avancar(e: Estado, agora: Long): Pair<Estado, List<Evento>> {
    var s = e
    val eventos = mutableListOf<Evento>()
    if (s.focoFim?.let { it <= agora } == true) {
      s = s.copy(focoFim = null, espera = s.espera?.takeIf { it.id != ALVO_FOCO })
      eventos += Evento.FocoConcluido
    }
    if (s.pausaFim?.let { it <= agora } == true) {
      s = s.copy(pausaFim = null, protecao = true)
      eventos += Evento.ProtecaoDeVolta
    }
    val vencidos = s.livresAte.filterValues { it <= agora }.keys
    if (vencidos.isNotEmpty()) {
      s = s.copy(livresAte = s.livresAte - vencidos)
      eventos += vencidos.map { Evento.BloqueadoDeNovo(it) }
    }
    s.espera?.let { esp ->
      if (esp.expirada(agora)) {
        s = s.copy(espera = null)
        eventos += Evento.EsperaExpirada
      } else if (esp.pronta(agora) && !esp.avisada) {
        s = s.copy(espera = esp.copy(avisada = true))
        eventos += Evento.EsperaPronta
      }
    }
    return s to eventos
  }

  /** Próximo instante em que [avancar] terá algo a fazer. */
  fun proximoInstante(e: Estado, agora: Long): Long? = buildList {
    e.focoFim?.let { add(it) }
    e.pausaFim?.let { add(it) }
    addAll(e.livresAte.values)
    e.espera?.let {
      add(it.inicio + DURACAO_ESPERA)
      add(it.inicio + DURACAO_ESPERA + VALIDADE_DECISAO)
    }
  }.filter { it > agora }.minOrNull()
}

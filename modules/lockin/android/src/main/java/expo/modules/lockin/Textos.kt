package expo.modules.lockin

/** Textos que o nativo mostra sem o JavaScript. Os formatos são os mesmos de `src/lib/formato.ts`. */
object Textos {
  fun dur(minutos: Int): String {
    val h = minutos / 60
    val m = minutos % 60
    return if (h == 0) "$m min" else if (m == 0) "${h}h" else "${h}h%02d".format(m)
  }

  fun hora(minuto: Int): String {
    val m = minuto % 60
    return if (m == 0) "${minuto / 60}h" else "${minuto / 60}h%02d".format(m)
  }

  const val SEM_ACESSO = "Toque para permitir o acesso ao uso."
  const val SEM_USO = "Nenhum app usado hoje ainda."

  fun meta(total: Int, meta: Int) = if (total <= meta) "meta de ${dur(meta)}" else "${dur(total - meta)} além da meta"
  fun metaCurta(total: Int, meta: Int) = if (total <= meta) "meta ${dur(meta)}" else "+${dur(total - meta)}"

  /** Título do lembrete da meta. Usa os minutos de agora, que podem já ter passado um pouco do marco. */
  fun lembrete(total: Int, meta: Int): String {
    val falta = meta - total
    return if (falta > 0) "${if (falta == 1) "Falta" else "Faltam"} ${dur(falta)} para a meta de hoje"
      else if (falta == 0) "Você chegou à meta de hoje"
      else "${dur(-falta)} além da meta de hoje"
  }

  fun totalDeHoje(total: Int, meta: Int) = "${dur(total)} de tela hoje, ${meta(total, meta)}."

  /** Corpo da notificação de domingo. */
  fun semana(s: Semana): String {
    val meta = "${s.naMeta} de ${s.comRegistro} ${if (s.comRegistro == 1) "dia" else "dias"} na meta."
    val d = s.diferenca ?: return meta
    val comparado = if (d == 0) "Igual à semana passada" else "${dur(Math.abs(d))} a ${if (d < 0) "menos" else "mais"} que na semana passada"
    return "$meta $comparado${if (s.encerrados == 6) ", até sábado" else ""}."
  }

  /** Linha pequena do widget de frase. */
  fun rodape(r: Resumo): String {
    if (!r.permitido) return SEM_ACESSO
    val dias = if (r.sequencia == 0) "" else ", ${r.sequencia} ${if (r.sequencia == 1) "dia" else "dias seguidos"} na meta"
    return "${dur(r.minutos)} hoje$dias"
  }

  /** O que o leitor de tela fala no lugar da imagem do widget. */
  fun widget(r: Resumo): String {
    if (!r.permitido) return SEM_ACESSO
    val total = totalDeHoje(r.minutos, r.meta)
    if (r.apps.isEmpty()) return total
    return total + r.apps.take(6).joinToString(", ", " ", ".") { "${it.nome} ${dur(Math.round(it.minutos))}" }
  }

  fun faixa(h: Horario) = "${hora(h.de)} às ${hora(h.ate)}"

  /** `grupo`: nome do grupo, quando é a regra dele que barra. */
  fun bloqueio(nome: String, grupo: String?, motivo: Motivo, lim: Int, tentativas: Int, focoMin: Int): String {
    val por = if (grupo == null) "" else " pelo grupo $grupo"
    val causa = when (motivo) {
      is Motivo.NoHorario -> "$nome está bloqueado$por das ${faixa(motivo.horario)}."
      Motivo.Limite -> "Você já usou os ${dur(lim)} de ${grupo ?: nome} de hoje."
      Motivo.Bloqueado -> "$nome está bloqueado$por."
      Motivo.Foco -> "O timer está ligado por mais ${dur(focoMin)}."
    }
    val vezes = if (tentativas == 0) "" else " Você tentou abrir $tentativas ${if (tentativas > 1) "vezes" else "vez"} hoje."
    return causa + vezes
  }
}

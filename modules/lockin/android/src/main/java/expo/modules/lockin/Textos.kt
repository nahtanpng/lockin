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

  fun faixa(h: Horario) = "${hora(h.de)} às ${hora(h.ate)}"

  fun bloqueio(nome: String, motivo: Motivo, lim: Int, tentativas: Int, focoMin: Int): String {
    val causa = when (motivo) {
      is Motivo.NoHorario -> "$nome está bloqueado das ${faixa(motivo.horario)}."
      Motivo.Limite -> "Você já usou os ${dur(lim)} de $nome de hoje."
      Motivo.Bloqueado -> "$nome está bloqueado."
      Motivo.Foco -> "O timer está ligado por mais ${dur(focoMin)}."
    }
    val vezes = if (tentativas == 0) "" else " Você tentou abrir $tentativas ${if (tentativas > 1) "vezes" else "vez"} hoje."
    return causa + vezes
  }
}

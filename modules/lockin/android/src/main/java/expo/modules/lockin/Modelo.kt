package expo.modules.lockin

const val MINUTO = 60_000L
const val DURACAO_ESPERA = 30 * MINUTO
const val VALIDADE_DECISAO = 30 * MINUTO
const val DURACAO_LIVRE = 15 * MINUTO

/** Alvos de espera que não são apps. */
const val ALVO_TUDO = "tudo"
const val ALVO_FOCO = "foco"
/** Começo do id de um grupo. O hífen garante que nunca coincide com um pacote. */
const val PREFIXO_GRUPO = "grupo-"

/** Em ordem de rigor: a comparação de `ordinal` diz se uma troca afrouxa. */
enum class Regra { LIVRE, LIMITE, BLOQUEADO }

/** Minutos desde a meia-noite; dias de 0 (dom) a 6 (sáb). Se `ate <= de`, termina no dia seguinte. */
data class Horario(val de: Int, val ate: Int, val dias: Set<Int>) {
  val valido get() = de in 0..1439 && ate in 0..1439 && de != ate && dias.isNotEmpty() && dias.all { it in 0..6 }
}

data class RegraApp(
  val regra: Regra = Regra.LIVRE,
  val lim: Int = 30,
  val horarios: List<Horario> = emptyList(),
) {
  val padrao get() = regra == Regra.LIVRE && horarios.isEmpty()
}

/** Vários apps sob uma regra só, guardada em [Estado.apps] com o id do grupo. */
data class Grupo(val id: String, val nome: String, val membros: Set<String>)

/**
 * Troca parcial de regra: campos nulos ficam como estão. `por` e `tirar` são os apps que entram e saem
 * de um grupo; guardar a diferença evita que uma espera desfaça o que mudou enquanto ela corria.
 */
data class Mudanca(
  val regra: Regra? = null,
  val lim: Int? = null,
  val horarios: List<Horario>? = null,
  val por: Set<String> = emptySet(),
  val tirar: Set<String> = emptySet(),
) {
  fun em(atual: RegraApp) = RegraApp(
    regra = regra ?: atual.regra,
    lim = (lim ?: atual.lim).coerceIn(15, 240),
    horarios = horarios ?: atual.horarios,
  )
}

/** `daTela`: pedida na tela de bloqueio, por causa de um horário em vigor. */
data class Espera(
  val id: String,
  val nome: String,
  val para: Mudanca,
  val daTela: Boolean,
  val inicio: Long,
  val avisada: Boolean = false,
) {
  fun pronta(agora: Long) = agora - inicio >= DURACAO_ESPERA
  fun expirada(agora: Long) = agora - inicio >= DURACAO_ESPERA + VALIDADE_DECISAO
}

data class Tentativa(val app: String, val quando: Long)

/** Todos os instantes `Long` de contagem estão no tempo do [Relogio], não na hora do aparelho. */
data class Estado(
  val apps: Map<String, RegraApp> = emptyMap(),
  val livresAte: Map<String, Long> = emptyMap(),
  val espera: Espera? = null,
  val focoFim: Long? = null,
  val protecao: Boolean = true,
  val pausaFim: Long? = null,
  val meta: Int = 240,
  val aviso: Boolean = true,
  /** Notificação com o resumo, aos domingos. */
  val resumo: Boolean = true,
  /** Lembretes perto da meta do dia e depois dela. */
  val avisoMeta: Boolean = true,
  val marcoVisto: MarcoVisto? = null,
  val tema: String = "escuro",
  /** Já passou pela configuração da primeira abertura. */
  val configurado: Boolean = false,
  /** Hora do aparelho (epoch), só dos últimos dias: os encerrados viram [Dia]. */
  val tentativas: List<Tentativa> = emptyList(),
  /** Cada app fica em no máximo um. */
  val grupos: List<Grupo> = emptyList(),
) {
  fun regraDe(alvo: String) = apps[alvo] ?: RegraApp()
  fun grupo(id: String) = grupos.find { it.id == id }
  fun grupoDe(app: String) = grupos.find { app in it.membros }

  /** De quem são as regras que valem para o app: dele e do grupo. */
  fun alvosDe(app: String) = listOfNotNull(app, grupoDe(app)?.id)
}

sealed interface Motivo {
  data object Bloqueado : Motivo
  data object Limite : Motivo
  data object Foco : Motivo
  data class NoHorario(val horario: Horario) : Motivo
}

/** O que barra um app e de quem é a regra: do próprio app, do grupo dele ou do timer. */
data class Barreira(val alvo: String, val motivo: Motivo)

sealed interface Evento {
  data object EsperaPronta : Evento
  data object EsperaExpirada : Evento
  data object FocoConcluido : Evento
  data object ProtecaoDeVolta : Evento
  data class BloqueadoDeNovo(val app: String) : Evento
}

enum class Resultado { APLICADA, ESPERA, OCUPADA, RECUSADA }

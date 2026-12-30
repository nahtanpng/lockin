package expo.modules.lockin

import kotlin.random.Random

/** O que as frases podem citar. `nome` e `usoApp` só existem na tela de bloqueio. */
class DadosDaFrase(
  val total: Int,
  val meta: Int,
  val tentativas: Int,
  val sequencia: Int,
  val nome: String? = null,
  val usoApp: Int = 0,
)

/** Frases motivacionais. Regra da casa: curtas, sem culpa e sem inventar número. */
object Frases {
  /** Mais que isso não cabe em duas linhas do widget nem em três da tela de bloqueio. */
  const val MAXIMO = 90
  private const val NOME_MAXIMO = 20

  private val noBloqueio = listOf(
    "Você abriu isso no automático.",
    "Era vontade ou era tédio?",
    "O que você ia fazer antes de pegar o celular?",
    "Se fosse importante, você saberia o que ia procurar.",
    "Você já sabe o que tem aí dentro.",
    "Quem pôs este bloqueio foi você. Confie nessa pessoa.",
    "Nada aí vai sumir até amanhã.",
    "Conte até dez e veja se ainda quer.",
    "A vontade passa em alguns minutos.",
    "Respire fundo. Já é uma pausa.",
    "Tudo bem ter tentado. Agora é só sair.",
    "Beba uma água e depois decida.",
    "Cada vez que você sai, fica mais fácil sair.",
  )

  private val gerais = listOf(
    "O feed não acaba. O seu dia, sim.",
    "Sua atenção vale mais do que um vídeo de 15 segundos.",
    "O tempo que você não rola a tela é todo seu.",
    "Ficar entediado também descansa a cabeça.",
    "Tem alguém perto? Converse com essa pessoa.",
    "Levante, estique as costas, olhe pela janela.",
    "Aquela coisa que você está adiando leva dez minutos.",
    "Menos tela agora, mais sono à noite.",
    "Um dia de cada vez.",
    "Você não precisa ver tudo.",
    "Devagar também é avançar.",
    "Um hábito novo começa pequeno.",
    "Recaiu? Recomece daqui mesmo.",
    "Que tal ler duas páginas daquele livro?",
    "Uma caminhada curta muda o resto do dia.",
    "Guarde o celular em outro cômodo por meia hora.",
    "Faça uma coisa só, até o fim.",
    "O melhor do dia raramente está na tela.",
    "O que valeu a pena na tela hoje?",
  )

  private val pertoDaMeta = listOf(
    "Dá para fechar o dia dentro da meta.",
    "Escolha bem os minutos que sobram.",
    "O que ainda vale a pena ver hoje?",
    "Termine o que está fazendo e guarde o celular.",
    "Parar agora é mais fácil do que daqui a pouco.",
  )

  private val alemDaMeta = listOf(
    "Dá para parar por aqui.",
    "O resto pode ficar para amanhã.",
    "Já viu o que queria ver?",
    "Feche este app e veja como se sente.",
    "Amanhã a conta começa do zero.",
  )

  /** Para a tela da meta. O total já aparece logo acima, então a frase não cita números. */
  fun daMeta(passou: Boolean, sorteio: Random = Random, anterior: String? = null): String =
    ((if (passou) alemDaMeta else pertoDaMeta) - setOfNotNull(anterior)).random(sorteio)

  /** Para a tela de bloqueio: sorteada a cada abertura, sem repetir a anterior. */
  fun doBloqueio(d: DadosDaFrase, sorteio: Random = Random, anterior: String? = null): String {
    // Uma em cada três vem dos números, quando há algum para mostrar.
    val numeros = numerosDoBloqueio(d)
    val lista = if (numeros.isNotEmpty() && sorteio.nextInt(3) == 0) numeros else noBloqueio + gerais
    return (lista - setOfNotNull(anterior)).ifEmpty { gerais }.random(sorteio)
  }

  /** Para os widgets: a mesma durante a hora inteira. `hora` conta horas corridas, para mudar também de um dia para o outro. */
  fun daHora(d: DadosDaFrase, hora: Long): String {
    val numeros = numerosDoDia(d)
    val sorteio = Random(hora)
    val vezDosNumeros = sorteio.nextInt(3) == 0
    val i = sorteio.nextInt(Int.MAX_VALUE)
    return numeros.getOrNull(i % MODELOS_DO_DIA).takeIf { vezDosNumeros } ?: gerais[i % gerais.size]
  }

  private fun numerosDoBloqueio(d: DadosDaFrase): List<String> = buildList {
    val nome = d.nome?.takeIf { it.length <= NOME_MAXIMO } ?: "Este app"
    if (d.usoApp >= 10) add("$nome já levou ${Textos.dur(d.usoApp)} do seu dia.")
    if (d.usoApp >= 90) add("$nome levou ${Textos.dur(d.usoApp)} hoje. Dava para ver um filme.")
    if (d.tentativas >= 3) add("As outras ${d.tentativas - 1} vontades de hoje passaram. Esta também passa.")
    if (d.sequencia >= 2) add("São ${d.sequencia} dias seguidos na meta. Vale proteger.")
    if (d.meta - d.total >= 10) add("Ainda restam ${Textos.dur(d.meta - d.total)} da sua meta. Guarde para algo bom.")
    if (d.total > d.meta) add("Você passou ${Textos.dur(d.total - d.meta)} da meta. Dá para parar por aqui.")
  }

  private const val MODELOS_DO_DIA = 3

  /** Posição fixa por modelo, com nulo onde não se aplica: assim a frase não troca no meio da hora. O total e a sequência já estão no rodapé do widget. */
  private fun numerosDoDia(d: DadosDaFrase): List<String?> = listOf(
    if (d.meta - d.total >= 10) "Ainda restam ${Textos.dur(d.meta - d.total)} da sua meta de hoje." else null,
    if (d.total > d.meta) "Hoje passou da meta. Amanhã a conta começa do zero." else null,
    if (d.tentativas >= 2) "O bloqueio segurou ${d.tentativas} vontades hoje." else null,
  )

  /** Todas, com números possíveis, para os testes de tamanho. */
  internal fun todas(d: DadosDaFrase) = noBloqueio + gerais + pertoDaMeta + alemDaMeta + numerosDoBloqueio(d) + numerosDoDia(d).filterNotNull()
}

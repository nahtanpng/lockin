package expo.modules.lockin

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CopyOnWriteArraySet

/** Dono do estado. O serviço, os alarmes e o JavaScript passam todos por aqui. */
class Nucleo private constructor(private val contexto: Context) {
  fun interface Ouvinte { fun mudou(eventos: List<Evento>) }

  private val loja = Loja(contexto)
  private val relogio = Relogio(
    SystemClock::elapsedRealtime,
    Settings.Global.getInt(contexto.contentResolver, Settings.Global.BOOT_COUNT, 0),
    loja.lerPonto(),
  )
  private var estado = loja.lerEstado()
  private val principal = Handler(Looper.getMainLooper())
  private var dias = loja.lerDias()
  @Volatile private var ultimoResumo: Resumo? = null
  private val ouvintes = CopyOnWriteArraySet<Ouvinte>()

  val apps = Apps(contexto)
  val uso = Uso(contexto, loja)
  val depuracao = contexto.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

  fun ouvir(o: Ouvinte) { ouvintes += o }
  fun parar(o: Ouvinte) { ouvintes -= o }

  /** Encerra o que venceu e devolve o estado em dia. */
  @Synchronized
  fun estado(): Estado {
    val (novo, eventos) = Regras.avancar(estado, relogio.agora())
    if (novo != estado) gravar(novo, eventos)
    return estado
  }

  /** Depois de um alarme ou de o aparelho reiniciar: atualiza e agenda o próximo alarme. */
  @Synchronized
  fun retomar() {
    val e = estado()
    Alarmes.agendarResumo(contexto, e.resumo)
    Alarmes.reagendar(contexto, Regras.proximoInstante(e, relogio.agora())?.let { relogio.faltaReal(it) })
  }

  private fun gravar(novo: Estado, eventos: List<Evento> = emptyList()) {
    if (novo.resumo != estado.resumo) Alarmes.agendarResumo(contexto, novo.resumo)
    estado = novo
    loja.salvar(novo, relogio.marcar())
    Alarmes.reagendar(contexto, Regras.proximoInstante(novo, relogio.agora())?.let { relogio.faltaReal(it) })
    eventos.forEach { Avisos.doEvento(contexto, it) }
    Widgets.atualizar(contexto)
    principal.post { ouvintes.forEach { it.mudou(eventos) } }
  }

  @Synchronized
  private fun aplicar(acao: (Estado, Long) -> Regras.Saida): Resultado {
    val antes = estado()
    val saida = acao(antes, relogio.agora())
    if (saida.estado != antes) gravar(saida.estado)
    return saida.resultado
  }

  fun mudar(app: String, m: Mudanca, daTela: Boolean = false): Resultado {
    val nome = estado().grupo(app)?.nome ?: apps.nome(app).takeIf { apps.podeBloquear(app) } ?: return Resultado.RECUSADA
    if (m.por.any { !apps.podeBloquear(it) }) return Resultado.RECUSADA
    return aplicar { e, agora -> Regras.mudar(e, app, nome, m, daTela, agora) }
  }

  /** Devolve o id do grupo criado, ou nulo se foi recusado. */
  fun criarGrupo(nome: String, membros: Set<String>, m: Mudanca): String? {
    if (membros.any { !apps.podeBloquear(it) }) return null
    val g = Grupo(PREFIXO_GRUPO + java.util.UUID.randomUUID(), nome.trim(), membros)
    return g.id.takeIf { aplicar { e, _ -> Regras.criarGrupo(e, g, m) } == Resultado.APLICADA }
  }

  fun renomearGrupo(id: String, nome: String) = aplicar { e, _ ->
    if (nome.isBlank()) Regras.Saida(e, Resultado.RECUSADA)
    else Regras.Saida(e.copy(grupos = e.grupos.map { if (it.id == id) it.copy(nome = nome.trim()) else it }), Resultado.APLICADA)
  }

  fun desligarProtecao() = aplicar(Regras::desligarProtecao)
  fun ligarProtecao() = aplicar { e, _ -> Regras.Saida(Regras.ligarProtecao(e), Resultado.APLICADA) }
  fun cancelar() = aplicar { e, _ -> Regras.Saida(Regras.cancelar(e), Resultado.APLICADA) }
  fun liberar() = aplicar(Regras::liberar)
  fun liberar15() = aplicar(Regras::liberar15)
  fun comecarFoco(minutos: Int) = aplicar { e, agora -> Regras.comecarFoco(e, minutos, agora) }
  fun somarFoco() = aplicar(Regras::somarFoco)
  fun encerrarFoco() = aplicar(Regras::encerrarFoco)

  fun ajustar(meta: Int?, aviso: Boolean?, tema: String?, resumo: Boolean?, avisoMeta: Boolean?) = aplicar { e, _ ->
    Regras.Saida(
      e.copy(
        meta = (meta ?: e.meta).coerceIn(30, 720),
        aviso = aviso ?: e.aviso,
        resumo = resumo ?: e.resumo,
        avisoMeta = avisoMeta ?: e.avisoMeta,
        tema = tema?.takeIf { it == "claro" || it == "escuro" } ?: e.tema,
      ),
      Resultado.APLICADA,
    )
  }

  /** Fecha a configuração inicial: grava a meta e bloqueia os escolhidos. Só aperta, então vale na hora. */
  fun configurar(meta: Int, bloquear: List<String>): Resultado {
    val validos = bloquear.filter { apps.podeBloquear(it) }
    return aplicar { e, _ ->
      val novos = validos.associateWith { e.regraDe(it).copy(regra = Regra.BLOQUEADO) }
      Regras.Saida(
        e.copy(meta = meta.coerceIn(30, 720), apps = e.apps + novos, livresAte = e.livresAte - novos.keys, configurado = true),
        Resultado.APLICADA,
      )
    }
  }

  fun afrouxa(app: String, m: Mudanca): Boolean =
    estado().let { e -> e.protecao && Regras.afrouxa(e, app, m) }

  fun registrarTentativa(app: String) = aplicar { e, _ ->
    val recentes = e.tentativas.filter { it.quando >= Uso.inicioDoDia(Uso.DIAS_DO_ANDROID) }
    Regras.Saida(e.copy(tentativas = recentes + Tentativa(app, System.currentTimeMillis())), Resultado.APLICADA)
  }

  fun tentativasDeHoje(app: String? = null) = estado().tentativas.count { (app == null || it.app == app) && it.quando >= Uso.inicioDoDia(0) }

  /** Tempo de tela de hoje, em ms: a mesma soma do painel. */
  fun usoDeHoje(): Long = uso.hoje(1_000).porApp.let { porApp -> apps.lista().sumOf { porApp[it.id] ?: 0 } }

  /** Guardado no disco para o lembrete não se repetir se o serviço reiniciar. */
  fun registrarMarco(m: MarcoVisto) = aplicar { e, _ -> Regras.Saida(e.copy(marcoVisto = m), Resultado.APLICADA) }

  /** O que barra o app agora. O timer vale mesmo com a proteção desligada. */
  fun barreira(app: String, porApp: Map<String, Long>): Barreira? {
    val e = estado()
    if (e.focoFim != null && apps.podeBloquearNoFoco(app)) return Barreira(ALVO_FOCO, Motivo.Foco)
    if (!apps.podeBloquear(app)) return null
    val (dia, minuto) = Uso.diaEMinuto()
    return Regras.barreira(e, app, porApp, dia, minuto, agora())
  }

  @Synchronized fun agora() = relogio.agora()
  @Synchronized fun faltaReal(instante: Long) = relogio.faltaReal(instante)
  @Synchronized fun marcar() = loja.salvarPonto(relogio.marcar())

  @Synchronized
  fun acelerar(fator: Int) {
    if (!depuracao) return
    relogio.acelerar(fator)
    gravar(estado)
  }

  /**
   * Registra os dias que terminaram, com a meta atual. O app lê o painel antes de deixar mudar a meta,
   * então um dia é sempre fechado com a meta que valia nele.
   */
  @Synchronized
  private fun fecharDias(e: Estado, lista: List<App>): Map<String, Dia> {
    val historico = uso.historico()
    val faltam = (1..Uso.DIAS_DO_ANDROID).filter { Uso.chaveDoDia(it) in historico && Uso.chaveDoDia(it) !in dias }
    if (!e.configurado || faltam.isEmpty()) return dias
    val ids = lista.map { it.id }.toSet()
    val limite = Uso.chaveDoDia(DIAS_GUARDADOS)
    dias = dias.filterKeys { it >= limite } + faltam.associate { atras ->
      val chave = Uso.chaveDoDia(atras)
      val periodo = Uso.inicioDoDia(atras) until Uso.inicioDoDia(atras - 1)
      chave to Dia(historico.getValue(chave).filterKeys { it in ids }.values.sum(), e.meta, e.tentativas.count { it.quando in periodo })
    }
    loja.salvarDias(dias)
    return dias
  }

  private fun sequencia(e: Estado, lista: List<App>, minutosHoje: Int): Int {
    uso.historico() // a leitura demorada, só no primeiro uso do dia, fica fora da trava
    val fechados = fecharDias(e, lista)
    return Dias.sequencia((1..DIAS_GUARDADOS).map { fechados[Uso.chaveDoDia(it)] }, minutosHoje, e.meta)
  }

  /** Tudo o que as telas mostram, numa leitura só. */
  fun painel(): JSONObject {
    val e = estado()
    val agora = agora()
    val hoje = uso.hoje(10_000)
    val semana = uso.semana()
    val (dia, minuto) = Uso.diaEMinuto()
    val inicio = Uso.inicioDoDia(0)
    val lista = apps.lista()
    val blocos = LongArray(BLOCOS)
    fun regra(alvo: String): JSONObject {
      val r = e.regraDe(alvo)
      val ms = Regras.usoDe(e, alvo, hoje.porApp)
      return JSONObject().put("id", alvo).put("regra", r.regra.name).put("lim", r.lim).put("horarios", Json.horarios(r.horarios))
        .put("uso", ms / MINUTO.toDouble())
        .put("limiteAtingido", r.regra == Regra.LIMITE && ms >= r.lim * MINUTO)
        .put("horarioAte", Regras.horarioAtivo(r.horarios, dia, minuto)?.ate ?: JSONObject.NULL)
        .put("livreMs", e.livresAte[alvo]?.let { it - agora } ?: JSONObject.NULL)
    }
    val linhas = lista.map { a ->
      hoje.blocos[a.id]?.forEachIndexed { i, ms -> blocos[i] += ms }
      val barreira = if (a.fixo) null else Regras.barreira(e, a.id, hoje.porApp, dia, minuto, agora)
      regra(a.id).put("nome", a.nome).put("fixo", a.fixo)
        .put("semana", JSONArray(semana.map { it[a.id] ?: 0 }))
        .put("barrado", barreira != null)
        .put("grupo", e.grupoDe(a.id)?.nome ?: JSONObject.NULL)
        .put("barradoPeloGrupo", barreira != null && barreira.alvo != a.id)
    }
    val grupos = e.grupos.map { g ->
      regra(g.id).put("nome", g.nome).put("fixo", false).put("membros", JSONArray(g.membros))
        .put("semana", JSONArray(semana.map { d -> g.membros.sumOf { d[it] ?: 0 } }))
        .put("barrado", Regras.motivo(e, g.id, Regras.usoDe(e, g.id, hoje.porApp), dia, minuto, agora) != null)
        .put("grupo", JSONObject.NULL).put("barradoPeloGrupo", false)
    }
    return JSONObject()
      .put("apps", JSONArray(linhas))
      .put("grupos", JSONArray(grupos))
      .put("blocos", JSONArray(blocos.map { it / MINUTO.toDouble() }))
      .put("blocoAgora", minuto / 15)
      .put("tentativas", JSONArray(e.tentativas.filter { it.quando >= inicio }.map { blocoDe(it, inicio) }))
      .put("sequencia", sequencia(e, lista, Math.round(blocos.sum() / MINUTO.toDouble()).toInt()))
      .put("espera", e.espera?.let {
        JSONObject().put("id", it.id).put("nome", it.nome).put("para", Json.mudanca(it.para)).put("daTela", it.daTela)
          .put("passouMs", agora - it.inicio).put("podeQuinze", Regras.podeQuinze(it))
      } ?: JSONObject.NULL)
      .put("focoMs", e.focoFim?.let { it - agora } ?: JSONObject.NULL)
      .put("pausaMs", e.pausaFim?.let { it - agora } ?: JSONObject.NULL)
      .put("protecao", e.protecao).put("meta", e.meta).put("aviso", e.aviso).put("avisoMeta", e.avisoMeta).put("resumo", e.resumo).put("tema", e.tema).put("configurado", e.configurado)
      .put("fator", relogio.fator).put("depuracao", depuracao)
      .put("permissoes", Permissoes.todas(contexto, uso))
  }

  /** A versão curta do painel, para os widgets. */
  fun resumo(): Resumo {
    val e = estado()
    val agora = agora()
    val hoje = uso.hoje(1_000)
    val (dia, minuto) = Uso.diaEMinuto()
    val inicio = Uso.inicioDoDia(0)
    val blocos = FloatArray(BLOCOS)
    val lista = apps.lista()
    val usados = lista.mapNotNull { a ->
      hoje.blocos[a.id]?.forEachIndexed { i, ms -> blocos[i] += ms / MINUTO.toFloat() }
      val ms = hoje.porApp[a.id] ?: 0
      if (ms < MINUTO / 2) null
      else AppUsado(a.id, a.nome, ms / MINUTO.toFloat(), !a.fixo && Regras.barreira(e, a.id, hoje.porApp, dia, minuto, agora) != null)
    }
    val minutos = Math.round(blocos.sum())
    return Resumo(
      permitido = uso.permitido(),
      minutos = minutos,
      meta = e.meta,
      blocos = blocos,
      blocoAgora = minuto / 15,
      tentativas = e.tentativas.filter { it.quando >= inicio }.map { blocoDe(it, inicio) }.toSet(),
      apps = usados.sortedByDescending { it.minutos },
      tema = e.tema,
      totalTentativas = e.tentativas.count { it.quando >= inicio },
      sequencia = sequencia(e, lista, minutos),
      desde = inicio,
      hora = System.currentTimeMillis() / (60 * MINUTO),
    ).also { ultimoResumo = it }
  }

  /** A semana de `atras` semanas atrás; 0 é a atual, que inclui o dia de hoje até agora. */
  fun semana(atras: Int): Semana {
    val e = estado()
    val lista = apps.lista()
    val historico = uso.historico()
    val fechados = fecharDias(e, lista)
    val hoje = uso.hoje(10_000).porApp
    val posicaoDeHoje = Dias.posicao(Uso.diaEMinuto().first)
    fun distancia(posicao: Int, semanas: Int) = posicaoDeHoje - posicao + 7 * semanas
    fun dia(d: Int): Dia? = when {
      d > 0 -> fechados[Uso.chaveDoDia(d)]
      d < 0 || !uso.permitido() -> null
      else -> Dia(Math.round(lista.sumOf { hoje[it.id] ?: 0 } / MINUTO.toDouble()).toInt(), e.meta, tentativasDeHoje())
    }
    fun dias(semanas: Int) = (0..6).map { dia(distancia(it, semanas)) }

    val periodo = (0..6).map { distancia(it, atras) }
    val porApp = lista.map { a ->
      a to periodo.sumOf { d ->
        if (d == 0) Math.round((hoje[a.id] ?: 0) / MINUTO.toDouble()).toInt() else if (d < 0) 0 else historico[Uso.chaveDoDia(d)]?.get(a.id) ?: 0
      }
    }
    val encerrados = if (atras > 0) 7 else posicaoDeHoje
    val atual = dias(atras)
    return Semana(atual, encerrados, Dias.diferenca(atual, dias(atras + 1), encerrados),
      porApp.filter { it.second > 0 }.sortedByDescending { it.second })
  }

  fun semanaJson(atras: Int): JSONObject = semana(atras.coerceIn(0, 6)).let { s ->
    JSONObject().put("total", s.total).put("naMeta", s.naMeta).put("comRegistro", s.comRegistro).put("tentativas", s.tentativas)
      .put("encerrados", s.encerrados).put("diferenca", s.diferenca ?: JSONObject.NULL)
      .put("dias", JSONArray(s.dias.map { d -> d?.let { JSONObject().put("total", it.total).put("meta", it.meta) } ?: JSONObject.NULL }))
      .put("apps", JSONArray(s.apps.take(5).map { (a, min) -> JSONObject().put("id", a.id).put("min", min) }))
  }

  /** Domingo à noite: mostra o resultado e marca o próximo. */
  fun avisarResumo() {
    val e = estado()
    if (e.resumo && e.configurado) semana(0).takeIf { it.comRegistro > 0 && uso.permitido() }?.let { Avisos.semana(contexto, it) }
    Alarmes.agendarResumo(contexto, e.resumo)
  }

  /** Dados para a frase do bloqueio. Usa o último resumo, porque a tela não pode esperar uma medição nova. */
  fun dadosDaFrase(app: String): DadosDaFrase {
    val r = ultimoResumo?.takeIf { it.desde == Uso.inicioDoDia(0) } ?: return DadosDaFrase(0, 0, tentativasDeHoje(), 0)
    val usado = r.apps.find { it.id == app }?.minutos ?: 0f
    return DadosDaFrase(r.minutos, r.meta, tentativasDeHoje(), r.sequencia, apps.nome(app), Math.round(usado))
  }

  private fun blocoDe(t: Tentativa, inicio: Long) = ((t.quando - inicio) / BLOCO).toInt().coerceAtMost(BLOCOS - 1)

  companion object {
    @Volatile private var unico: Nucleo? = null
    fun de(contexto: Context): Nucleo = unico ?: synchronized(this) {
      unico ?: Nucleo(contexto.applicationContext).also { unico = it }
    }
  }
}

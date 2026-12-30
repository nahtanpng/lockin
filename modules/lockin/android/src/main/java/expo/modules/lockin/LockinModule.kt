package expo.modules.lockin

import expo.modules.kotlin.exception.Exceptions
import expo.modules.kotlin.functions.Coroutine
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Ponte com o JavaScript. Nenhuma função daqui libera algo sem passar por [Regras]. */
class LockinModule : Module() {
  private val contexto get() = appContext.reactContext ?: throw Exceptions.ReactContextLost()
  private val nucleo get() = Nucleo.de(contexto)

  private val ouvinte = Nucleo.Ouvinte { eventos ->
    sendEvent("mudou", mapOf("avisos" to eventos.mapNotNull { e ->
      when (e) {
        Evento.FocoConcluido -> "Timer concluído."
        Evento.ProtecaoDeVolta -> "Proteção ativa de novo."
        Evento.EsperaExpirada -> "A liberação venceu. Nada mudou."
        is Evento.BloqueadoDeNovo -> "${nucleo.apps.nome(e.app)} bloqueado de novo."
        Evento.EsperaPronta -> null
      }
    }))
  }

  override fun definition() = ModuleDefinition {
    Name("Lockin")
    Events("mudou")
    OnStartObserving("mudou") { nucleo.ouvir(ouvinte) }
    OnStopObserving("mudou") { nucleo.parar(ouvinte) }

    AsyncFunction("painel") Coroutine { -> withContext(Dispatchers.IO) {
      // Com o app aberto o Android sempre deixa ligar: é aqui que o bloqueio começa depois das permissões.
      BloqueioService.ligar(contexto)
      nucleo.painel().toString()
    } }

    AsyncFunction("semana") Coroutine { atras: Int -> withContext(Dispatchers.IO) { nucleo.semanaJson(atras).toString() } }

    AsyncFunction("icones") Coroutine { -> withContext(Dispatchers.IO) { nucleo.apps.icones() } }

    Function("mudar") { app: String, mudanca: String -> nucleo.mudar(app, Json.mudanca(JSONObject(mudanca))).name }
    Function("afrouxa") { app: String, mudanca: String -> nucleo.afrouxa(app, Json.mudanca(JSONObject(mudanca))) }
    Function("criarGrupo") { nome: String, membros: List<String>, mudanca: String ->
      nucleo.criarGrupo(nome, membros.toSet(), Json.mudanca(JSONObject(mudanca)))
    }
    Function("renomearGrupo") { id: String, nome: String -> nucleo.renomearGrupo(id, nome).name }
    Function("desligarProtecao") { nucleo.desligarProtecao().name }
    Function("ligarProtecao") { nucleo.ligarProtecao().name }
    Function("cancelar") { nucleo.cancelar().name }
    Function("liberar") { nucleo.liberar().name }
    Function("liberar15") { nucleo.liberar15().name }
    Function("comecarFoco") { minutos: Int -> nucleo.comecarFoco(minutos).name }
    Function("somarFoco") { nucleo.somarFoco().name }
    Function("encerrarFoco") { nucleo.encerrarFoco().name }
    Function("ajustar") { meta: Int?, aviso: Boolean?, tema: String?, resumo: Boolean?, avisoMeta: Boolean? ->
      nucleo.ajustar(meta, aviso, tema, resumo, avisoMeta).name
    }
    Function("configurar") { meta: Int, bloquear: List<String> -> nucleo.configurar(meta, bloquear).name }
    Function("abrirPermissao") { qual: String -> Permissoes.abrir(contexto, qual) }
    Function("previa") { app: String -> BloqueioService.instancia?.previa(app); Unit }
    Function("acelerar") { fator: Int -> nucleo.acelerar(fator) }
  }
}

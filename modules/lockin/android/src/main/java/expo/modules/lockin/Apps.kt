package expo.modules.lockin

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import java.text.Collator
import java.util.concurrent.ConcurrentHashMap

data class App(val id: String, val nome: String, val fixo: Boolean)

/** Quem são os apps instalados e quais nunca podem ser bloqueados. */
class Apps(private val contexto: Context) {
  private class Foto(val lista: List<App>, val livres: Set<String>, val livresNoFoco: Set<String>, val quando: Long)

  private val telas = ConcurrentHashMap<String, Boolean>()
  @Volatile private var foto: Foto? = null

  private fun atual(): Foto {
    foto?.takeIf { System.currentTimeMillis() - it.quando in 0..60_000 }?.let { return it }
    val pm = contexto.packageManager
    val telefone = contexto.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
    val inicio = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
      .map { it.activityInfo.packageName }
      .filter { it != "com.android.settings" } // tem uma tela inicial de reserva, mas é um app comum
    val teclados = contexto.getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }
    // O despertador precisa poder tocar e ser desligado durante o timer.
    val relogio = pm.queryIntentActivities(Intent(AlarmClock.ACTION_SHOW_ALARMS), 0).map { it.activityInfo.packageName }
    val livres = (inicio + teclados + listOfNotNull(contexto.packageName, telefone)).toSet()
    val ordem = Collator.getInstance()
    val lista = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
      .distinctBy { it.activityInfo.packageName }
      .map { App(it.activityInfo.packageName, it.loadLabel(pm).toString().trim(), it.activityInfo.packageName == telefone) }
      .filter { it.fixo || it.id !in livres }
      .sortedWith { a, b -> ordem.compare(a.nome, b.nome) }
    return Foto(lista, livres, livres + relogio + EMERGENCIA, System.currentTimeMillis()).also { foto = it }
  }

  fun lista() = atual().lista
  fun nome(id: String) = lista().find { it.id == id }?.nome ?: id

  /** Sem ícone na gaveta (sistema, chamadas, permissões) ou essencial: nunca bloqueia. */
  fun podeBloquear(id: String) = atual().let { f -> id !in f.livres && f.lista.any { it.id == id } }
  fun podeBloquearNoFoco(id: String) = podeBloquear(id) && id !in atual().livresNoFoco

  /** Se a classe é uma tela (Activity) do app, e não uma janela flutuante. */
  fun temTela(id: String, classe: String): Boolean = telas.getOrPut("$id/$classe") {
    runCatching { contexto.packageManager.getActivityInfo(ComponentName(id, classe), 0) }.isSuccess
  }

  fun ehInicio(id: String) = id in atual().livres && id != contexto.packageName && !ehTeclado(id)

  /** Caminho do ícone de cada app, gerado uma vez por versão instalada. */
  @Synchronized
  fun icones(): Map<String, String> {
    val pm = contexto.packageManager
    val pasta = File(contexto.cacheDir, "icones").apply { mkdirs() }
    val atuais = HashSet<String>()
    val caminhos = lista().mapNotNull { a ->
      runCatching {
        val arquivo = File(pasta, "${a.id}-${pm.getPackageInfo(a.id, 0).lastUpdateTime}.png")
        if (!arquivo.exists()) {
          // Grava com outro nome antes, para nunca servir um arquivo pela metade.
          val parcial = File(pasta, "parcial")
          parcial.outputStream().use {
            pm.getApplicationIcon(a.id).toBitmap(LADO_ICONE, LADO_ICONE).compress(Bitmap.CompressFormat.PNG, 100, it)
          }
          parcial.renameTo(arquivo)
        }
        atuais += arquivo.name
        a.id to Uri.fromFile(arquivo).toString()
      }.getOrNull() // app removido ou com ícone quebrado: a tela mostra as iniciais
    }.toMap()
    pasta.listFiles()?.filter { it.name !in atuais }?.forEach { it.delete() }
    return caminhos
  }

  private fun ehTeclado(id: String) =
    Settings.Secure.getString(contexto.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith("$id/") == true

  private companion object {
    const val LADO_ICONE = 144
    val EMERGENCIA = setOf("com.android.emergency", "com.google.android.apps.safetyhub", "com.sec.android.app.safetyassurance")
  }
}

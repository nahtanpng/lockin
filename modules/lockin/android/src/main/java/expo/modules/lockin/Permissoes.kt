package expo.modules.lockin

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import org.json.JSONObject

object Permissoes {
  fun todas(c: Context, uso: Uso): JSONObject = JSONObject()
    .put("acessibilidade", acessibilidade(c))
    .put("uso", uso.permitido())
    .put("notificacoes", NotificationManagerCompat.from(c).areNotificationsEnabled())
    .put("bateria", c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName))

  private fun acessibilidade(c: Context): Boolean {
    val ligados = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
    val nosso = ComponentName(c, BloqueioService::class.java)
    return ligados.split(':').any { ComponentName.unflattenFromString(it) == nosso }
  }

  // Uso pessoal: sem a isenção, alguns fabricantes encerram o serviço em segundo plano.
  @SuppressLint("BatteryLife")
  fun abrir(c: Context, qual: String) {
    val pacote = Uri.fromParts("package", c.packageName, null)
    val intencao = when (qual) {
      "acessibilidade" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
      "uso" -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
      "bateria" -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pacote)
      else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pacote)
    }
    c.startActivity(intencao.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }
}

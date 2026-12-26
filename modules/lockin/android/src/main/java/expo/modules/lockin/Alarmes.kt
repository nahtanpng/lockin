package expo.modules.lockin

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/** Acorda o app quando uma contagem termina, mesmo com a tela apagada. */
object Alarmes {
  fun reagendar(c: Context, faltaMs: Long?) {
    val gerente = c.getSystemService(AlarmManager::class.java)
    val alvo = PendingIntent.getBroadcast(c, 0, Intent(c, AlarmeReceiver::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    if (faltaMs == null) return gerente.cancel(alvo)
    val quando = SystemClock.elapsedRealtime() + faltaMs
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || gerente.canScheduleExactAlarms()) {
      gerente.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, quando, alvo)
    } else {
      gerente.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, quando, alvo)
    }
  }
}

/** Também recebe a inicialização do aparelho, quando os alarmes antigos se perdem. */
class AlarmeReceiver : BroadcastReceiver() {
  override fun onReceive(c: Context, i: Intent) = Nucleo.de(c).retomar()
}

object Avisos {
  private const val CANAL = "contagens"

  fun doEvento(c: Context, e: Evento) = when (e) {
    Evento.EsperaPronta -> mostrar(c, 1, "Os 30 minutos passaram", "Se a vontade também passou, é só manter como está.", "lockin://espera")
    Evento.EsperaExpirada -> NotificationManagerCompat.from(c).cancel(1)
    Evento.FocoConcluido -> mostrar(c, 2, "Timer concluído.", "Os apps voltaram às regras de sempre.", "lockin://timer")
    else -> Unit
  }

  fun limitePerto(c: Context, nome: String, minutos: Int) =
    mostrar(c, 3, "$nome: faltam $minutos min", "Depois disso, só amanhã.", "lockin://")

  private fun mostrar(c: Context, id: Int, titulo: String, texto: String, destino: String) {
    val avisos = NotificationManagerCompat.from(c)
    if (!avisos.areNotificationsEnabled()) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      avisos.createNotificationChannel(NotificationChannel(CANAL, "Contagens e limites", NotificationManager.IMPORTANCE_HIGH))
    }
    val abrir = PendingIntent.getActivity(c, id, abrirApp(c, destino), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val aviso = NotificationCompat.Builder(c, CANAL).setSmallIcon(R.drawable.lockin_aviso).setColor(0xFF003153.toInt())
      .setContentTitle(titulo).setContentText(texto).setContentIntent(abrir).setAutoCancel(true)
      .setPriority(NotificationCompat.PRIORITY_HIGH).build()
    try { avisos.notify(id, aviso) } catch (_: SecurityException) { /* permissão retirada nesse meio tempo */ }
  }

  fun abrirApp(c: Context, destino: String): Intent =
    Intent(Intent.ACTION_VIEW, Uri.parse(destino)).setPackage(c.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

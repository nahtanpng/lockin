package expo.modules.lockin

import android.app.AlarmManager
import android.app.Notification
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
import java.util.Calendar
import kotlin.concurrent.thread

/** Acorda o app quando uma contagem termina, mesmo com a tela apagada. */
object Alarmes {
  fun reagendar(c: Context, faltaMs: Long?) {
    val gerente = c.getSystemService(AlarmManager::class.java)
    val alvo = PendingIntent.getBroadcast(c, 0, Intent(c, AlarmeReceiver::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    if (faltaMs == null) return gerente.cancel(alvo)
    marcar(gerente, AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + faltaMs, alvo)
  }

  /** O resumo segue a hora do relógio, não a contagem das esperas, por isso é outro alarme. */
  fun agendarResumo(c: Context, ligado: Boolean) {
    val gerente = c.getSystemService(AlarmManager::class.java)
    val alvo = PendingIntent.getBroadcast(c, 1, Intent(c, AlarmeReceiver::class.java).setAction(RESUMO),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    if (!ligado) return gerente.cancel(alvo)
    marcar(gerente, AlarmManager.RTC_WAKEUP, Dias.proximoResumo(Calendar.getInstance()), alvo)
  }

  private fun marcar(gerente: AlarmManager, tipo: Int, quando: Long, alvo: PendingIntent) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || gerente.canScheduleExactAlarms()) {
      gerente.setExactAndAllowWhileIdle(tipo, quando, alvo)
    } else {
      gerente.setAndAllowWhileIdle(tipo, quando, alvo)
    }
  }

  const val RESUMO = "app.lockin.RESUMO"
}

/** Também recebe a inicialização do aparelho, quando os alarmes antigos se perdem. */
class AlarmeReceiver : BroadcastReceiver() {
  override fun onReceive(c: Context, i: Intent) {
    BloqueioService.ligar(c)
    if (i.action != Alarmes.RESUMO) return Nucleo.de(c).retomar()
    val fim = goAsync()
    thread { try { Nucleo.de(c).avisarResumo() } finally { fim.finish() } }
  }
}

object Avisos {
  private const val CANAL = "contagens"
  private const val RESUMO = "resumo"
  private const val ATIVO = "ativo"
  private const val META = "meta"
  const val ID_ATIVO = 5

  fun doEvento(c: Context, e: Evento) = when (e) {
    Evento.EsperaPronta -> mostrar(c, 1, "Os 30 minutos passaram", "Se a vontade também passou, é só manter como está.", "lockin://espera")
    Evento.EsperaExpirada -> NotificationManagerCompat.from(c).cancel(1)
    Evento.FocoConcluido -> mostrar(c, 2, "Timer concluído.", "Os apps voltaram às regras de sempre.", "lockin://timer")
    else -> Unit
  }

  fun limitePerto(c: Context, nome: String, minutos: Int) =
    mostrar(c, 3, "$nome: faltam $minutos min", "Depois disso, só amanhã.", "lockin://")

  fun semana(c: Context, s: Semana) =
    mostrar(c, 4, "Sua semana: ${Textos.dur(s.total)} de tela", Textos.semana(s), "lockin://semana", RESUMO)

  fun meta(c: Context, total: Int, meta: Int) =
    mostrar(c, 6, Textos.lembrete(total, meta), Textos.totalDeHoje(total, meta), "lockin://", META)

  /** O Android exige um aviso fixo para o bloqueio seguir rodando com o app fechado. */
  fun ativo(c: Context): Notification {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      NotificationManagerCompat.from(c).createNotificationChannel(
        NotificationChannel(ATIVO, "Bloqueio ligado", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
    }
    val abrir = PendingIntent.getActivity(c, ID_ATIVO, abrirApp(c, "lockin://"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    return NotificationCompat.Builder(c, ATIVO).setSmallIcon(R.drawable.lockin_aviso).setColor(0xFF003153.toInt())
      .setContentTitle("Lock!n de olho nos apps").setContentIntent(abrir).setOngoing(true).setSilent(true)
      .setPriority(NotificationCompat.PRIORITY_LOW).build()
  }

  private fun mostrar(c: Context, id: Int, titulo: String, texto: String, destino: String, canal: String = CANAL) {
    val avisos = NotificationManagerCompat.from(c)
    if (!avisos.areNotificationsEnabled()) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      avisos.createNotificationChannel(when (canal) {
        RESUMO -> NotificationChannel(RESUMO, "Resumo da semana", NotificationManager.IMPORTANCE_DEFAULT)
        META -> NotificationChannel(META, "Meta do dia", NotificationManager.IMPORTANCE_HIGH)
        else -> NotificationChannel(CANAL, "Contagens e limites", NotificationManager.IMPORTANCE_HIGH)
      })
    }
    val abrir = PendingIntent.getActivity(c, id, abrirApp(c, destino), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val aviso = NotificationCompat.Builder(c, canal).setSmallIcon(R.drawable.lockin_aviso).setColor(0xFF003153.toInt())
      .setContentTitle(titulo).setContentText(texto).setContentIntent(abrir).setAutoCancel(true)
      .setPriority(NotificationCompat.PRIORITY_HIGH).build()
    try { avisos.notify(id, aviso) } catch (_: SecurityException) { /* permissão retirada nesse meio tempo */ }
  }

  fun abrirApp(c: Context, destino: String): Intent =
    Intent(Intent.ACTION_VIEW, Uri.parse(destino)).setPackage(c.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

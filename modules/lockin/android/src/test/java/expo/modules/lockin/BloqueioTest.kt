package expo.modules.lockin

import android.app.AppOpsManager
import android.app.Application
import android.app.NotificationManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.os.Looper
import android.os.Process
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings
import java.time.Duration
import java.util.SimpleTimeZone
import java.util.TimeZone

/** O caminho todo, do evento de uso até a tela de bloqueio, sem celular. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class BloqueioTest {
  private val c = RuntimeEnvironment.getApplication() as Application
  private val usos = c.getSystemService(UsageStatsManager::class.java)

  private fun instalar(app: String, categoria: String) {
    val tela = ComponentName(app, "$app.Tela")
    shadowOf(c.packageManager).run {
      addActivityIfNotPresent(tela)
      addIntentFilterForActivity(tela, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(categoria) })
    }
  }

  private fun evento(app: String, tipo: Int) = shadowOf(usos).addEvent(app, System.currentTimeMillis(), tipo)

  /** Deixa passar uma consulta: a leitura roda em outra linha, então dá tempo real a ela. */
  private fun passar() = repeat(3) {
    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1_000))
    Thread.sleep(60)
    shadowOf(Looper.getMainLooper()).idle()
  }

  private fun tela(s: BloqueioService) =
    BloqueioService::class.java.getDeclaredField("tela").apply { isAccessible = true }.get(s) as TelaBloqueio

  /** As fontes do app não estão nos assets deste teste. */
  @Before fun fontes() {
    @Suppress("UNCHECKED_CAST")
    val guardadas = Visual::class.java.getDeclaredField("fontes").apply { isAccessible = true }.get(Visual) as HashMap<String, Typeface>
    for (n in listOf("Archivo-Regular", "Archivo-SemiBold", "Archivo-Bold", "ArchivoExtraCondensed-Bold")) guardadas[n] = Typeface.DEFAULT
  }

  /** Os dois são únicos no processo, e cada teste tem um aplicativo novo. */
  @Before fun recomecar() {
    for (dono in listOf(Nucleo::class.java to "unico", BloqueioService::class.java to "instancia")) {
      dono.first.getDeclaredField(dono.second).apply { isAccessible = true }.set(null, null)
    }
  }

  private fun permitir() {
    ShadowSettings.setCanDrawOverlays(true)
    shadowOf(c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager)
      .setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName, AppOpsManager.MODE_ALLOWED)
  }

  private fun textos(v: View): List<TextView> = when (v) {
    is TextView -> listOf(v)
    is ViewGroup -> (0 until v.childCount).flatMap { textos(v.getChildAt(it)) }
    else -> emptyList()
  }

  private fun textos(t: TelaBloqueio) =
    textos(TelaBloqueio::class.java.getDeclaredField("raiz").apply { isAccessible = true }.get(t) as View)

  /** Faz o app ter sido aberto há `minutos` e deixa vencer a checagem marcada. A hora do teste é a real, então o uso fica no passado. */
  private fun usadoHa(app: String, minutos: Int) {
    shadowOf(usos).addEvent(app, System.currentTimeMillis() - minutos * MINUTO, UsageEvents.Event.ACTIVITY_RESUMED)
    Nucleo.de(c).uso.hoje() // descarta a leitura guardada
    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(31))
    passar()
  }

  @Test fun `lembra da meta do dia somando os apps, sem bloquear, e da lugar ao bloqueio`() {
    val fuso = TimeZone.getDefault()
    // Um fuso em que agora é perto do meio-dia: o uso de horas atrás ainda é de hoje.
    val utc = (System.currentTimeMillis() / (60 * MINUTO) % 24).toInt()
    TimeZone.setDefault(SimpleTimeZone((12 - utc) * 60 * MINUTO.toInt(), "teste"))
    try { lembrarDaMeta() } finally { TimeZone.setDefault(fuso) }
  }

  private fun lembrarDaMeta() {
    instalar("casa", Intent.CATEGORY_HOME)
    instalar("rede", Intent.CATEGORY_LAUNCHER)
    instalar("banco", Intent.CATEGORY_LAUNCHER)
    permitir()
    val nucleo = Nucleo.de(c)
    nucleo.configurar(120, emptyList())
    // Uma hora de outro app, mais cedo: conta para a meta, que é do dia todo.
    val agora = System.currentTimeMillis()
    shadowOf(usos).addEvent("banco", agora - 170 * MINUTO, UsageEvents.Event.ACTIVITY_RESUMED)
    shadowOf(usos).addEvent("banco", agora - 110 * MINUTO, UsageEvents.Event.ACTIVITY_PAUSED)
    val dono = Robolectric.buildService(BloqueioService::class.java).create()
    val s = dono.get()
    val avisos = shadowOf(c.getSystemService(NotificationManager::class.java))
    fun marco() = nucleo.estado().marcoVisto?.marco

    evento("rede", UsageEvents.Event.ACTIVITY_RESUMED)
    passar()
    assertNull(marco())
    assertNull(avisos.getNotification(6))
    usadoHa("rede", 31)
    assertEquals(-30, marco())
    assertNotNull(avisos.getNotification(6))
    assertFalse(tela(s).visivel)

    // Faltam 10: tela, só com "Sair", que leva à tela inicial. Abrir o app de novo não a traz de volta.
    usadoHa("rede", 51)
    assertEquals("rede", tela(s).lembrete)
    assertTrue(textos(tela(s)).any { it.text == "Falta\npouco." })
    assertTrue(textos(tela(s)).any { it.text == "1h51 de tela hoje, meta de 2h." })
    assertNull(shadowOf(c).nextStartedActivity)
    textos(tela(s)).single { it.isClickable }.also { assertEquals("Sair", it.text) }.performClick()
    assertTrue(shadowOf(c).nextStartedActivity.hasCategory(Intent.CATEGORY_HOME))
    assertFalse(tela(s).visivel)
    evento("casa", UsageEvents.Event.ACTIVITY_RESUMED)
    passar()
    evento("rede", UsageEvents.Event.ACTIVITY_RESUMED)
    passar()
    assertFalse(tela(s).visivel)

    // Bateu a meta: só notificação. Dez minutos depois, a tela.
    usadoHa("rede", 61)
    assertEquals(0, marco())
    assertFalse(tela(s).visivel)
    usadoHa("rede", 71)
    assertTrue(textos(tela(s)).any { it.text == "Já\ndeu." })
    assertEquals(0, nucleo.tentativasDeHoje())

    // Um bloqueio que começa a valer troca o lembrete pela tela dele.
    nucleo.mudar("rede", Mudanca(regra = Regra.BLOQUEADO))
    passar()
    assertTrue(tela(s).visivel)
    assertNull(tela(s).lembrete)
    assertTrue(textos(tela(s)).any { it.text == "Agora\nnão." })
    evento("casa", UsageEvents.Event.ACTIVITY_RESUMED)
    passar()
    tela(s).esconder()

    // Meia hora de uso depois, volta em outro app. Ir para a tela inicial fecha o lembrete.
    evento("banco", UsageEvents.Event.ACTIVITY_RESUMED)
    usadoHa("rede", 101)
    assertEquals(40, marco())
    assertEquals("banco", tela(s).lembrete)
    evento("casa", UsageEvents.Event.ACTIVITY_RESUMED)
    passar()
    assertFalse(tela(s).visivel)

    // Desligado nos Ajustes, não aparece mais.
    nucleo.ajustar(null, null, null, null, false)
    evento("banco", UsageEvents.Event.ACTIVITY_RESUMED)
    usadoHa("rede", 109)
    nucleo.ajustar(90, null, null, null, null)
    passar()
    assertEquals(40, marco())
    assertFalse(tela(s).visivel)
    dono.destroy()
  }

  @Test fun `barra o app bloqueado, deixa o livre e so liga com as permissoes`() {
    instalar("casa", Intent.CATEGORY_HOME)
    instalar("rede", Intent.CATEGORY_LAUNCHER)
    instalar("banco", Intent.CATEGORY_LAUNCHER)

    BloqueioService.ligar(c)
    assertNull(shadowOf(c).nextStartedService)
    permitir()
    BloqueioService.ligar(c)
    assertEquals(BloqueioService::class.java.name, shadowOf(c).nextStartedService.component!!.className)

    assertEquals(Resultado.APLICADA, Nucleo.de(c).mudar("rede", Mudanca(regra = Regra.BLOQUEADO)))
    val dono = Robolectric.buildService(BloqueioService::class.java).create()
    val s = dono.get()
    assertNotNull(shadowOf(s).lastForegroundNotification)

    evento("banco", UsageEvents.Event.ACTIVITY_RESUMED)
    passar()
    assertFalse(tela(s).visivel)

    evento("rede", UsageEvents.Event.ACTIVITY_RESUMED)
    passar()
    assertTrue(tela(s).visivel)
    assertEquals(1, Nucleo.de(c).tentativasDeHoje("rede"))
    assertTrue(shadowOf(c).nextStartedActivity.hasCategory(Intent.CATEGORY_HOME))

    // O app não saiu da frente: fechar a tela não o libera, nem conta outra tentativa.
    tela(s).esconder()
    passar()
    assertTrue(tela(s).visivel)
    assertEquals(1, Nucleo.de(c).tentativasDeHoje("rede"))

    // Saiu para a tela inicial: fechada, a tela não volta.
    evento("casa", UsageEvents.Event.ACTIVITY_RESUMED)
    passar()
    tela(s).esconder()
    passar()
    assertFalse(tela(s).visivel)

    // O Lock!n aberto por uma notificação não fica escondido atrás da tela.
    evento("rede", UsageEvents.Event.ACTIVITY_RESUMED)
    passar()
    assertTrue(tela(s).visivel)
    evento(c.packageName, UsageEvents.Event.ACTIVITY_RESUMED)
    passar()
    assertFalse(tela(s).visivel)

    // Tela apagada: nada é consultado até acender.
    c.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
    evento("rede", UsageEvents.Event.ACTIVITY_RESUMED)
    passar()
    assertFalse(tela(s).visivel)
    c.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
    passar()
    assertTrue(tela(s).visivel)

    dono.destroy()
    assertNull(BloqueioService.instancia)
  }
}

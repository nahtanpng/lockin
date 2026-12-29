package expo.modules.lockin

import android.app.AppOpsManager
import android.app.Application
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.os.Looper
import android.os.Process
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

  @Test fun `barra o app bloqueado, deixa o livre e so liga com as permissoes`() {
    instalar("casa", Intent.CATEGORY_HOME)
    instalar("rede", Intent.CATEGORY_LAUNCHER)
    instalar("banco", Intent.CATEGORY_LAUNCHER)

    BloqueioService.ligar(c)
    assertNull(shadowOf(c).nextStartedService)
    ShadowSettings.setCanDrawOverlays(true)
    shadowOf(c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager)
      .setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName, AppOpsManager.MODE_ALLOWED)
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

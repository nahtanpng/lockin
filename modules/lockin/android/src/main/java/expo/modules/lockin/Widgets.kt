package expo.modules.lockin

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.widget.RemoteViews
import androidx.core.graphics.drawable.toBitmap
import java.util.concurrent.Executors

class AppUsado(val id: String, val nome: String, val minutos: Float, val barrado: Boolean)

/** O dia de hoje, como os widgets mostram. */
class Resumo(
  val permitido: Boolean,
  val minutos: Int,
  val meta: Int,
  val blocos: FloatArray,
  val blocoAgora: Int,
  val tentativas: Set<Int>,
  val apps: List<AppUsado>,
  val tema: String,
  val totalTentativas: Int,
  val sequencia: Int,
  /** Início do dia a que os números se referem. */
  val desde: Long,
  /** Horas corridas, que escolhem a frase. */
  val hora: Long,
) {
  val frase get() = Frases.daHora(DadosDaFrase(minutos, meta, totalTentativas, sequencia), hora)
}

/** Atualiza os widgets da tela inicial, sempre fora da thread principal. */
object Widgets {
  private val fundo = Executors.newSingleThreadExecutor()
  private var ultima = Long.MIN_VALUE / 2

  /** `folga`: pula se a última atualização tem menos que isso, em ms. */
  fun atualizar(c: Context, folga: Long = 0, aoFim: () -> Unit = {}) {
    val contexto = c.applicationContext
    fundo.execute {
      try {
        if (SystemClock.elapsedRealtime() - ultima >= folga) desenhar(contexto)
      } catch (e: RuntimeException) {
        // Um widget que falha não pode derrubar o processo, que é o mesmo do bloqueio.
        Log.w("Lockin", "widget não atualizado", e)
      } finally {
        aoFim()
      }
    }
  }

  private fun desenhar(c: Context) {
    val gerente = AppWidgetManager.getInstance(c) ?: return
    val hoje = gerente.getAppWidgetIds(ComponentName(c, WidgetHoje::class.java))
    val apps = gerente.getAppWidgetIds(ComponentName(c, WidgetApps::class.java))
    val frase = gerente.getAppWidgetIds(ComponentName(c, WidgetFrase::class.java))
    ultima = SystemClock.elapsedRealtime()
    // Mesmo sem widgets: a tela de bloqueio cita os números deste resumo.
    val r = Nucleo.de(c).resumo()
    if (hoje.isEmpty() && apps.isEmpty() && frase.isEmpty()) return
    val desenho = DesenhoWidget(c.resources.displayMetrics.density, Visual.cores(r.tema), { Visual.fonte(c, it) }) { id ->
      runCatching { c.packageManager.getApplicationIcon(id).toBitmap(LADO_ICONE, LADO_ICONE) }.getOrNull()
    }
    val destino = if (r.permitido) "lockin://" else "lockin://permissoes"
    val abrir = PendingIntent.getActivity(c, 10, Avisos.abrirApp(c, destino), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun publicar(id: Int, texto: String, imagem: (Int, Int) -> Bitmap) {
      val (largura, altura) = tamanho(c, gerente, id)
      gerente.updateAppWidget(id, RemoteViews(c.packageName, R.layout.lockin_widget).apply {
        setInt(android.R.id.background, "setBackgroundResource",
          if (r.tema == "claro") R.drawable.lockin_widget_claro else R.drawable.lockin_widget_escuro)
        setImageViewBitmap(R.id.lockin_desenho, imagem(largura, altura))
        setContentDescription(android.R.id.background, texto)
        setOnClickPendingIntent(android.R.id.background, abrir)
      })
    }
    hoje.forEach { publicar(it, Textos.widget(r)) { l, a -> desenho.hoje(l, a, r) } }
    apps.forEach { publicar(it, Textos.widget(r)) { l, a -> desenho.apps(l, a, r) } }
    frase.forEach { publicar(it, "${r.frase} ${Textos.rodape(r)}") { l, a -> desenho.frase(l, a, r) } }
  }

  /** Tamanho em pixels com o celular em pé. */
  private fun tamanho(c: Context, gerente: AppWidgetManager, id: Int): Pair<Int, Int> {
    val o = gerente.getAppWidgetOptions(id)
    val densidade = c.resources.displayMetrics.density
    val info = gerente.getAppWidgetInfo(id)
    fun px(chave: String, padrao: Int?) =
      (o.getInt(chave).takeIf { it > 0 }?.let { it * densidade } ?: (padrao ?: 1).toFloat()).toInt().coerceIn(1, MAXIMO)
    return px(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, info?.minWidth) to px(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, info?.minHeight)
  }

  private const val LADO_ICONE = 96
  /** O Android recusa widgets com imagens muito maiores que a tela. */
  private const val MAXIMO = 1600
}

abstract class WidgetLockin : AppWidgetProvider() {
  override fun onUpdate(c: Context, gerente: AppWidgetManager, ids: IntArray) = atualizar(c)
  override fun onAppWidgetOptionsChanged(c: Context, gerente: AppWidgetManager, id: Int, opcoes: Bundle) = atualizar(c)

  private fun atualizar(c: Context) {
    val pendente = goAsync()
    Widgets.atualizar(c) { pendente?.finish() }
  }
}

class WidgetHoje : WidgetLockin()
class WidgetApps : WidgetLockin()
class WidgetFrase : WidgetLockin()

package expo.modules.lockin

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.PathParser
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * A tela "Agora não.", desenhada por cima do app barrado, e o lembrete da meta, com o mesmo desenho.
 * Nativa para aparecer sem esperar o React.
 */
class TelaBloqueio(private val servico: Service, private val nucleo: Nucleo) {
  private val janelas = servico.getSystemService(WindowManager::class.java)
  private val audio = servico.getSystemService(AudioManager::class.java)
  private val principal = Handler(Looper.getMainLooper())
  private var raiz: View? = null
  private var ultimaFrase: String? = null

  var previa = false
    private set
  val visivel get() = raiz != null
  /** O app sob o lembrete da meta, enquanto ele está na tela. O lembrete não bloqueia nada. */
  var lembrete: String? = null
    private set
  /** Em chamada, de telefone ou de vídeo, ou com o telefone tocando. */
  val emChamada get() = audio.mode != AudioManager.MODE_NORMAL

  private class Conteudo(
    val titulo: String,
    val causa: String,
    val frase: String,
    val sair: () -> Unit,
    /** Rótulo e ação do botão de baixo. */
    val outro: Pair<String, () -> Unit>?,
  )

  /** `aoAparecer` roda depois do primeiro quadro desenhado, para o app barrado nunca ficar à mostra. */
  fun mostrar(app: String, barreira: Barreira, previa: Boolean = false, aoAparecer: () -> Unit = {}) {
    if (visivel && lembrete == null) return
    abrir(doBloqueio(app, barreira), aoAparecer)
    this.previa = previa
    lembrete = null
  }

  /** Lembra da meta do dia. Só tem "Sair", mas o app não fica barrado: dá para abri-lo de novo. */
  fun lembrar(app: String, total: Int, meta: Int, aoSair: () -> Unit) {
    if (visivel) return
    val passou = total > meta
    abrir(Conteudo(
      titulo = if (passou) "Já\ndeu." else "Falta\npouco.",
      causa = Textos.totalDeHoje(total, meta),
      frase = Frases.daMeta(passou, anterior = ultimaFrase).also { ultimaFrase = it },
      sair = { aoSair(); esconder() },
      outro = null,
    ), emPe = true)
    lembrete = app
  }

  /** `emPe`: o app continua atrás da tela, e pode estar deitado; o desenho só cabe em pé. */
  private fun abrir(conteudo: Conteudo, aoAparecer: () -> Unit = {}, emPe: Boolean = false) {
    val anterior = raiz
    principal.removeCallbacksAndMessages(null)
    val v = montar(conteudo, emPe)
    v.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
      override fun onPreDraw(): Boolean {
        v.viewTreeObserver.removeOnPreDrawListener(this)
        principal.postDelayed(aoAparecer, 50)
        return true
      }
    })
    janelas.addView(v, WindowManager.LayoutParams(
      MATCH_PARENT, MATCH_PARENT, TIPO,
      WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
      PixelFormat.OPAQUE,
    ).apply {
      title = "Lock!n"
      if (emPe) screenOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
      }
    })
    anterior?.let { janelas.removeView(it) }
    raiz = v
    vigiarChamada(audio.mode)
  }

  fun esconder() {
    raiz?.let { janelas.removeView(it) }
    raiz = null
    previa = false
    lembrete = null
    principal.removeCallbacksAndMessages(null)
  }

  /** Esta camada cobre a tela de chamada recebida; por isso ela sai quando o telefone toca. */
  private fun vigiarChamada(inicial: Int) {
    principal.postDelayed({
      val modo = audio.mode
      if (modo != inicial && modo != AudioManager.MODE_NORMAL) esconder()
      else if (visivel) vigiarChamada(modo)
    }, 400)
  }

  private fun pedir(barreira: Barreira) {
    val (alvo, motivo) = barreira
    val r = nucleo.estado().regraDe(alvo)
    val resultado = when (motivo) {
      Motivo.Foco -> nucleo.encerrarFoco()
      // No limite máximo não há mais 15 minutos para dar.
      Motivo.Limite -> nucleo.mudar(alvo, if (r.lim < 240) Mudanca(regra = Regra.LIMITE, lim = r.lim + 15) else Mudanca(regra = Regra.LIVRE))
      Motivo.Bloqueado -> nucleo.mudar(alvo, Mudanca(regra = Regra.LIVRE))
      is Motivo.NoHorario -> nucleo.mudar(alvo, Mudanca(horarios = r.horarios - motivo.horario), daTela = true)
    }
    val destino = if (resultado == Resultado.OCUPADA) "lockin://espera?ocupada=1" else "lockin://espera"
    servico.startActivity(Avisos.abrirApp(servico, destino))
    esconder()
  }

  private fun doBloqueio(app: String, barreira: Barreira): Conteudo {
    val (alvo, motivo) = barreira
    val e = nucleo.estado()
    val focoMs = e.focoFim?.let { it - nucleo.agora() } ?: 0
    val focoMin = ((focoMs + MINUTO - 1) / MINUTO).toInt()
    val pendente = e.espera?.id == alvo
    // Perto do fim do timer, esperar 30 minutos demoraria mais do que terminar.
    val podePedir = motivo != Motivo.Foco || focoMs > DURACAO_ESPERA || pendente
    return Conteudo(
      titulo = "Agora\nnão.",
      causa = Textos.bloqueio(nucleo.apps.nome(app), e.grupo(alvo)?.nome, motivo, e.regraDe(alvo).lim, nucleo.tentativasDeHoje(app), focoMin),
      frase = Frases.doBloqueio(nucleo.dadosDaFrase(app), anterior = ultimaFrase).also { ultimaFrase = it },
      sair = { esconder() },
      outro = if (podePedir) (if (pendente) "Ver espera" else "Pedir liberação (30 min de espera)") to { pedir(barreira) } else null,
    )
  }

  @SuppressLint("ViewConstructor")
  private fun montar(conteudo: Conteudo, emPe: Boolean): View {
    val cores = Visual.cores(nucleo.estado().tema)
    val tela = servico.resources.displayMetrics
    val dp = tela.density
    val largura = if (emPe) minOf(tela.widthPixels, tela.heightPixels) else tela.widthPixels
    val altura = if (emPe) maxOf(tela.widthPixels, tela.heightPixels) else tela.heightPixels
    // O desenho foi feito para 390 de largura; aparelhos mais estreitos encolhem na mesma proporção.
    val u = dp * (largura / dp / 390f).coerceIn(0.8f, 1.15f)
    val baixa = altura / u < 760
    fun px(n: Number) = (n.toFloat() * u).toInt()

    fun texto(conteudo: String, tamanho: Number, fonte: String, cor: Int = cores.texto) = TextView(servico).apply {
      text = conteudo
      setTextColor(cor)
      setTextSize(TypedValue.COMPLEX_UNIT_PX, tamanho.toFloat() * u)
      typeface = Visual.fonte(servico, fonte)
      includeFontPadding = false
    }

    fun botao(rotulo: String, altura: Int, cheio: Boolean, acao: () -> Unit) =
      texto(rotulo, if (cheio) 17 else 16, if (cheio) "Archivo-Bold" else "Archivo-SemiBold", if (cheio) cores.fundo else cores.texto).apply {
        gravity = Gravity.CENTER
        minHeight = px(altura)
        isClickable = true
        isFocusable = true
        if (cheio) background = GradientDrawable().apply { cornerRadius = 18 * u; setColor(cores.texto) }
        setOnClickListener { acao() }
      }

    val coluna = LinearLayout(servico).apply {
      orientation = LinearLayout.VERTICAL
      addView(Desenho(servico, LOGO_LARGURA, LOGO_ALTURA, listOf(LOGO_LETRAS to cores.texto, LOGO_EXCLAMACAO to cores.acento)),
        LinearLayout.LayoutParams(px(80), px(28)).apply { bottomMargin = px(20) })
      val barras = (0 until 30).joinToString("") { i -> "M%.2f 0h7v200h-7z".format(java.util.Locale.US, 0.5 + i * 11.52) }
      addView(Desenho(servico, 342f, 200f, listOf(barras to cores.acento), esticar = true),
        LinearLayout.LayoutParams(MATCH_PARENT, px(if (baixa) 72 else 140)))
      addView(texto(conteudo.titulo, if (baixa) 104 else 128, "ArchivoExtraCondensed-Bold").apply {
        letterSpacing = -0.02f
        setLineSpacing(0f, 0.95f)
        ViewCompat.setAccessibilityHeading(this, true)
      }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = px(16) })
      addView(texto(conteudo.causa, 17, "Archivo-Regular").apply { setLineSpacing(0f, 1.2f) },
        LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = px(16) })
      addView(texto(conteudo.frase, 20, "Archivo-SemiBold", cores.acento).apply { setLineSpacing(0f, 1.15f) },
        LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = px(14) })
      addView(View(servico), LinearLayout.LayoutParams(0, 0, 1f))
      addView(botao("Sair", 60, cheio = true, conteudo.sair), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
      conteudo.outro?.let { (rotulo, acao) ->
        addView(botao(rotulo, 52, cheio = false, acao),
          LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = px(8) })
      }
    }

    return object : FrameLayout(servico) {
      override fun dispatchKeyEvent(evento: KeyEvent): Boolean {
        if (evento.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(evento)
        if (evento.action == KeyEvent.ACTION_UP) conteudo.sair()
        return true
      }
    }.apply {
      setBackgroundColor(cores.fundo)
      addView(coluna, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
      coluna.setPadding(px(24), px(60), px(24), px(28))
      ViewCompat.setOnApplyWindowInsetsListener(this) { _, i ->
        val b = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        coluna.setPadding(px(24) + b.left, maxOf(px(60), b.top + px(16)), px(24) + b.right, maxOf(px(28), b.bottom + px(12)))
        i
      }
    }
  }

  /** Desenha caminhos SVG de uma cor só. */
  @SuppressLint("ViewConstructor")
  private class Desenho(c: Context, private val l: Float, private val a: Float, partes: List<Pair<String, Int>>, private val esticar: Boolean = false) : View(c) {
    private val partes = partes.map { (d, cor) ->
      val caminho: Path = PathParser.createPathFromPathData(d)
      caminho to Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cor }
    }

    override fun onDraw(canvas: Canvas) {
      val x = width / l
      val y = height / a
      if (esticar) canvas.scale(x, y) else minOf(x, y).let { canvas.scale(it, it) }
      partes.forEach { (p, tinta) -> canvas.drawPath(p, tinta) }
    }
  }

  private companion object {
    @Suppress("DEPRECATION")
    val TIPO = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      else WindowManager.LayoutParams.TYPE_PHONE
    const val LOGO_LARGURA = 2104f
    const val LOGO_ALTURA = 736f
    const val LOGO_EXCLAMACAO = "M1604 0h115V561h-115zM1604 609h115V724h-115z"
    const val LOGO_LETRAS = "M0 724.2V0H130.6V610.8H335V724.2ZM551.1 736.2Q491.9 736.2 453.1 708.3Q414.3 680.3 394.9 619.3Q375.4 558.3 375.4 461Q375.4 362.9 394.9 302.3Q414.3 241.7 453.1 213.3Q491.9 185 551.1 185Q610.3 185 649.5 213.3Q688.7 241.7 708.2 302.3Q727.7 362.9 727.7 461Q727.7 558.3 708.2 619.3Q688.7 680.3 649.5 708.3Q610.3 736.2 551.1 736.2ZM551.1 640Q572.5 640 584.8 626.8Q597.2 613.7 602.8 582.7Q608.5 551.7 608.5 498.9V423.3Q608.5 369.6 602.8 338.7Q597.2 307.7 584.8 294.5Q572.5 281.2 551.1 281.2Q530.7 281.2 517.9 294.5Q505.2 307.7 499.9 338.7Q494.7 369.6 494.7 423.3V498.9Q494.7 551.7 499.9 582.7Q505.2 613.7 517.9 626.8Q530.7 640 551.1 640ZM953.3 736.2Q892.2 736.2 854.8 706.7Q817.4 677.2 800.4 616.2Q783.4 555.2 783.4 461Q783.4 362.9 802 301.9Q820.5 240.9 858.7 212.9Q896.9 185 955.7 185Q999.1 185 1030.3 197.1Q1061.5 209.1 1080.9 234.6Q1100.3 260.1 1109.3 301.7Q1118.3 343.2 1118.3 402.2H1004.4Q1004.4 357.3 1001 330.7Q997.5 304 987.3 292.6Q977.1 281.2 956.3 281.2Q939.3 281.2 927 293.3Q914.7 305.4 908.7 335.9Q902.7 366.4 902.7 423.3V500.4Q902.7 538.3 906.5 570.2Q910.3 602 921.8 621Q933.4 640 955.2 640Q975 640 986.2 629.4Q997.4 618.7 1002.1 592.5Q1006.9 566.2 1006.9 519.8H1118.3Q1118.3 570.7 1109.4 610.5Q1100.5 650.4 1081.2 678.6Q1061.9 706.7 1030.3 721.5Q998.7 736.2 953.3 736.2ZM1188 724.2V0H1303V400L1419.1 197H1539.1L1414.9 401.1L1543.9 724.2H1419.6L1338 518.2L1303 576.5V724.2ZM1779 724.2V197H1878.1L1885.6 261.5H1889.6Q1901.4 234.3 1917 217.6Q1932.7 200.8 1953.2 192.9Q1973.7 185 1998.6 185Q2036.1 185 2059.2 199.7Q2082.3 214.3 2093 244Q2103.7 273.7 2103.7 319.9V724.2H1988.6V353.9Q1988.6 341.2 1986.8 330.4Q1985 319.6 1980.9 311.5Q1976.7 303.5 1969.2 299.1Q1961.7 294.6 1950.2 294.6Q1931.7 294.6 1919 308.5Q1906.4 322.3 1900.2 349.4Q1894 376.5 1894 417.5V724.2Z"
  }
}

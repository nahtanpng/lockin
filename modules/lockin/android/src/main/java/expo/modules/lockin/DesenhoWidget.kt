package expo.modules.lockin

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.PathParser
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Desenha os widgets em imagem, porque um widget do Android não aceita fontes próprias nem gráficos.
 * O mostrador repete a geometria de `src/app/(tabs)/index.tsx`, num quadro de 320 por 320.
 */
class DesenhoWidget(
  private val densidade: Float,
  private val cores: Visual.Cores,
  private val fonte: (String) -> Typeface,
  private val icone: (String) -> Bitmap?,
) {
  private fun dp(n: Number) = n.toFloat() * densidade

  /** Mostrador do dia com os apps mais usados embaixo; baixo demais, fica só o mostrador. */
  fun hoje(largura: Int, altura: Int, r: Resumo): Bitmap = desenhar(largura, altura, r) { c ->
    val rodape = if (r.apps.isEmpty() || altura < dp(150)) 0f else dp(44)
    val lado = min(largura.toFloat(), altura - rodape) - dp(if (rodape > 0) 12 else 16)
    val topo = (altura - rodape - lado) / 2
    mostrador(c, (largura - lado) / 2, topo, lado, r)
    if (rodape > 0) fileira(c, dp(12), largura - dp(12), altura - rodape - dp(4), r)
  }

  /** Mostrador e apps mais usados: lado a lado, empilhados com a frase se for alto, ou só o total e a lista se for estreito. */
  fun apps(largura: Int, altura: Int, r: Resumo): Bitmap = desenhar(largura, altura, r) { c ->
    val margem = dp(16)
    if (altura >= dp(270)) {
      val pe = altura - margem - dp(38)
      val lado = min(altura * 0.46f, largura - dp(16))
      mostrador(c, (largura - lado) / 2, dp(8), lado, r)
      lista(c, RectF(margem, lado + dp(10), largura - margem, pe - dp(10)), r)
      paragrafo(c, r.frase, RectF(margem, pe, largura - margem, altura - margem), dp(15), cores.acento, centro = true)
    } else if (largura >= dp(250)) {
      val lado = min(altura - dp(16), largura * 0.41f)
      mostrador(c, dp(8), (altura - lado) / 2, lado, r)
      lista(c, RectF(dp(8) + lado + dp(10), margem, largura - margem, altura - margem), r)
    } else {
      val total = tinta("ArchivoExtraCondensed-Bold", dp(40), cores.texto)
      val topo = margem + altura(total)
      c.drawText(Textos.dur(r.minutos), margem, topo, total)
      lista(c, RectF(margem, topo + dp(12), largura - margem, altura - margem), r)
    }
  }

  /** A frase da hora e, menor, o total do dia. Não depende da permissão de uso. */
  fun frase(largura: Int, altura: Int, r: Resumo): Bitmap = createBitmap(largura, altura).also { imagem ->
    val c = Canvas(imagem)
    val margem = dp(16)
    val topo = min(dp(14), altura * 0.14f)
    val linha = tinta("Archivo-Regular", dp(12), cores.mudo)
    caber(linha, Textos.rodape(r), largura - 2 * margem)
    val base = altura - topo - linha.fontMetrics.descent
    c.drawText(Textos.rodape(r), margem, base, linha)
    paragrafo(c, r.frase, RectF(margem, topo, largura - margem, base - linha.textSize - dp(4)), dp(24), cores.texto, centro = false)
  }

  private fun desenhar(largura: Int, altura: Int, r: Resumo, corpo: (Canvas) -> Unit): Bitmap {
    val imagem = createBitmap(largura, altura)
    val c = Canvas(imagem)
    if (r.permitido) corpo(c) else aviso(c, Textos.SEM_ACESSO, RectF(dp(16), dp(16), largura - dp(16), altura - dp(16)), centro = true)
    return imagem
  }

  private fun mostrador(c: Canvas, x: Float, y: Float, lado: Float, r: Resumo) = c.withSave {
    translate(x, y)
    val escala = lado / 320f
    scale(escala, escala)
    pinos(this, 104f, 3f, cores.linha) { if (it > r.blocoAgora) 108f else 0f }
    pinos(this, 104f, 4f, cores.texto) { if (it <= r.blocoAgora) 108f + min(15f, r.blocos[it]) * 2.3f else 0f }
    val ponto = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cores.acento }
    r.tentativas.forEach { i -> val a = angulo(i); drawCircle(160 + cos(a) * 153, 160 + sin(a) * 153, 4f, ponto) }

    val completo = lado >= dp(230)
    if (completo) {
      val h = tinta("Archivo-Regular", 12f, cores.mudo, Paint.Align.CENTER)
      drawText("0h", 160f, 80f, h); drawText("6h", 243f, 164f, h); drawText("12h", 160f, 248f, h); drawText("18h", 76f, 164f, h)
    }
    // No tamanho pequeno somem as horas, e o total e a meta crescem para continuar legíveis.
    val texto = Textos.dur(r.minutos)
    val total = tinta("ArchivoExtraCondensed-Bold", if (completo) 72f else 92f, cores.texto, Paint.Align.CENTER)
    caber(total, texto, if (completo) 140f else 172f)
    val meta = if (completo) Textos.meta(r.minutos, r.meta) else Textos.metaCurta(r.minutos, r.meta)
    val passou = r.minutos > r.meta
    val pequeno = tinta(
      if (completo) "Archivo-Regular" else "Archivo-SemiBold",
      if (completo) 14f else (dp(12) / escala).coerceIn(14f, 28f),
      if (passou && !completo) cores.acento else cores.mudo, Paint.Align.CENTER,
    )
    caber(pequeno, meta, 140f)
    val vao = pequeno.textSize * 0.75f
    val base = 160 + (altura(total) - vao - altura(pequeno)) / 2
    drawText(texto, 160f, base, total)
    drawText(meta, 160f, base + vao + altura(pequeno), pequeno)
  }

  /** Ícone e tempo dos apps mais usados, em colunas. */
  private fun fileira(c: Canvas, x: Float, direita: Float, y: Float, r: Resumo) {
    val linhas = r.apps.take(((direita - x) / dp(46)).toInt().coerceIn(1, 5).coerceAtMost(if (direita - x < dp(230)) 3 else 5))
    val coluna = min(dp(68), (direita - x) / linhas.size)
    var meio = (x + direita - coluna * (linhas.size - 1)) / 2
    val tempo = tinta("ArchivoCondensed-SemiBold", dp(13), cores.texto, Paint.Align.CENTER)
    for (a in linhas) {
      marca(c, a, meio - dp(11), y, dp(22))
      c.drawText(Textos.dur(Math.round(a.minutos)), meio, y + dp(27) + altura(tempo), tempo)
      meio += coluna
    }
  }

  private fun marca(c: Canvas, a: AppUsado, x: Float, y: Float, lado: Float) {
    icone(a.id)?.let {
      val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { if (a.barrado) alpha = 102 }
      c.drawBitmap(it, null, RectF(x, y, x + lado, y + lado), p)
    }
    if (a.barrado) cadeado(c, x + lado - dp(3), y + lado - dp(4))
  }

  private fun lista(c: Canvas, area: RectF, r: Resumo) {
    if (r.apps.isEmpty()) return aviso(c, Textos.SEM_USO, area, centro = false)
    val cabem = (area.height() / dp(34)).toInt().coerceIn(1, 6)
    val linhas = r.apps.take(cabem)
    val passo = min(dp(46), area.height() / linhas.size)
    val maior = linhas.first().minutos.coerceAtLeast(1f)
    var y = area.top + (area.height() - passo * linhas.size) / 2
    for (a in linhas) {
      linha(c, area.left, area.right, y, passo, a, maior)
      y += passo
    }
  }

  private fun linha(c: Canvas, x: Float, direita: Float, y: Float, passo: Float, a: AppUsado, maior: Float) {
    val risco = dp(2)
    val lado = min(dp(24), passo - risco - dp(6))
    val meio = y + (passo - risco) / 2
    marca(c, a, x, meio - lado / 2, lado)

    val tempo = tinta("ArchivoCondensed-SemiBold", dp(18), cores.texto, Paint.Align.RIGHT)
    val duracao = Textos.dur(Math.round(a.minutos))
    c.drawText(duracao, direita, meio + altura(tempo) / 2, tempo)

    val nome = tinta("Archivo-SemiBold", dp(13), cores.texto)
    val inicio = x + lado + dp(9)
    val cabe = direita - tempo.measureText(duracao) - dp(6) - inicio
    c.drawText(TextUtils.ellipsize(a.nome, nome, cabe, TextUtils.TruncateAt.END).toString(), inicio, meio + altura(nome) / 2, nome)

    val fundo = y + passo
    c.drawRect(x, fundo - risco, direita, fundo, Paint().apply { color = cores.baixo })
    c.drawRect(x, fundo - risco, x + (direita - x) * (a.minutos / maior), fundo, Paint().apply { color = cores.texto })
  }

  private fun cadeado(c: Canvas, x: Float, y: Float) = c.withSave {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    drawCircle(x, y, dp(8), p.apply { color = cores.fundo })
    drawCircle(x, y, dp(6.5), p.apply { color = cores.acento })
    translate(x, y)
    scale(dp(8) / 18, dp(8) / 18)
    translate(-12f, -12f)
    drawPath(PathParser.createPathFromPathData("M5 11h14v9H5z"), p.apply { color = cores.fundo })
    drawPath(PathParser.createPathFromPathData("M8 11V8a4 4 0 0 1 8 0v3"), p.apply { style = Paint.Style.STROKE; strokeWidth = 2.6f })
  }

  private fun aviso(c: Canvas, texto: String, area: RectF, centro: Boolean) =
    paragrafo(c, texto, area, dp(14), cores.mudo, centro)

  /** Texto em até duas linhas (ou quantas couberem), no maior tamanho que cabe na área. */
  private fun paragrafo(c: Canvas, texto: String, area: RectF, maior: Float, cor: Int, centro: Boolean) {
    val largura = area.width().toInt().coerceAtLeast(1)
    var p = tinta("Archivo-SemiBold", maior, cor)
    fun bloco() = StaticLayout.Builder.obtain(texto, 0, texto.length, p, largura).setIncludePad(false)
      .setAlignment(if (centro) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL).build()
    var b = bloco()
    while ((b.height > area.height() || b.lineCount > 3) && p.textSize > dp(9)) {
      p = tinta("Archivo-SemiBold", p.textSize - dp(1), cor)
      b = bloco()
    }
    c.withSave { translate(area.left, area.top + (area.height() - b.height) / 2); b.draw(this) }
  }

  private fun angulo(i: Int) = ((i + 0.5) / BLOCOS * 2 * PI - PI / 2).toFloat()

  /** `ate` devolve o raio externo de cada pino, ou 0 para pular. */
  private fun pinos(c: Canvas, de: Float, espessura: Float, cor: Int, ate: (Int) -> Float) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cor; strokeWidth = espessura }
    for (i in 0 until BLOCOS) {
      val r = ate(i)
      if (r == 0f) continue
      val x = cos(angulo(i))
      val y = sin(angulo(i))
      c.drawLine(160 + x * de, 160 + y * de, 160 + x * r, 160 + y * r, p)
    }
  }

  private fun tinta(nome: String, tamanho: Float, cor: Int, lado: Paint.Align = Paint.Align.LEFT) =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonte(nome); textSize = tamanho; color = cor; textAlign = lado }

  private fun caber(p: Paint, texto: String, maximo: Float) {
    val l = p.measureText(texto)
    if (l > maximo) p.textSize *= maximo / l
  }

  /** Altura de um algarismo: centraliza pelo que se vê, não pela caixa da fonte. */
  private fun altura(p: Paint): Float = android.graphics.Rect().also { p.getTextBounds("0", 0, 1, it) }.height().toFloat()
}

package com.ezragubbay.alva.ui.reading

import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import org.scilab.forge.jlatexmath.NewCommandMacro
import org.scilab.forge.jlatexmath.TeXConstants
import org.scilab.forge.jlatexmath.TeXFormula
import org.scilab.forge.jlatexmath.TeXIcon
import ru.noties.jlatexmath.awt.AndroidGraphics2D
import ru.noties.jlatexmath.awt.Color
import ru.noties.jlatexmath.awt.Insets

/** A typeset formula, measured in pixels. [depth] is how far it reaches below the text baseline. */
class MathIcon(val icon: TeXIcon) {
    val width: Int get() = icon.iconWidth
    val height: Int get() = icon.iconHeight
    val depth: Int get() = icon.iconDepth
}

/** The commands Alva for the desktop ships with, defined once. */
private val macros by lazy {
    runCatching {
        NewCommandMacro.addNewCommand("argmin", "\\mathop{\\mathrm{arg\\,min}}", 0)
        NewCommandMacro.addNewCommand("argmax", "\\mathop{\\mathrm{arg\\,max}}", 0)
        NewCommandMacro.addNewCommand("KL", "\\mathrm{KL}", 0)
    }
}

private val FAILED = Any()
private val cache = LruCache<String, Any>(400)

/** Typesets [tex], or returns null when it is not valid TeX. Results are kept, so a redraw costs nothing. */
fun mathIcon(tex: String, sizePx: Float, argb: Int, display: Boolean): MathIcon? {
    val key = "$display|$sizePx|$argb|$tex"
    cache.get(key)?.let { return it as? MathIcon }
    val made =
        try {
            macros
            val icon =
                TeXFormula(tex)
                    .TeXIconBuilder()
                    .setStyle(if (display) TeXConstants.STYLE_DISPLAY else TeXConstants.STYLE_TEXT)
                    .setSize(sizePx)
                    .setFGColor(Color(argb))
                    .build()
            // The typesetter pads every formula; inside a sentence that reads as stray spaces.
            if (!display) icon.setInsets(Insets(0, 1, 0, 1), true)
            MathIcon(icon)
        } catch (_: Throwable) {
            // The typesetter throws on TeX it cannot read, and on some inputs fails in other ways; all mean "show source".
            null
        }
    cache.put(key, made ?: FAILED)
    return made
}

@Composable
fun MathCanvas(icon: MathIcon, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawIntoCanvas { canvas ->
            val graphics = AndroidGraphics2D()
            graphics.setCanvas(canvas.nativeCanvas)
            icon.icon.paintIcon(null, graphics, 0, 0)
        }
    }
}

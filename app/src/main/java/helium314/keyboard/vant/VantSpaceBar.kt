// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.vant

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.getSecondaryLocales
import helium314.keyboard.latin.utils.prefs

/**
 * Vant : le texte de la barre d'espace.
 *
 * Affiche les langues actives en codes courts, discrètement : « fr · nb · en ».
 * Pas de compteur, pas de nom de région. Rien n'est affiché s'il n'y a qu'une seule langue,
 * ou si le réglage « Langues sur la barre d'espace » est coupé.
 * Si un texte personnalisé est saisi dans Apparence, c'est HeliBoard qui le dessine.
 */
object VantSpaceBar {
    private const val TAG = "VantSpaceBar"

    const val PREF_SHOW_LANGUAGES = "vant_spacebar_languages"
    const val DEFAULT_SHOW_LANGUAGES = true

    /** Opacité des codes de langue et des points, par rapport à la couleur du thème. */
    private const val LETTER_ALPHA = 0.5f
    private const val DOT_ALPHA = 0.28f
    /** Espace de chaque côté d'un point, en fraction de la taille du texte. */
    private const val GAP = 0.22f
    private const val DOT = "·"

    @Volatile private var showLanguages = DEFAULT_SHOW_LANGUAGES
    private var initialized = false

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
        if (key == PREF_SHOW_LANGUAGES) showLanguages = p.getBoolean(PREF_SHOW_LANGUAGES, DEFAULT_SHOW_LANGUAGES)
    }

    @JvmStatic
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        try {
            val prefs = context.prefs()
            showLanguages = prefs.getBoolean(PREF_SHOW_LANGUAGES, DEFAULT_SHOW_LANGUAGES)
            prefs.registerOnSharedPreferenceChangeListener(prefListener)
        } catch (e: Exception) {
            Log.w(TAG, "init failed", e)
        }
    }

    /**
     * Dessine le texte de la barre d'espace à la façon de Vant.
     * Renvoie false quand HeliBoard doit s'en charger (texte personnalisé), true sinon.
     */
    @JvmStatic
    fun draw(
        keyboard: Keyboard?, key: Key, canvas: Canvas, paint: Paint,
        textSize: Float, color: Int, animAlpha: Int, horizontalMargin: Int
    ): Boolean {
        if (Settings.getValues().mSpaceBarText.isNotEmpty()) return false
        if (!showLanguages || keyboard == null) return true
        val codes = try {
            languageCodes(keyboard)
        } catch (e: Exception) {
            Log.w(TAG, "could not read languages", e)
            return true
        }
        if (codes.size < 2) return true

        val oldAlign = paint.textAlign
        paint.textAlign = Paint.Align.LEFT
        paint.typeface = Typeface.DEFAULT
        paint.textScaleX = 1f
        paint.clearShadowLayer()
        paint.textSize = textSize

        // largeur totale, pour centrer ; on réduit le texte s'il ne tient pas
        var total = totalWidth(codes, paint)
        val available = (key.width - horizontalMargin * 2).coerceAtLeast(1)
        if (total > available) {
            paint.textSize = textSize * available / total
            total = totalWidth(codes, paint)
        }
        val gap = paint.textSize * GAP
        val dotWidth = paint.measureText(DOT)
        val descent = paint.descent()
        val textHeight = -paint.ascent() + descent
        val baseline = key.height / 2f + textHeight / 2f - descent

        paint.color = color
        val letterAlpha = (animAlpha * LETTER_ALPHA).toInt().coerceIn(0, 255)
        val dotAlpha = (animAlpha * DOT_ALPHA).toInt().coerceIn(0, 255)
        var x = (key.width - total) / 2f
        for ((index, code) in codes.withIndex()) {
            if (index > 0) {
                x += gap
                paint.alpha = dotAlpha
                canvas.drawText(DOT, x, baseline, paint)
                x += dotWidth + gap
            }
            paint.alpha = letterAlpha
            canvas.drawText(code, x, baseline, paint)
            x += paint.measureText(code)
        }
        paint.textAlign = oldAlign
        return true
    }

    private fun totalWidth(codes: List<String>, paint: Paint): Float {
        val gap = paint.textSize * GAP
        var width = (codes.size - 1) * (paint.measureText(DOT) + 2 * gap)
        for (code in codes) width += paint.measureText(code)
        return width
    }

    /** Langue du clavier affiché, puis ses langues secondaires : « fr », « nb », « en ». */
    private fun languageCodes(keyboard: Keyboard): List<String> {
        val subtype = keyboard.mId.subtype
        val codes = ArrayList<String>()
        codes.add(subtype.locale.language)
        for (locale in getSecondaryLocales(subtype.rawSubtype.extraValue)) codes.add(locale.language)
        return codes.filter { it.isNotEmpty() }.distinct()
    }
}

// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.vant

import android.content.SharedPreferences

/**
 * Vant : la couleur d'accent des thèmes Vant, c'est-à-dire celle de la touche Entrée.
 * Elle sert aussi aux petits rappels de la même teinte : majuscule verrouillée, catégorie
 * d'émojis choisie, élément épinglé du presse-papier, tracé de la saisie par glissement.
 */
object VantAccent {
    const val PREF_ACCENT = "vant_accent_color"
    const val DEFAULT_ACCENT = 0xFFFF5A36.toInt()

    /** Couleurs proposées dans Réglages > Vant. La première est l'orange Vant. */
    val PRESETS: List<Pair<String, Int>> = listOf(
        "Orange Vant" to DEFAULT_ACCENT,
        "Ambre" to 0xFFF2A900.toInt(),
        "Vert" to 0xFF2FB67C.toInt(),
        "Bleu" to 0xFF3B82F6.toInt(),
        "Violet" to 0xFF8B5CF6.toInt(),
        "Rose" to 0xFFEC4899.toInt(),
        "Gris" to 0xFF8A9099.toInt(),
    )

    @JvmStatic
    fun get(prefs: SharedPreferences): Int = prefs.getInt(PREF_ACCENT, DEFAULT_ACCENT)
}

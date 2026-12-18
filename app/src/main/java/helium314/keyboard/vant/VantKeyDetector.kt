// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.vant

import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyDetector

/**
 * Le détecteur de touches de Vant, utilisé par le clavier principal à la place de celui de
 * HeliBoard. Il commence par demander à HeliBoard quelle touche est sous le doigt, puis
 * regarde si une lettre voisine est plus probable d'après les habitudes des pouces.
 *
 * Règles de prudence :
 * - seules les lettres sont concernées : espace, effacer, majuscule et les autres ne bougent pas ;
 * - un appui net au centre d'une touche gagne toujours ;
 * - tant que Vant n'a pas assez appris sur les deux touches en jeu, rien ne change.
 */
class VantKeyDetector(
    keyHysteresisDistance: Float,
    keyHysteresisDistanceForSlidingModifier: Float
) : KeyDetector(keyHysteresisDistance, keyHysteresisDistanceForSlidingModifier) {

    override fun detectHitKey(x: Int, y: Int): Key? {
        val base = super.detectHitKey(x, y)
        if (base == null || !VantThumbs.isAdaptationEnabled() || !VantThumbs.isLearnable(base)) return base
        val keyboard = getKeyboard() ?: return base
        val touchX = getTouchX(x)
        val touchY = getTouchY(y)
        if (isClearlyInside(base, touchX, touchY)) return base

        val baseLearned = VantThumbs.adjustedDistance(keyboard, base, touchX, touchY)
        var best = base
        var bestDistance = if (baseLearned >= 0f) baseLearned else VantThumbs.plainDistance(base, touchX, touchY)
        for (key in keyboard.getNearestKeys(touchX, touchY)) {
            if (key === base || !VantThumbs.isLearnable(key)) continue
            val learned = VantThumbs.adjustedDistance(keyboard, key, touchX, touchY)
            // sans rien d'appris ni d'un côté ni de l'autre, on garde le choix de HeliBoard
            if (learned < 0f && baseLearned < 0f) continue
            val distance = if (learned >= 0f) learned else VantThumbs.plainDistance(key, touchX, touchY)
            if (distance < bestDistance) {
                bestDistance = distance
                best = key
            }
        }
        return best
    }

    /** L'appui est dans la moitié centrale de la touche, en largeur comme en hauteur. */
    private fun isClearlyInside(key: Key, touchX: Int, touchY: Int): Boolean {
        val w = key.width
        val h = key.height
        return touchX > key.x + w * 0.25f && touchX < key.x + w * 0.75f
                && touchY > key.y + h * 0.25f && touchY < key.y + h * 0.75f
    }
}

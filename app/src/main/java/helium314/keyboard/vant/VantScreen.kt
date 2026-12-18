// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.vant

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.preferences.Preference
import helium314.keyboard.settings.preferences.PreferenceCategory
import java.util.Locale
import kotlin.math.abs

/** Adresse de l'écran Vant dans la navigation des réglages. */
const val VANT_DESTINATION = "vant"

/**
 * Écran de réglages de Vant : les deux interrupteurs, ce que le clavier a appris,
 * et le nombre de retours arrière par jour pour mesurer si l'adaptation aide.
 * Les textes sont écrits ici en français, volontairement, pour garder Vant dans un seul dossier.
 */
@Composable
fun VantScreen(onClickBack: () -> Unit) {
    val context = LocalContext.current
    VantThumbs.init(context.applicationContext)
    val prefs = context.prefs()
    var adaptation by remember {
        mutableStateOf(prefs.getBoolean(VantThumbs.PREF_ADAPTATION, VantThumbs.DEFAULT_ADAPTATION))
    }
    var learning by remember {
        mutableStateOf(prefs.getBoolean(VantThumbs.PREF_LEARNING, VantThumbs.DEFAULT_LEARNING))
    }
    // changer ce nombre force l'écran à relire les chiffres après un effacement
    var refresh by remember { mutableStateOf(0) }
    var confirmForget by remember { mutableStateOf(false) }
    var confirmForgetAll by remember { mutableStateOf(false) }

    SearchSettingsScreen(
        onClickBack = onClickBack,
        title = "Vant",
        settings = emptyList(),
    ) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)) { innerPadding ->
            Column(
                Modifier.verticalScroll(rememberScrollState()).then(Modifier.padding(innerPadding))
            ) {
                PreferenceCategory("Adaptation aux pouces")
                Preference(
                    name = "Adapter les touches à mes pouces",
                    description = "Choisit la lettre d'après l'endroit où tes pouces tombent d'habitude. " +
                            "Coupe-le pour comparer avec le clavier d'origine.",
                    onClick = {
                        adaptation = !adaptation
                        prefs.edit { putBoolean(VantThumbs.PREF_ADAPTATION, adaptation) }
                    }
                ) {
                    Switch(checked = adaptation, onCheckedChange = {
                        adaptation = it
                        prefs.edit { putBoolean(VantThumbs.PREF_ADAPTATION, it) }
                    })
                }
                Preference(
                    name = "Continuer à apprendre",
                    description = "Enregistre où tombe chaque appui sur une lettre. Tout reste sur ce téléphone.",
                    onClick = {
                        learning = !learning
                        prefs.edit { putBoolean(VantThumbs.PREF_LEARNING, learning) }
                    }
                ) {
                    Switch(checked = learning, onCheckedChange = {
                        learning = it
                        prefs.edit { putBoolean(VantThumbs.PREF_LEARNING, it) }
                    })
                }

                PreferenceCategory("Ce que Vant a appris")
                val offsets = remember(refresh) { VantThumbs.learnedOffsets() }
                val learned = remember(refresh) { VantThumbs.learnedKeyCount() }
                InfoText(
                    if (learned == 0)
                        "Rien pour l'instant. Il faut ${VantThumbs.MIN_SAMPLES} appuis sur une lettre avant que Vant s'en serve."
                    else
                        "$learned lettres apprises. Écart moyen par rapport au centre de la touche, en pourcentage de sa taille :"
                )
                if (offsets.isNotEmpty())
                    InfoText(offsets.joinToString("\n") { (letter, dx, dy) -> "$letter : ${describe(dx, dy)}" })

                PreferenceCategory("Retours arrière par jour")
                val days = remember(refresh) { VantThumbs.dayStats().take(14) }
                if (days.isEmpty())
                    InfoText("Pas encore de données.")
                else
                    InfoText(days.joinToString("\n") { (name, day) ->
                        val percent = if (day.keys > 0)
                            String.format(Locale.FRANCE, "%.1f", day.deletes * 100f / day.keys)
                        else "–"
                        "$name : ${day.keys} lettres, ${day.deletes} retours arrière ($percent %), " +
                                "${day.adapted} lettres changées par Vant"
                    })
                InfoText(
                    "Pour comparer : note le pourcentage sur quelques jours avec l'adaptation, " +
                            "puis sur quelques jours sans."
                )

                PreferenceCategory("Effacer")
                Preference(
                    name = "Oublier mes pouces",
                    description = "Efface ce que Vant a appris. Les chiffres par jour sont gardés.",
                    onClick = { confirmForget = true }
                )
                Preference(
                    name = "Tout effacer",
                    description = "Efface aussi les chiffres par jour.",
                    onClick = { confirmForgetAll = true }
                )
            }
        }
    }

    if (confirmForget)
        ConfirmDialog(
            text = "Oublier ce que Vant a appris sur tes pouces ?",
            onConfirm = { VantThumbs.forgetThumbs(); refresh++; confirmForget = false },
            onDismiss = { confirmForget = false }
        )
    if (confirmForgetAll)
        ConfirmDialog(
            text = "Tout effacer, y compris les chiffres par jour ?",
            onConfirm = { VantThumbs.forgetEverything(); refresh++; confirmForgetAll = false },
            onDismiss = { confirmForgetAll = false }
        )
}

@Composable
private fun InfoText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun ConfirmDialog(text: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Effacer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

private fun describe(dx: Int, dy: Int): String {
    val horizontal = when {
        dx > 0 -> "${abs(dx)} % à droite"
        dx < 0 -> "${abs(dx)} % à gauche"
        else -> "centré"
    }
    val vertical = when {
        dy > 0 -> "${abs(dy)} % plus bas"
        dy < 0 -> "${abs(dy)} % plus haut"
        else -> "à la bonne hauteur"
    }
    return "$horizontal, $vertical"
}

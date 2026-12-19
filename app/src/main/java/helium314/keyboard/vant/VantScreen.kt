// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.vant

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardSwitcher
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
    var spaceBarLanguages by remember {
        mutableStateOf(prefs.getBoolean(VantSpaceBar.PREF_SHOW_LANGUAGES, VantSpaceBar.DEFAULT_SHOW_LANGUAGES))
    }
    var accent by remember { mutableStateOf(VantAccent.get(prefs)) }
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
                VantHeader()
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

                PreferenceCategory("Touche Entrée")
                InfoText("Couleur de la touche Entrée, dans les thèmes Vant. Elle sert aussi aux petits rappels du clavier, comme la majuscule verrouillée.")
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for ((name, color) in VantAccent.PRESETS) {
                        val selected = color == accent
                        Canvas(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable(onClickLabel = name) {
                                    accent = color
                                    prefs.edit { putInt(VantAccent.PREF_ACCENT, color) }
                                    KeyboardSwitcher.getInstance().setThemeNeedsReload()
                                }
                        ) {
                            drawCircle(color = Color(color), radius = size.minDimension / 2f - if (selected) 5.dp.toPx() else 0f)
                        }
                    }
                }

                PreferenceCategory("Barre d'espace")
                Preference(
                    name = "Langues sur la barre d'espace",
                    description = "Affiche les langues actives, discrètement. Rien ne s'affiche avec une seule langue.",
                    onClick = {
                        spaceBarLanguages = !spaceBarLanguages
                        prefs.edit { putBoolean(VantSpaceBar.PREF_SHOW_LANGUAGES, spaceBarLanguages) }
                    }
                ) {
                    Switch(checked = spaceBarLanguages, onCheckedChange = {
                        spaceBarLanguages = it
                        prefs.edit { putBoolean(VantSpaceBar.PREF_SHOW_LANGUAGES, it) }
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
                val map = remember(refresh) { VantThumbs.thumbMap() }
                if (map.isNotEmpty()) {
                    ThumbMap(map)
                    InfoText("Le cercle est le centre de la touche, le point orange l'endroit où ton pouce tombe en moyenne. Les touches pâles n'ont pas encore assez d'appuis.")
                }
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

private val VantInkColor = Color(0xFF14161A)
private val VantOrangeColor = Color(0xFFFF5A36)

/** En-tête Vant : le symbole (une touche et son point décalé), le nom et la promesse. */
@Composable
fun VantHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(48.dp)) {
            val side = size.minDimension
            drawRoundRect(
                color = VantInkColor,
                topLeft = Offset(side * 0.06f, side * 0.06f),
                size = Size(side * 0.88f, side * 0.88f),
                cornerRadius = CornerRadius(side * 0.23f)
            )
            drawCircle(color = VantOrangeColor, radius = side * 0.13f, center = Offset(side * 0.61f, side * 0.59f))
        }
        Column {
            Text(
                text = "vant",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Il apprend tes habitudes, elles restent chez toi.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** La carte des pouces : chaque lettre à sa place sur le clavier, avec le point où le pouce tombe. */
@Composable
private fun ThumbMap(keys: List<VantThumbs.MapKey>) {
    val left = keys.minOf { it.kx - it.kw / 2f }
    val right = keys.maxOf { it.kx + it.kw / 2f }
    val top = keys.minOf { it.ky - it.kh / 2f }
    val bottom = keys.maxOf { it.ky + it.kh / 2f }
    val spanX = (right - left).coerceAtLeast(0.01f)
    val spanY = (bottom - top).coerceAtLeast(0.01f)
    // un clavier est environ 2,6 fois plus large que sa zone de lettres n'est haute
    val ratio = (spanX / spanY * 1.6f).coerceIn(1.5f, 6f)
    Canvas(
        Modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VantInkColor)
            .padding(12.dp)
            .aspectRatio(ratio)
    ) {
        for (key in keys) {
            val w = key.kw / spanX * size.width
            val h = key.kh / spanY * size.height
            val cx = (key.kx - left) / spanX * size.width
            val cy = (key.ky - top) / spanY * size.height
            val gap = w * 0.08f
            drawRoundRect(
                color = if (key.learned) Color(0xFF30353D) else Color(0xFF1F2228),
                topLeft = Offset(cx - w / 2f + gap, cy - h / 2f + gap),
                size = Size(w - 2 * gap, h - 2 * gap),
                cornerRadius = CornerRadius(w * 0.18f)
            )
            val mark = (w * 0.11f).coerceAtLeast(2f)
            drawCircle(color = Color(0xFF8A9099), radius = mark, center = Offset(cx, cy), style = Stroke(width = 1.5f))
            if (key.learned)
                drawCircle(color = VantOrangeColor, radius = mark, center = Offset(cx + key.dx * w, cy + key.dy * h))
        }
    }
}

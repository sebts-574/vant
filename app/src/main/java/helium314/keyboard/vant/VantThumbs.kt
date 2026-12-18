// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.vant

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyDetector
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.utils.DeviceProtectedUtils
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.prefs
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Vant : le clavier apprend où les pouces tombent réellement sur chaque touche.
 *
 * Tout le projet Vant vit dans ce dossier. Le reste de HeliBoard n'appelle que quelques
 * fonctions d'ici (cherchez "Vant" dans KeyDetector, PointerTracker et MainKeyboardView).
 *
 * Principe : pour chaque lettre, on garde la moyenne de l'écart entre le centre de la touche
 * et l'endroit touché, exprimée en fraction de la taille de la touche. Rien ne quitte le
 * téléphone : les données sont dans un seul fichier local, vant_thumbs.json.
 *
 * Toutes les fonctions sont appelées depuis le fil principal de l'interface.
 */
object VantThumbs {
    private const val TAG = "VantThumbs"

    const val PREF_ADAPTATION = "vant_thumb_adaptation"
    const val PREF_LEARNING = "vant_thumb_learning"
    const val DEFAULT_ADAPTATION = true
    const val DEFAULT_LEARNING = true

    /** Nombre d'appuis sur une touche avant de faire confiance à ce qu'on a appris. */
    const val MIN_SAMPLES = 20
    /** Au-delà, les anciens appuis s'effacent peu à peu au profit des récents. */
    private const val MAX_SAMPLES = 150
    /** Décalage maximal appliqué, en fraction de la touche. Garde-fou contre l'emballement. */
    private const val MAX_OFFSET = 0.35f
    /** Un appui plus loin que ça du centre est considéré comme aberrant et ignoré. */
    private const val MAX_SAMPLE = 0.75f
    /** Tire légèrement les moyennes vers zéro tant qu'il y a peu de données. */
    private const val SHRINK = 10f
    private const val FILE_NAME = "vant_thumbs.json"
    private const val SAVE_DELAY_MS = 5000L
    private const val MAX_DAYS = 120

    /**
     * Ce qu'on sait d'une lettre : nombre d'appuis [n], écart moyen [x] / [y], et la place de la
     * touche sur le clavier ([kx], [ky] : son centre, [kw], [kh] : sa taille), en fraction du
     * clavier. La place ne sert qu'à dessiner la carte des pouces dans les réglages.
     */
    class Stat(
        var n: Int = 0, var x: Float = 0f, var y: Float = 0f,
        var kx: Float = 0f, var ky: Float = 0f, var kw: Float = 0f, var kh: Float = 0f
    )
    class Day(var keys: Int = 0, var deletes: Int = 0, var adapted: Int = 0)
    private class Sample(
        val layout: Int, val code: Int, val dx: Float, val dy: Float,
        val kx: Float, val ky: Float, val kw: Float, val kh: Float
    )

    /** Une touche de la carte des pouces. [dx] et [dy] : écart appliqué, en fraction de la touche. */
    class MapKey(
        val letter: String, val kx: Float, val ky: Float, val kw: Float, val kh: Float,
        val dx: Float, val dy: Float, val learned: Boolean
    )

    // disposition du clavier (identifiée par sa largeur) -> lettre -> statistique
    private val models = HashMap<Int, HashMap<Int, Stat>>()
    private val days = LinkedHashMap<String, Day>()

    private var file: File? = null
    private var loaded = false
    @Volatile private var adaptationEnabled = DEFAULT_ADAPTATION
    @Volatile private var learningEnabled = DEFAULT_LEARNING

    private var tapCandidate: Sample? = null
    private var pending: Sample? = null
    private var inDeleteRepeat = false

    private val handler = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val saveRunnable = Runnable { saveNow() }
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    // gardé dans un champ, sinon Android peut oublier l'écouteur
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
        if (key == PREF_ADAPTATION || key == PREF_LEARNING) readPrefs(p)
    }

    @JvmStatic
    fun init(context: Context) {
        if (loaded) return
        loaded = true
        try {
            val prefs = context.prefs()
            readPrefs(prefs)
            prefs.registerOnSharedPreferenceChangeListener(prefListener)
            file = File(DeviceProtectedUtils.getFilesDir(context), FILE_NAME)
            load()
        } catch (e: Exception) {
            Log.w(TAG, "init failed", e)
        }
    }

    private fun readPrefs(prefs: SharedPreferences) {
        adaptationEnabled = prefs.getBoolean(PREF_ADAPTATION, DEFAULT_ADAPTATION)
        learningEnabled = prefs.getBoolean(PREF_LEARNING, DEFAULT_LEARNING)
    }

    @JvmStatic
    fun isAdaptationEnabled() = adaptationEnabled

    /** Une touche que Vant apprend : une lettre, rien d'autre (ni espace, ni effacer, ni majuscule). */
    @JvmStatic
    fun isLearnable(key: Key?): Boolean {
        if (key == null) return false
        val code = key.code
        return code > 0 && Character.isLetter(code)
    }

    private fun layoutId(keyboard: Keyboard) = keyboard.mOccupiedWidth

    private fun letterId(code: Int) = Character.toLowerCase(code)

    /**
     * Carré de la distance entre l'appui et l'endroit où le pouce tombe d'habitude quand il
     * vise [key], en unités de touche. Renvoie -1 si on n'a pas encore assez appris sur [key].
     */
    @JvmStatic
    fun adjustedDistance(keyboard: Keyboard, key: Key, touchX: Int, touchY: Int): Float {
        val stat = models[layoutId(keyboard)]?.get(letterId(key.code)) ?: return -1f
        if (stat.n < MIN_SAMPLES) return -1f
        return distance(key, touchX, touchY, effective(stat.x, stat.n), effective(stat.y, stat.n))
    }

    /** La même distance, sans rien d'appris : distance au centre de la touche. */
    @JvmStatic
    fun plainDistance(key: Key, touchX: Int, touchY: Int) = distance(key, touchX, touchY, 0f, 0f)

    private fun distance(key: Key, touchX: Int, touchY: Int, ox: Float, oy: Float): Float {
        val w = key.width.coerceAtLeast(1).toFloat()
        val h = key.height.coerceAtLeast(1).toFloat()
        val dx = (touchX - (key.x + w / 2f)) / w - ox
        val dy = (touchY - (key.y + h / 2f)) / h - oy
        return dx * dx + dy * dy
    }

    private fun effective(mean: Float, n: Int): Float =
        (mean * n / (n + SHRINK)).coerceIn(-MAX_OFFSET, MAX_OFFSET)

    /**
     * Appelé quand un doigt se lève sur une touche, juste avant que la lettre soit envoyée.
     * [touchX] et [touchY] sont l'endroit où le doigt s'est posé.
     */
    @JvmStatic
    fun onTap(keyboard: Keyboard?, key: Key?, touchX: Int, touchY: Int, sliding: Boolean) {
        tapCandidate = null
        if (keyboard == null || key == null || sliding || !isLearnable(key)) return
        if (!key.isOnKey(touchX, touchY)) today().adapted++
        if (!learningEnabled) return
        val w = key.width.coerceAtLeast(1).toFloat()
        val h = key.height.coerceAtLeast(1).toFloat()
        val dx = (touchX - (key.x + w / 2f)) / w
        val dy = (touchY - (key.y + h / 2f)) / h
        if (abs(dx) > MAX_SAMPLE || abs(dy) > MAX_SAMPLE) return
        val boardW = keyboard.mOccupiedWidth.coerceAtLeast(1).toFloat()
        val boardH = keyboard.mOccupiedHeight.coerceAtLeast(1).toFloat()
        tapCandidate = Sample(
            layoutId(keyboard), letterId(key.code), dx, dy,
            (key.x + w / 2f) / boardW, (key.y + h / 2f) / boardH, w / boardW, h / boardH
        )
    }

    /**
     * Appelé pour chaque caractère envoyé à l'application.
     * Un appui n'est retenu que si la frappe suivante n'est pas « effacer » : une lettre
     * aussitôt effacée était probablement une faute, on ne veut pas l'apprendre.
     */
    @JvmStatic
    fun onCodeSent(code: Int, isKeyRepeat: Boolean) {
        if (code == KeyCode.DELETE) {
            // un appui long sur « effacer » compte pour un seul retour arrière
            if (!isKeyRepeat || !inDeleteRepeat) today().deletes++
            inDeleteRepeat = isKeyRepeat
            pending = null
            tapCandidate = null
            scheduleSave()
            return
        }
        inDeleteRepeat = false
        pending?.let { commit(it) }
        pending = tapCandidate
        tapCandidate = null
        if (!isKeyRepeat && code > 0 && Character.isLetter(code)) today().keys++
        scheduleSave()
    }

    private fun commit(s: Sample) {
        val stat = models.getOrPut(s.layout) { HashMap() }.getOrPut(s.code) { Stat() }
        stat.n = (stat.n + 1).coerceAtMost(MAX_SAMPLES)
        stat.x += (s.dx - stat.x) / stat.n
        stat.y += (s.dy - stat.y) / stat.n
        stat.kx = s.kx
        stat.ky = s.ky
        stat.kw = s.kw
        stat.kh = s.kh
    }

    /**
     * Coordonnée à transmettre au moteur de suggestions. Si Vant a choisi une autre touche que
     * celle située sous le doigt, on donne le centre de la touche choisie : sinon le moteur
     * croirait à une faute de frappe et proposerait de « corriger » la lettre.
     */
    @JvmStatic
    fun engineX(key: Key, x: Int, y: Int, detector: KeyDetector): Int {
        if (!adaptationEnabled || !isLearnable(key)) return x
        if (key.isOnKey(detector.getTouchX(x), detector.getTouchY(y))) return x
        return key.x + key.width / 2 - detector.getTouchX(0)
    }

    @JvmStatic
    fun engineY(key: Key, x: Int, y: Int, detector: KeyDetector): Int {
        if (!adaptationEnabled || !isLearnable(key)) return y
        if (key.isOnKey(detector.getTouchX(x), detector.getTouchY(y))) return y
        return key.y + key.height / 2 - detector.getTouchY(0)
    }

    // ---------- chiffres pour l'écran de réglages ----------

    private var cachedDay: Day? = null
    private var cachedDayUntil = 0L

    private fun today(): Day {
        val now = System.currentTimeMillis()
        cachedDay?.let { if (now < cachedDayUntil) return it }
        val day = dayFor(dateFormat.format(Date(now)))
        cachedDay = day
        cachedDayUntil = now + 60_000L
        return day
    }

    private fun dayFor(name: String): Day {
        days[name]?.let { return it }
        val day = Day()
        days[name] = day
        while (days.size > MAX_DAYS) days.remove(days.keys.first())
        return day
    }

    /** Jours enregistrés, du plus récent au plus ancien. */
    fun dayStats(): List<Pair<String, Day>> = days.entries.map { it.key to it.value }.reversed()

    /** Nombre de lettres pour lesquelles Vant a assez appris pour s'adapter. */
    fun learnedKeyCount(): Int = models.values.maxOfOrNull { m -> m.values.count { it.n >= MIN_SAMPLES } } ?: 0

    /** Écart moyen appris par lettre, pour la disposition la plus utilisée. En centièmes de touche. */
    fun learnedOffsets(): List<Triple<String, Int, Int>> {
        val model = models.values.maxByOrNull { m -> m.values.sumOf { it.n } } ?: return emptyList()
        return model.entries
            .filter { it.value.n >= MIN_SAMPLES }
            .sortedBy { it.key }
            .map {
                Triple(
                    String(Character.toChars(it.key)),
                    Math.round(effective(it.value.x, it.value.n) * 100),
                    Math.round(effective(it.value.y, it.value.n) * 100)
                )
            }
    }

    /** Les touches à dessiner sur la carte des pouces, pour la disposition la plus utilisée. */
    fun thumbMap(): List<MapKey> {
        val model = models.values.maxByOrNull { m -> m.values.sumOf { it.n } } ?: return emptyList()
        return model.entries
            .filter { it.value.n > 0 && it.value.kw > 0f && it.value.kh > 0f }
            .map {
                val stat = it.value
                val learned = stat.n >= MIN_SAMPLES
                MapKey(
                    String(Character.toChars(it.key)), stat.kx, stat.ky, stat.kw, stat.kh,
                    if (learned) effective(stat.x, stat.n) else 0f,
                    if (learned) effective(stat.y, stat.n) else 0f,
                    learned
                )
            }
    }

    /** Oublie ce qui a été appris sur les pouces. Les compteurs par jour sont gardés. */
    fun forgetThumbs() {
        models.clear()
        pending = null
        tapCandidate = null
        saveNow()
    }

    /** Efface tout, y compris les compteurs par jour. */
    fun forgetEverything() {
        days.clear()
        cachedDay = null
        forgetThumbs()
    }

    // ---------- fichier local ----------

    private fun scheduleSave() {
        handler.removeCallbacks(saveRunnable)
        handler.postDelayed(saveRunnable, SAVE_DELAY_MS)
    }

    private fun saveNow() {
        handler.removeCallbacks(saveRunnable)
        val target = file ?: return
        val text = try {
            toJson().toString()
        } catch (e: Exception) {
            Log.w(TAG, "could not build json", e)
            return
        }
        io.execute {
            try {
                val tmp = File(target.parentFile, "$FILE_NAME.tmp")
                tmp.writeText(text)
                if (!tmp.renameTo(target)) {
                    target.writeText(text)
                    tmp.delete()
                }
            } catch (e: Exception) {
                Log.w(TAG, "could not save", e)
            }
        }
    }

    private fun toJson(): JSONObject {
        val root = JSONObject()
        root.put("version", 1)
        val jsonModels = JSONObject()
        for ((layout, model) in models) {
            val jsonModel = JSONObject()
            for ((code, stat) in model) {
                val jsonStat = JSONObject()
                jsonStat.put("n", stat.n)
                jsonStat.put("x", stat.x.toDouble())
                jsonStat.put("y", stat.y.toDouble())
                jsonStat.put("kx", stat.kx.toDouble())
                jsonStat.put("ky", stat.ky.toDouble())
                jsonStat.put("kw", stat.kw.toDouble())
                jsonStat.put("kh", stat.kh.toDouble())
                jsonModel.put(code.toString(), jsonStat)
            }
            jsonModels.put(layout.toString(), jsonModel)
        }
        root.put("models", jsonModels)
        val jsonDays = JSONObject()
        for ((name, day) in days) {
            val jsonDay = JSONObject()
            jsonDay.put("keys", day.keys)
            jsonDay.put("deletes", day.deletes)
            jsonDay.put("adapted", day.adapted)
            jsonDays.put(name, jsonDay)
        }
        root.put("days", jsonDays)
        return root
    }

    private fun load() {
        val source = file ?: return
        if (!source.exists()) return
        try {
            val root = JSONObject(source.readText())
            val jsonModels = root.optJSONObject("models")
            if (jsonModels != null) {
                for (layout in jsonModels.keys()) {
                    val jsonModel = jsonModels.getJSONObject(layout)
                    val model = HashMap<Int, Stat>()
                    for (code in jsonModel.keys()) {
                        val jsonStat = jsonModel.getJSONObject(code)
                        model[code.toInt()] = Stat(
                            jsonStat.optInt("n"),
                            jsonStat.optDouble("x", 0.0).toFloat(),
                            jsonStat.optDouble("y", 0.0).toFloat(),
                            jsonStat.optDouble("kx", 0.0).toFloat(),
                            jsonStat.optDouble("ky", 0.0).toFloat(),
                            jsonStat.optDouble("kw", 0.0).toFloat(),
                            jsonStat.optDouble("kh", 0.0).toFloat()
                        )
                    }
                    models[layout.toInt()] = model
                }
            }
            val jsonDays = root.optJSONObject("days")
            if (jsonDays != null) {
                for (name in jsonDays.keys().asSequence().sorted()) {
                    val jsonDay = jsonDays.getJSONObject(name)
                    days[name] = Day(jsonDay.optInt("keys"), jsonDay.optInt("deletes"), jsonDay.optInt("adapted"))
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "could not read $FILE_NAME, starting empty", e)
            models.clear()
            days.clear()
        }
    }
}

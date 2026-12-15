package com.khaled.tvlauncher.content

import android.content.Context
import java.time.LocalDate
import org.json.JSONObject

/**
 * Content from IslamHouse.com's services, bundled in the APK so it works with no internet (see tools/fetch_islamhouse.py).
 * Their conditions: the text is shown exactly as published (never edited, explanation shown in full), each item names its
 * source and the version of the bundled copy, it stays free, and the copy is refreshed with every app release.
 */
const val HADEETHENC_NAME = "HadeethEnc.com"
const val QURANENC_NAME = "QuranEnc.com"
/** The tafsir belongs to its publisher, not to QuranEnc: it must be credited to the King Fahd Complex. */
const val KFGQPC_NAME = "مجمع الملك فهد لطباعة المصحف الشريف"

class Hadith(val id: Int, val text: String, val explanation: String, val lessons: String, val grade: String, val takhrij: String)

/** hadith.json: the hadiths short enough for the home card. One per day, walking the whole library before any repeat. */
class HadithLibrary(private val context: Context) {
    val version: String
    val items: List<Hadith>

    init {
        val o = runCatching {
            JSONObject(context.applicationContext.assets.open("hadith.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        }.getOrNull()
        version = o?.optString("v").orEmpty()
        val a = o?.optJSONArray("h")
        items = if (a == null) emptyList() else List(a.length()) {
            a.getJSONObject(it).let { h -> Hadith(h.getInt("id"), h.getString("t"), h.getString("e"), h.optString("b"), h.optString("g"), h.optString("r")) }
        }
    }

    fun forDate(date: LocalDate): Hadith? = items.takeIf { it.isNotEmpty() }?.get(Math.floorMod(date.toEpochDay(), items.size.toLong()).toInt())
}

/** tafsir_muyassar.json: Tafsir al-Muyassar for the ayat that the ayah card can show. */
class TafsirLibrary(private val context: Context) {
    class Entry(val ayah: Int, val text: String)
    private val root: JSONObject? by lazy {
        runCatching { JSONObject(context.applicationContext.assets.open("tafsir_muyassar.json").bufferedReader(Charsets.UTF_8).use { it.readText() }) }.getOrNull()
    }
    val version: String get() = root?.optString("v").orEmpty()

    fun forAyah(a: Ayah): List<Entry> {
        val s = root?.optJSONObject("s")?.optJSONObject(a.sura.toString()) ?: return emptyList()
        return (a.from..a.to).mapNotNull { n -> s.optString(n.toString()).takeIf { it.isNotEmpty() }?.let { Entry(n, it) } }
    }
}

/** kahf.json: the text of Surat al-Kahf (Hafs, from QuranEnc, which takes it from the King Fahd Complex). */
class KahfText(private val context: Context) {
    class Aya(val n: Int, val text: String)
    val version: String
    val ayat: List<Aya>

    init {
        val o = runCatching {
            JSONObject(context.applicationContext.assets.open("kahf.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        }.getOrNull()
        version = o?.optString("v").orEmpty()
        val a = o?.optJSONArray("a")
        ayat = if (a == null) emptyList() else List(a.length()) { a.getJSONObject(it).let { x -> Aya(x.getInt("n"), x.getString("t")) } }
    }
}

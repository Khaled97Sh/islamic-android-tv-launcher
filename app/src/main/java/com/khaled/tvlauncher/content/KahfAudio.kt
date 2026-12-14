package com.khaled.tvlauncher.content

import android.content.Context
import com.khaled.tvlauncher.ui.background.NetClass
import com.khaled.tvlauncher.ui.background.NetworkGuard
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The recitation of Surat al-Kahf, one MP3 per ayah (Sheikh Ali al-Hudhaify, 64 kbps, from everyayah.com, the same files QuranEnc links to).
 * The whole surah is about 14 MB. Each ayah is downloaded the first time it is played and kept in the app's files, so the next
 * time it works offline. Nothing is downloaded when there is no connection.
 */
class KahfAudio(private val context: Context) {
    private val dir = File(context.filesDir, "kahf_audio").apply { mkdirs() }

    private fun file(n: Int) = File(dir, "018%03d.mp3".format(n))

    /** The cached file for ayah [n], downloading it first if needed; null when it is not cached and cannot be downloaded. */
    suspend fun ensure(n: Int): File? = withContext(Dispatchers.IO) {
        val f = file(n)
        if (f.exists() && f.length() > 0) return@withContext f
        if (NetworkGuard.classify(context) == NetClass.NONE) return@withContext null
        val tmp = File(dir, "018%03d.part".format(n))
        runCatching {
            val c = URL("https://everyayah.com/data/Hudhaify_64kbps/018%03d.mp3".format(n)).openConnection() as HttpURLConnection
            c.connectTimeout = 15_000; c.readTimeout = 20_000
            try {
                if (c.responseCode != 200) return@runCatching null
                c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            } finally { c.disconnect() }
            if (tmp.length() > 0 && tmp.renameTo(f)) f else null
        }.getOrNull().also { if (it == null) tmp.delete() }
    }
}

package com.khaled.tvlauncher.content

import android.content.Context
import android.content.res.AssetFileDescriptor

/**
 * The recitation of Surat al-Kahf, one MP3 per ayah (Sheikh Ali al-Hudhaify, 32 kbps, from everyayah.com), bundled in the APK
 * (assets/kahf_audio, about 6 MB, written by tools/fetch_islamhouse.py) so it plays with no internet at all.
 */
class KahfAudio(private val context: Context) {
    /** The audio of ayah [n] (1-110), or null if the file is missing. The caller closes it. */
    fun open(n: Int): AssetFileDescriptor? = runCatching { context.applicationContext.assets.openFd("kahf_audio/018%03d.mp3".format(n)) }.getOrNull()
}

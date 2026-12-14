package com.khaled.tvlauncher.ui.home

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.khaled.tvlauncher.content.KFGQPC_NAME
import com.khaled.tvlauncher.content.KahfAudio
import com.khaled.tvlauncher.content.KahfText
import com.khaled.tvlauncher.content.QURANENC_NAME
import com.khaled.tvlauncher.ui.theme.BasicText
import com.khaled.tvlauncher.ui.theme.Gold
import com.khaled.tvlauncher.ui.theme.QuranFont
import com.khaled.tvlauncher.ui.theme.Soft
import com.khaled.tvlauncher.ui.theme.TextPrimary
import com.khaled.tvlauncher.ui.theme.UiFont
import com.khaled.tvlauncher.ui.theme.digits
import com.khaled.tvlauncher.ui.theme.glass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Surat al-Kahf with its recitation: the ayah being recited is highlighted and the list follows it.
 * OK = pause / play, Left = next ayah, Right = previous ayah (the text runs right to left), Up / Down = scroll, Back = close.
 */
@Composable
fun KahfPlayer(kahf: KahfText, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val ctx = LocalContext.current
    val ayat = kahf.ayat
    val audio = remember { KahfAudio(ctx) }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val requester = remember { FocusRequester() }
    var cur by remember { mutableStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    val mp = remember { MediaPlayer() }
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val focusReq = remember {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener { c -> if (c == AudioManager.AUDIOFOCUS_LOSS || c == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) playing = false }
            .build()
    }
    mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())

    // The adhan (or another app) must always win: leaving the launcher or losing audio focus pauses the recitation.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) playing = false }
        owner.lifecycle.addObserver(obs)
        onDispose {
            owner.lifecycle.removeObserver(obs)
            runCatching { mp.stop() }; mp.release(); am.abandonAudioFocusRequest(focusReq)
        }
    }
    LaunchedEffect(Unit) { repeat(15) { if (runCatching { requester.requestFocus() }.getOrDefault(false)) return@LaunchedEffect; delay(60) } }
    LaunchedEffect(cur) { runCatching { list.animateScrollToItem(cur) } }

    // The audio loop: play the current ayah, then move to the next one when it ends.
    LaunchedEffect(cur, playing) {
        if (!playing) { runCatching { if (mp.isPlaying) mp.pause() }; return@LaunchedEffect }
        status = "جارٍ التحميل…"
        val f = audio.ensure(cur + 1)
        if (f == null) { status = "تعذّر تحميل الصوت، تحقّق من الإنترنت. النص يعمل بدونه"; playing = false; return@LaunchedEffect }
        if (am.requestAudioFocus(focusReq) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { status = "الصوت مشغول بتطبيق آخر"; playing = false; return@LaunchedEffect }
        launch { audio.ensure(cur + 2); audio.ensure(cur + 3) }   // the next ayat are fetched while this one plays
        val finished = suspendCancellableCoroutine<Boolean> { k ->
            runCatching {
                mp.reset(); mp.setDataSource(f.path); mp.setOnCompletionListener { if (k.isActive) k.resume(true) }
                mp.setOnErrorListener { _, _, _ -> if (k.isActive) k.resume(false); true }
                mp.prepare(); mp.start(); status = ""
            }.onFailure { if (k.isActive) k.resume(false) }
            k.invokeOnCancellation { runCatching { mp.stop() } }
        }
        status = ""
        if (!finished) { status = "تعذّر تشغيل الصوت"; playing = false }
        else if (cur < ayat.size - 1) cur++
        else { playing = false; status = "انتهت السورة، صدق الله العظيم" }
    }

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.66f)).padding(40.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.width(720.dp).fillMaxHeight().glass(radius = 30.dp, dark = 0.55f).padding(horizontal = 32.dp, vertical = 24.dp)) {
            BasicText("سورة الكهف", style = TextStyle(fontFamily = UiFont, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Medium, shadow = glow(8f)))
            BasicText(
                (if (playing) "▶ " else "⏸ ") + "الآية ${digits((cur + 1).toString())} من ${digits(ayat.size.toString())}" + (if (status.isNotEmpty()) "  ·  $status" else ""),
                style = TextStyle(fontFamily = UiFont, color = Gold, fontSize = 14.sp, shadow = glow(6f))
            )
            BasicText("OK إيقاف / تشغيل  ·  يسار: الآية التالية  ·  يمين: السابقة  ·  أعلى وأسفل: تمرير  ·  رجوع: إغلاق",
                style = TextStyle(fontFamily = UiFont, color = Soft.copy(alpha = 0.75f), fontSize = 12.sp, shadow = glow(6f)))
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.weight(1f).fillMaxWidth().focusRequester(requester).focusable().onKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onKeyEvent e.key in KEYS
                    when (e.key) {
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlayPause -> { playing = !playing; true }
                        Key.DirectionLeft -> { if (cur < ayat.size - 1) cur++; true }
                        Key.DirectionRight -> { if (cur > 0) cur--; true }
                        Key.DirectionDown -> { scope.launch { list.animateScrollBy(260f) }; true }
                        Key.DirectionUp -> { scope.launch { list.animateScrollBy(-260f) }; true }
                        else -> false
                    }
                }
            ) {
                LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 200.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(ayat) { i, a ->
                        BasicText(
                            "${a.text} ۝${digits(a.n.toString())}",
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if (i == cur) Gold.copy(alpha = 0.22f) else Color.Transparent).padding(horizontal = 12.dp, vertical = 6.dp),
                            style = TextStyle(fontFamily = QuranFont, color = if (i == cur) Color.White else TextPrimary.copy(alpha = 0.8f), fontSize = 26.sp, lineHeight = 46.sp, textAlign = TextAlign.Start, shadow = glow(8f))
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            BasicText("النص برواية حفص عن عاصم: $KFGQPC_NAME، عبر $QURANENC_NAME  ·  التلاوة: الشيخ علي الحذيفي، من everyayah.com",
                style = TextStyle(fontFamily = UiFont, color = Gold.copy(alpha = 0.9f), fontSize = 12.sp, shadow = glow(6f)))
        }
    }
}

private val KEYS = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlayPause, Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown)

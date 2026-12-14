package com.khaled.tvlauncher.ui.home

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.tvlauncher.content.Ayah
import com.khaled.tvlauncher.content.HADEETHENC_NAME
import com.khaled.tvlauncher.content.KFGQPC_NAME
import com.khaled.tvlauncher.content.QURANENC_NAME
import com.khaled.tvlauncher.ui.theme.BasicText
import com.khaled.tvlauncher.ui.theme.Gold
import com.khaled.tvlauncher.ui.theme.QuranFont
import com.khaled.tvlauncher.ui.theme.Soft
import com.khaled.tvlauncher.ui.theme.TextPrimary
import com.khaled.tvlauncher.ui.theme.UiFont
import com.khaled.tvlauncher.ui.theme.digits
import com.khaled.tvlauncher.ui.theme.glass
import com.khaled.tvlauncher.widgets.WidgetContent
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The full-screen readers opened from the "+" list. */
enum class ReaderKind { HADITH, TAFSIR, KAHF, SOURCES }

/** One block of a page: an optional gold heading and the text. [quran] draws it in the Quran font, bigger. */
class ReaderBlock(val heading: String?, val body: String, val quran: Boolean = false)

class ReaderPage(val title: String, val blocks: List<ReaderBlock>, val footer: String)

/** The text of every page is exactly what the publisher issued; only the layout around it is ours. */
fun readerPage(kind: ReaderKind, content: WidgetContent, ayah: Ayah, today: LocalDate): ReaderPage = when (kind) {
    ReaderKind.HADITH -> {
        val lib = content.hadith
        val h = lib.forDate(today)
        if (h == null) ReaderPage("حديث اليوم", listOf(ReaderBlock(null, "لا يوجد حديث")), "")
        else ReaderPage(
            "حديث اليوم",
            buildList {
                add(ReaderBlock(null, h.text))
                if (h.grade.isNotBlank() || h.takhrij.isNotBlank()) add(ReaderBlock("الدرجة والتخريج", listOf(h.grade, h.takhrij).filter { it.isNotBlank() }.joinToString(" · ")))
                add(ReaderBlock("الشرح", h.explanation))
                if (h.lessons.isNotBlank()) add(ReaderBlock("من فوائد الحديث", h.lessons))
            },
            "المصدر: $HADEETHENC_NAME · نسخة ${lib.version}"
        )
    }
    ReaderKind.TAFSIR -> {
        val lib = content.tafsir
        val entries = lib.forAyah(ayah)
        ReaderPage(
            "تفسير الآية الظاهرة",
            buildList {
                add(ReaderBlock(digits(ayah.ref), "﴿ ${ayah.text} ﴾", quran = true))
                if (entries.isEmpty()) add(ReaderBlock(null, "لا يوجد تفسير لهذه الآية في النسخة المرفقة."))
                entries.forEach { add(ReaderBlock("التفسير الميسّر" + if (entries.size > 1) " · الآية ${digits(it.ayah.toString())}" else "", it.text)) }
            },
            "التفسير الميسّر: $KFGQPC_NAME، عبر $QURANENC_NAME · ${lib.version}"
        )
    }
    ReaderKind.KAHF -> {
        val k = content.kahf
        ReaderPage(
            "سورة الكهف",
            listOf(ReaderBlock(null, k.ayat.joinToString(" ") { "${it.text} ۝${digits(it.n.toString())}" }, quran = true)),
            "النص برواية حفص عن عاصم: $KFGQPC_NAME، عبر $QURANENC_NAME · ${k.version}"
        )
    }
    ReaderKind.SOURCES -> ReaderPage(
        "المصادر والشكر",
        listOf(
            ReaderBlock("الأحاديث وشرحها", "من موقع $HADEETHENC_NAME، جمعية خدمة المحتوى الإسلامي باللغات (IslamHouse.com). النص كما نُشر دون أي تغيير، والنسخة المرفقة ${content.hadith.version}."),
            ReaderBlock("التفسير الميسّر", "$KFGQPC_NAME، عبر $QURANENC_NAME. ${content.tafsir.version}."),
            ReaderBlock("نص سورة الكهف", "برواية حفص عن عاصم، من $KFGQPC_NAME، عبر $QURANENC_NAME. الآيات معروضة بخط Amiri Quran (رخصة OFL)، وسيُستعمل خط الحفص العثماني للمجمع عند الحصول على إذنه."),
            ReaderBlock("تلاوة سورة الكهف", "الشيخ علي الحذيفي، من everyayah.com (الملفات نفسها التي يربط بها QuranEnc.com). تُحمَّل كل آية عند أول تشغيل وتُحفظ على الجهاز (نحو 14 ميغابايت للسورة كلها)."),
            ReaderBlock("صور الخلفية", "من ويكيميديا كومنز بتراخيصها، والقائمة الكاملة في ملف assets/bg/CREDITS.txt داخل المشروع."),
            ReaderBlock("التطبيق", "التلفاز الإسلامي: مجاني مفتوح المصدر، github.com/Khaled97Sh/islamic-android-tv-launcher"),
            ReaderBlock("للمطوّرين", "خدمات IslamHouse.com للمطوّرين مجاناً: dev.islamiccontent.org"),
            ReaderBlock("شكر", "نشكر فريق IslamHouse.com و QuranEnc.com و HadeethEnc.com على إتاحة المحتوى للمطوّرين مجاناً، جزاهم الله خيراً. المحتوى المرفق يبقى مجانياً، ويُحدَّث مع كل إصدار."),
        ),
        ""
    )
}

/** Full-screen reader: Up/Down scroll, Back closes. */
@Composable
fun ReaderScreen(page: ReaderPage, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val requester = remember { FocusRequester() }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        repeat(15) { if (runCatching { requester.requestFocus() }.getOrDefault(false)) return@LaunchedEffect; delay(60) }
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.66f)).padding(40.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.width(720.dp).fillMaxHeight().glass(radius = 30.dp, dark = 0.55f).padding(horizontal = 32.dp, vertical = 24.dp)) {
            BasicText(page.title, style = TextStyle(fontFamily = UiFont, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Medium, shadow = glow(8f)))
            BasicText("أعلى وأسفل للتمرير، زر الرجوع للإغلاق", style = TextStyle(fontFamily = UiFont, color = Soft.copy(alpha = 0.75f), fontSize = 13.sp, shadow = glow(6f)))
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier.weight(1f).fillMaxWidth()
                    .focusRequester(requester).focusable()
                    .onKeyEvent { e ->
                        val dir = when (e.key) { Key.DirectionDown -> 1; Key.DirectionUp -> -1; else -> 0 }
                        if (dir == 0) false
                        else { if (e.type == KeyEventType.KeyDown) scope.launch { scroll.animateScrollBy(dir * 260f) }; true }
                    }
                    .verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                page.blocks.forEach { b ->
                    Column(Modifier.fillMaxWidth()) {
                        if (b.heading != null) BasicText(b.heading, style = TextStyle(fontFamily = UiFont, color = Gold, fontSize = 15.sp, shadow = glow(6f)))
                        BasicText(
                            b.body,
                            style = if (b.quran) TextStyle(fontFamily = QuranFont, color = TextPrimary, fontSize = 26.sp, lineHeight = 48.sp, textAlign = TextAlign.Start, shadow = glow(8f))
                            else TextStyle(fontFamily = UiFont, color = TextPrimary, fontSize = 19.sp, lineHeight = 31.sp, textAlign = TextAlign.Start, shadow = glow(8f))
                        )
                    }
                }
            }
            if (page.footer.isNotBlank()) Spacer(Modifier.height(10.dp))
            if (page.footer.isNotBlank()) BasicText(page.footer, style = TextStyle(fontFamily = UiFont, color = Gold.copy(alpha = 0.9f), fontSize = 14.sp, shadow = glow(6f)))
        }
    }
}

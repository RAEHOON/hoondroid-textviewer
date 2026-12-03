package com.hoondroid.textviewer

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.exclude
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Toc
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// ───────────────────────── 글꼴 ─────────────────────────

private fun fontsDir(ctx: Context) = File(ctx.filesDir, "fonts").apply { mkdirs() }

private fun resolveFont(ctx: Context, id: String): FontFamily = when (id) {
    "sans" -> FontFamily.SansSerif
    "serif" -> FontFamily.Serif
    "mono" -> FontFamily.Monospace
    else -> {
        val f = File(fontsDir(ctx), id.removePrefix("file:"))
        val tf = if (f.exists()) runCatching { Typeface.Builder(f).build() }.getOrNull() else null
        if (tf != null) FontFamily(tf) else FontFamily.Default
    }
}

/** 사용자가 고른 ttf/otf 파일을 앱 안으로 복사한다. 성공하면 fontId, 실패하면 null */
private fun importFont(ctx: Context, uri: Uri): String? {
    var name = "font_${System.currentTimeMillis()}.ttf"
    runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.let { name = it.replace('/', '_') }
        }
    }
    val ext = name.substringAfterLast('.', "").lowercase()
    if (ext !in setOf("ttf", "otf", "ttc")) return null
    val out = File(fontsDir(ctx), name)
    return try {
        ctx.contentResolver.openInputStream(uri)!!.use { input -> out.outputStream().use { input.copyTo(it) } }
        if (Typeface.Builder(out).build() == null) throw IllegalStateException("bad font")
        "file:$name"
    } catch (e: Exception) {
        out.delete()
        null
    }
}

/** 한글 사이에 폭 없는 공백을 넣어 단어 중간에서도 줄이 바뀌게 한다 (화면 표시에만 사용) */
private fun charWrapped(p: String): String {
    val sb = StringBuilder(p.length * 2)
    for (i in p.indices) {
        sb.append(p[i])
        if (i + 1 < p.length && p[i] in '가'..'힣' && p[i + 1] in '가'..'힣') sb.append('​')
    }
    return sb.toString()
}

// ───────────────────────── 뷰어 ─────────────────────────

@Composable
fun ReaderScreen(path: String, onBack: () -> Unit) {
    val saved by Store.settings.collectAsState()
    // 휴대폰이 다크 모드이고 '따라가기'가 켜져 있으면 밤 색상으로 그린다
    val settings = if (saved.autoTheme && isSystemInDarkTheme()) {
        saved.copy(textColor = saved.nightTextColor, bgColor = saved.nightBgColor)
    } else saved
    val encodings by Store.encodings.collectAsState()
    val forced = encodings[path]
    val join = settings.joinLines
    fun usable(d: Doc?) = d != null && d.path == path && d.forced == forced && d.joined == join

    var doc by remember(path) { mutableStateOf(Session.doc.takeIf { usable(it) }) }
    var error by remember(path) { mutableStateOf<String?>(null) }

    LaunchedEffect(path, forced, join) {
        if (usable(doc)) return@LaunchedEffect
        doc = null
        error = null
        try {
            val loaded = withContext(Dispatchers.IO) { TextLoader.load(File(path), forced, join) }
            Session.doc = loaded
            doc = loaded
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            error = if (e is OutOfMemoryError) "파일이 너무 커서 열 수 없습니다." else (e.message ?: "파일을 열 수 없습니다.")
        }
    }

    val view = LocalView.current
    val activity = view.context as Activity
    val systemDark = isSystemInDarkTheme()

    // 배경색 밝기에 맞춰 상태바 아이콘 색을 바꾼다
    DisposableEffect(settings.bgColor, systemDark) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        val light = Color(settings.bgColor).luminance() > 0.5f
        controller.isAppearanceLightStatusBars = light
        controller.isAppearanceLightNavigationBars = light
        onDispose {
            controller.isAppearanceLightStatusBars = !systemDark
            controller.isAppearanceLightNavigationBars = !systemDark
        }
    }
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    // 전체 화면: 상태바·내비게이션바를 숨긴다 (가장자리를 쓸면 잠깐 나타남)
    DisposableEffect(settings.fullscreen) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        if (settings.fullscreen) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
    DisposableEffect(settings.orientation) {
        activity.requestedOrientation = when (settings.orientation) {
            1 -> ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
            2 -> ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    Box(Modifier.fillMaxSize().background(Color(settings.bgColor)), contentAlignment = Alignment.Center) {
        val d = doc
        val err = error
        when {
            d != null -> key(d) { ReaderContent(d, settings, onBack) }
            err != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(err, color = Color(settings.textColor))
                Spacer(Modifier.height(12.dp))
                Button(onClick = onBack) { Text("돌아가기") }
            }
            else -> CircularProgressIndicator()
        }
    }
}

@Composable
private fun ReaderContent(doc: Doc, settings: ReaderSettings, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val total = doc.paras.size
    val lastIndex = maxOf(0, total - 1)
    val paged = settings.pageMode
    // 태블릿이나 펼친 폴드처럼 넓은 화면(600dp 이상)에서는 페이지를 두 쪽으로 나란히 보여 준다
    val columns = if (paged && settings.twoColumn && LocalConfiguration.current.screenWidthDp >= 600) 2 else 1

    val startIndex = remember(doc) { (Store.books.value[doc.path]?.index ?: 0).coerceIn(0, lastIndex) }
    val listState = rememberLazyListState(startIndex)                       // 스크롤 모드의 위치
    var anchor by remember { mutableStateOf(Pos(startIndex, 0)) }           // 페이지 모드의 위치(페이지 첫 줄)
    var pageFirst by remember { mutableIntStateOf(startIndex) }
    var pageLast by remember { mutableIntStateOf(startIndex) }
    var pageAtEnd by remember { mutableStateOf(false) }
    val pageTurns = remember { MutableSharedFlow<Int>(extraBufferCapacity = 4) }

    val firstVisible by remember { derivedStateOf { listState.firstVisibleItemIndex } }
    val current = if (paged) anchor.para else firstVisible

    var barsVisible by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showNav by remember { mutableStateOf(false) }       // 목차·책갈피
    var showSearch by remember { mutableStateOf(false) }
    var showPageJump by remember { mutableStateOf(false) }
    var prevPosition by remember { mutableStateOf<Int?>(null) }
    var autoScroll by remember { mutableStateOf(false) }
    var liveBrightness by remember { mutableStateOf<Float?>(null) }   // 가장자리를 쓰는 동안의 밝기
    val allBookmarks by Store.bookmarks.collectAsState()
    val marks = allBookmarks[doc.path] ?: emptyList()

    // 스크롤 ↔ 페이지 방식을 바꿔도 읽던 자리를 유지한다
    var lastMode by remember { mutableStateOf(paged) }
    LaunchedEffect(paged) {
        if (paged != lastMode) {
            if (paged) anchor = Pos(listState.firstVisibleItemIndex, 0) else listState.scrollToItem(anchor.para)
            lastMode = paged
            autoScroll = false
        }
    }

    /** 멀리 이동할 때는 원래 자리를 기억해 두었다가 '이전 위치로' 돌아올 수 있게 한다 */
    fun moveTo(index: Int) {
        val to = index.coerceIn(0, lastIndex)
        if (paged) anchor = Pos(to, 0) else scope.launch { listState.scrollToItem(to) }
    }
    fun jumpTo(index: Int, hideBars: Boolean = true) {
        val to = index.coerceIn(0, lastIndex)
        if (current != to) prevPosition = current
        if (hideBars) barsVisible = false
        moveTo(to)
    }
    LaunchedEffect(prevPosition) {
        // 잘못 이동했을 때 바로 누르라고 있는 버튼이라 잠깐만 보여 준다
        if (prevPosition != null) { delay(6_000); prevPosition = null }
    }

    // 읽는 위치 저장 (잠깐 멈추면 기록)
    LaunchedEffect(Unit) { Store.setPosition(doc.path, startIndex, total, false) }
    LaunchedEffect(paged) {
        if (paged) return@LaunchedEffect
        snapshotFlow {
            Triple(listState.firstVisibleItemIndex, listState.canScrollForward, listState.layoutInfo.totalItemsCount)
        }.collectLatest { (first, canForward, count) ->
            if (count > 0) {
                delay(300)
                Store.setPosition(doc.path, first, total, atEnd = !canForward)
            }
        }
    }
    LaunchedEffect(paged, anchor, pageAtEnd) {
        if (!paged) return@LaunchedEffect
        delay(300)
        Store.setPosition(doc.path, anchor.para, total, atEnd = pageAtEnd)
    }

    // 밝기: 설정값(또는 가장자리를 쓰는 중의 값)을 이 화면에만 적용
    DisposableEffect(settings.brightness, liveBrightness) {
        val window = (view.context as Activity).window
        window.attributes = window.attributes.apply { screenBrightness = liveBrightness ?: settings.brightness }
        onDispose { window.attributes = window.attributes.apply { screenBrightness = -1f } }
    }

    // ── 읽어주기 연동 ──
    val ttsPlaying by TtsBus.playing.collectAsState()
    val ttsPath by TtsBus.path.collectAsState()
    val ttsIndex by TtsBus.index.collectAsState()
    val mine = ttsPath == doc.path
    val speaking = mine && ttsPlaying

    fun isVisible(index: Int): Boolean {
        if (paged) return index in pageFirst..pageLast
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return false
        return item.offset >= 0 && item.offset + item.size <= info.viewportEndOffset - info.afterContentPadding
    }

    // 읽는 문단이 화면 밖으로 나가면 따라간다
    // 멈춰 있을 때도 맞춘다: 화면이 꺼져 있거나 앱이 뒤에 있는 동안에는 화면이 따라가지 못하므로,
    // 그 사이에 알림·이어폰으로 멈추고 돌아오면 화면이 몇 쪽 전에 머물러 있게 된다.
    // 단, 책을 막 열었을 때는 저장된 자리를 그대로 둔다 (멈춘 뒤 다른 곳을 읽다 닫았을 수 있다).
    val ttsAtOpen = remember { Triple(ttsIndex, speaking, mine) }
    LaunchedEffect(ttsIndex, speaking, mine) {
        if (!speaking && Triple(ttsIndex, speaking, mine) == ttsAtOpen) return@LaunchedEffect
        if (mine && !isVisible(ttsIndex)) {
            val to = ttsIndex.coerceIn(0, lastIndex)
            if (paged) anchor = Pos(to, 0)
            else if (speaking) listState.animateScrollToItem(to) else listState.scrollToItem(to)
        }
    }
    // 화면이 따라가지 못한 사이에 읽어주기를 아예 닫은 경우: 마지막으로 읽던 문단(저장된 위치)으로 간다
    var wasMine by remember { mutableStateOf(false) }
    LaunchedEffect(mine) {
        if (mine) wasMine = true
        else if (wasMine) {
            wasMine = false
            val to = (Store.books.value[doc.path]?.index ?: return@LaunchedEffect).coerceIn(0, lastIndex)
            if (!isVisible(to)) { if (paged) anchor = Pos(to, 0) else listState.scrollToItem(to) }
        }
    }

    fun startTts() {
        val from = if (mine && isVisible(ttsIndex)) ttsIndex else current
        Session.doc = doc
        TtsService.play(ctx, from)
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        startTts()   // 거절해도 읽어주기 자체는 동작한다 (알림만 안 보임)
    }
    fun toggleTts() {
        when {
            speaking -> TtsService.send(ctx, TtsService.ACTION_PAUSE)
            Build.VERSION.SDK_INT >= 33 &&
                ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> startTts()
        }
    }

    // ── 글자 모양 ──
    val family = remember(settings.fontId) { resolveFont(ctx, settings.fontId) }
    val textColor = Color(settings.textColor)
    val style = remember(settings, family) {
        TextStyle(
            color = textColor,
            fontSize = settings.fontSize.sp,
            lineHeight = (settings.fontSize * settings.lineHeight).sp,
            fontFamily = family,
            fontWeight = if (settings.bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = if (settings.justify) TextAlign.Justify else TextAlign.Start,
            textIndent = if (settings.indent) TextIndent(firstLine = settings.fontSize.sp) else TextIndent.None,
        )
    }
    val highlight = textColor.copy(alpha = 0.13f)
    // 키보드가 올라와도 본문 크기는 그대로 둔다 (크기가 바뀌면 쪽을 처음부터 다시 나눠야 한다)
    // 키보드가 떠 있는 동안에는 아래 내비게이션 영역 높이도 달라지므로, 키보드가 뜨기 전 값을 붙잡아 둔다.
    val liveInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime).asPaddingValues()
    val insetDir = LocalLayoutDirection.current
    val nowInsets = PaddingValues.Absolute(
        left = liveInsets.calculateLeftPadding(insetDir),
        top = liveInsets.calculateTopPadding(),
        right = liveInsets.calculateRightPadding(insetDir),
        bottom = liveInsets.calculateBottomPadding(),
    )
    val imeOpen = WindowInsets.ime.getBottom(density) > 0
    val heldInsets = remember { mutableStateOf<PaddingValues?>(null) }
    val insets = if (imeOpen) heldInsets.value ?: nowInsets else nowInsets
    if (!imeOpen) SideEffect { heldInsets.value = nowInsets }

    // ── 쪽수: 지금 화면 크기·글자 모양으로 문서 전체를 쪽으로 나눈 결과 ──
    // 큰 파일은 시간이 걸리므로 화면이 멈추지 않게 조금씩 나눠 계산하고, 끝나기 전에는 % 로만 보여 준다.
    var bodySize by remember { mutableStateOf(IntSize.Zero) }
    val indexMeasurer = rememberTextMeasurer(cacheSize = 0)
    val marginPx = with(density) { settings.margin.dp.toPx() }
    val textWidth = if (bodySize.width > 0) maxOf(1, (bodySize.width / columns - 2 * marginPx).toInt()) else 0
    val gapPx = with(density) { settings.paraSpacing.dp.toPx() }
    val blankPx = with(density) { (settings.fontSize * 0.7f).dp.toPx() }
    val pageStarts by produceState<List<Pos>?>(null, doc, style, textWidth, bodySize.height, gapPx, blankPx, settings.charWrap) {
        // 화면 크기나 글자 모양이 바뀌어 다시 셀 때는, 새 결과가 나올 때까지 직전 쪽수를 그대로 보여 준다.
        // (키보드가 뜨면 아래 시스템 영역 크기가 바뀌어 다시 세게 되는데, 그때 쪽 이동 창이 닫히면 안 된다)
        if (textWidth <= 0 || bodySize.height <= 0 || total == 0) return@produceState
        val pager = Paginator(doc, indexMeasurer, style, textWidth, bodySize.height, gapPx, blankPx, settings.charWrap)
        val out = ArrayList<Pos>()
        var pos = Pos(0, 0)
        var sliceStart = System.nanoTime()
        while (pos.para < total) {
            out += pos
            val next = pager.pageFrom(pos).end
            if (next == pos) break
            pos = next
            if (System.nanoTime() - sliceStart > 8_000_000) {
                withFrameNanos { }
                sliceStart = System.nanoTime()
            }
        }
        value = out
    }

    // 스크롤 방식에서 화면 맨 위에 걸친 줄을 알아내기 위한 문단 하나짜리 캐시
    val lineCache = remember(style, textWidth, settings.charWrap) { arrayOfNulls<Any>(2) }
    fun layoutOf(i: Int): TextLayoutResult? {
        if (textWidth <= 0 || i !in 0 until total || doc.paras[i].isEmpty()) return null
        if (lineCache[0] == i) return lineCache[1] as TextLayoutResult
        val text = if (settings.charWrap) charWrapped(doc.paras[i]) else doc.paras[i]
        val l = indexMeasurer.measure(text, style, constraints = Constraints.fixedWidth(textWidth))
        lineCache[0] = i
        lineCache[1] = l
        return l
    }
    /** 지금 보고 있는 쪽 (0부터). 아직 계산 중이면 null */
    val pageNo by remember(lineCache, gapPx, paged) {
        derivedStateOf {
            val starts = pageStarts ?: return@derivedStateOf null
            val pos = if (paged) anchor else {
                val i = listState.firstVisibleItemIndex
                val l = layoutOf(i)
                val y = (listState.firstVisibleItemScrollOffset - gapPx / 2 + 1f).coerceAtLeast(0f)
                Pos(i, l?.getLineForVerticalPosition(y) ?: 0)
            }
            pageOf(starts, pos)
        }
    }
    val pageCount = pageStarts?.size

    fun jumpToPage(page: Int, hideBars: Boolean) {
        val starts = pageStarts ?: return
        if (starts.isEmpty()) return
        val pos = starts[page.coerceIn(0, starts.lastIndex)]
        if (current != pos.para) prevPosition = current
        if (hideBars) barsVisible = false
        if (paged) anchor = pos else {
            val offset = if (pos.line == 0) 0 else ((layoutOf(pos.para)?.getLineTop(pos.line) ?: 0f) + gapPx / 2).toInt()
            scope.launch { listState.scrollToItem(pos.para, offset) }
        }
    }
    val pageOverlapPx = with(density) { (settings.fontSize * settings.lineHeight).sp.toPx() }

    /** 한 화면 넘기기 (탭, 볼륨키, 리모컨) */
    fun page(direction: Int) {
        if (paged) {
            pageTurns.tryEmit(direction)
        } else {
            val info = listState.layoutInfo
            val h = info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding - pageOverlapPx
            scope.launch { listState.animateScrollBy(direction * h) }
        }
    }

    // 볼륨키·리모컨(Page Up/Down)으로 넘기기. 읽어주는 중에는 볼륨키를 원래대로 음량 조절에 쓴다.
    val pageFn by rememberUpdatedState<(Int) -> Unit> { page(it) }
    val volumePaging by rememberUpdatedState(settings.volumeKeys && !speaking)
    val audio = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    DisposableEffect(Unit) {
        ReaderKeys.handler = { code, down ->
            // 전화가 울리거나 통화 중이거나, 음악·영상 등 다른 소리가 나는 중이면
            // 볼륨키는 페이지를 넘기지 않고 원래대로 음량을 조절한다.
            val isVolume = code == KeyEvent.KEYCODE_VOLUME_DOWN || code == KeyEvent.KEYCODE_VOLUME_UP
            val volumeForPaging = isVolume && volumePaging &&
                audio.mode == AudioManager.MODE_NORMAL && !audio.isMusicActive
            val dir = when (code) {
                KeyEvent.KEYCODE_PAGE_DOWN -> 1
                KeyEvent.KEYCODE_PAGE_UP -> -1
                KeyEvent.KEYCODE_VOLUME_DOWN -> if (volumeForPaging) 1 else 0
                KeyEvent.KEYCODE_VOLUME_UP -> if (volumeForPaging) -1 else 0
                else -> 0
            }
            if (dir != 0 && down) pageFn(dir)
            dir != 0
        }
        onDispose { ReaderKeys.handler = null }
    }

    // 자동 스크롤 (스크롤 방식 전용). 화면을 끌거나 끝에 닿으면 멈춘다.
    val autoSpeed by rememberUpdatedState(settings.autoScrollSpeed)
    LaunchedEffect(autoScroll, paged) {
        if (!autoScroll || paged) return@LaunchedEffect
        try {
            listState.scroll {
                var last = withFrameNanos { it }
                while (true) {
                    val now = withFrameNanos { it }
                    val px = (now - last) / 1e9f * autoSpeed * density.density
                    last = now
                    scrollBy(px)
                    if (!listState.canScrollForward) break
                }
            }
        } finally {
            autoScroll = false
        }
    }

    // 탭 영역: -1 이전, 1 다음, 0 메뉴
    val tapLayout by rememberUpdatedState(settings.tapLayout)
    fun zone(pos: Offset, size: IntSize): Int {
        if (tapLayout == 3) return when {
            pos.y < size.height * 0.3f -> -1
            pos.y > size.height * 0.7f -> 1
            else -> 0
        }
        val side = when {
            pos.x < size.width * 0.3f -> -1
            pos.x > size.width * 0.7f -> 1
            else -> 0
        }
        return when (tapLayout) {
            1 -> -side
            2 -> if (side != 0) 1 else 0
            else -> side
        }
    }

    val chapters by produceState<List<Int>>(emptyList(), doc) {
        value = withContext(Dispatchers.Default) { doc.chapters }
    }

    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectTapGestures { pos ->
                if (barsVisible) {
                    barsVisible = false
                } else when (zone(pos, size)) {
                    -1 -> pageFn(-1)
                    1 -> pageFn(1)
                    else -> barsVisible = true
                }
            }
        },
        contentAlignment = Alignment.TopCenter,
    ) {
        val layoutDir = LocalLayoutDirection.current
        // 상태바(시계)·내비게이션바·카메라 구멍 영역에는 글자를 그리지 않는다.
        // 기기·방향·접힘 상태에 따라 시스템이 알려 주는 크기만큼 자동으로 줄어든다.
        Column(
            Modifier.fillMaxHeight().widthIn(max = if (columns == 2) Dp.Unspecified else 900.dp).fillMaxWidth().padding(
                start = insets.calculateLeftPadding(layoutDir),
                end = insets.calculateRightPadding(layoutDir),
                top = insets.calculateTopPadding(),
                bottom = insets.calculateBottomPadding(),
            )
        ) {
            Box(Modifier.weight(1f).fillMaxWidth().onSizeChanged { bodySize = it }) {
                when {
                    total == 0 -> Text("내용이 없는 파일입니다.", style = style, modifier = Modifier.align(Alignment.Center))
                    paged -> PagedBody(
                        doc = doc,
                        settings = settings,
                        style = style,
                        columns = columns,
                        bg = Color(settings.bgColor),
                        highlight = highlight,
                        highlightPara = if (mine) ttsIndex else -1,
                        anchor = anchor,
                        onAnchor = { anchor = it },
                        turns = pageTurns,
                        onPageInfo = { first, last, atEnd -> pageFirst = first; pageLast = last; pageAtEnd = atEnd },
                    )
                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
                    ) {
                        items(count = total) { i ->
                            val p = doc.paras[i]
                            if (p.isEmpty()) {
                                Spacer(Modifier.height((settings.fontSize * 0.7f).dp))
                            } else {
                                Text(
                                    if (settings.charWrap) remember(p) { charWrapped(p) } else p,
                                    style = style,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (mine && ttsIndex == i) highlight else Color.Transparent)
                                        .padding(horizontal = settings.margin.dp, vertical = (settings.paraSpacing / 2).dp),
                                )
                            }
                        }
                    }
                }
            }
            if (settings.statusBar) StatusLine(doc, chapters, current, total, pageNo, pageCount, textColor, settings.margin)
        }

        // 왼쪽 가장자리를 위아래로 쓸어 밝기 조절
        if (settings.edgeBrightness) {
            val currentBrightness by rememberUpdatedState(settings.brightness)
            Box(
                Modifier.align(Alignment.CenterStart).fillMaxHeight(0.7f).width(26.dp).pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { liveBrightness = if (currentBrightness < 0f) 0.5f else currentBrightness },
                        onDragEnd = {
                            liveBrightness?.let { v -> Store.update { copy(brightness = v) } }
                            liveBrightness = null
                        },
                        onDragCancel = { liveBrightness = null },
                    ) { change, dy ->
                        change.consume()
                        liveBrightness = ((liveBrightness ?: 0.5f) - dy / size.height * 1.2f).coerceIn(0.01f, 1f)
                    }
                }
            )
        }
        liveBrightness?.let { v ->
            Surface(shape = RoundedCornerShape(12.dp), tonalElevation = 6.dp, modifier = Modifier.align(Alignment.Center)) {
                Text("밝기 ${(v * 100).roundToInt()}%", modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            }
        }

        // 멀리 이동한 뒤 잠깐 보이는 '이전 위치로' 버튼
        val prev = prevPosition
        if (prev != null && !barsVisible) {
            Surface(
                shape = CircleShape,
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = insets.calculateBottomPadding() + 36.dp)
                    .clip(CircleShape)
                    .clickable {
                        prevPosition = null
                        moveTo(prev)
                    },
            ) {
                Text("↩ 이전 위치로", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
            }
        }

        // ── 위/아래 메뉴 ──
        AnimatedVisibility(barsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.statusBarsPadding().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "목록으로") }
                    Text(
                        doc.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { showSearch = true }) { Icon(Icons.Filled.Search, "본문 검색") }
                    IconButton(onClick = { showNav = true }) { Icon(Icons.AutoMirrored.Filled.Toc, "목차·책갈피") }
                    val marked = marks.any { it.index == current }
                    IconButton(onClick = {
                        val text = (current..minOf(lastIndex, current + 5))
                            .firstNotNullOfOrNull { doc.paras.getOrNull(it)?.takeIf { p -> p.isNotBlank() } } ?: ""
                        Store.toggleBookmark(doc.path, current, text.trim())
                        Toast.makeText(ctx, if (marked) "책갈피를 지웠습니다" else "책갈피를 추가했습니다", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(if (marked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, "책갈피")
                    }
                }
            }
        }
        AnimatedVisibility(barsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                BottomBar(
                    current = current,
                    total = total,
                    onJump = { jumpTo(it, hideBars = false) },
                    pageNo = pageNo,
                    pageCount = pageCount,
                    onJumpPage = { jumpToPage(it, hideBars = false) },
                    onAskPage = { showPageJump = true },
                    speaking = speaking,
                    ttsActive = mine,
                    onToggleTts = { toggleTts() },
                    onPrev = { TtsService.send(ctx, TtsService.ACTION_PREV) },
                    onNext = { TtsService.send(ctx, TtsService.ACTION_NEXT) },
                    autoScroll = if (paged) null else autoScroll,
                    onAutoScroll = {
                        autoScroll = !autoScroll
                        if (autoScroll) barsVisible = false
                    },
                    onSettings = { showSettings = true },
                )
            }
        }
    }

    if (showSettings) SettingsSheet(doc) { showSettings = false }
    if (showNav) NavSheet(doc, marks, current, onJump = { showNav = false; jumpTo(it) }) { showNav = false }
    if (showSearch) SearchSheet(doc, onJump = { showSearch = false; jumpTo(it) }) { showSearch = false }
    val count = pageCount
    if (showPageJump && count != null && count > 0) {
        PageJumpDialog(
            current = pageNo ?: 0,
            count = count,
            onJump = { showPageJump = false; jumpToPage(it, hideBars = true) },
            onDismiss = { showPageJump = false },
        )
    }
}

/** [starts] (쪽마다의 시작 위치) 에서 [pos] 가 들어 있는 쪽 번호 (0부터) */
private fun pageOf(starts: List<Pos>, pos: Pos): Int {
    var lo = 0
    var hi = starts.size - 1
    var found = 0
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        val s = starts[mid]
        if (s.para < pos.para || (s.para == pos.para && s.line <= pos.line)) {
            found = mid
            lo = mid + 1
        } else hi = mid - 1
    }
    return found
}

/** 쪽 번호를 직접 입력해서 이동 */
@Composable
private fun PageJumpDialog(current: Int, count: Int, onJump: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val n = text.toIntOrNull()
    val valid = n != null && n in 1..count
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("쪽 이동") },
        text = {
            Column {
                Text(
                    "지금 ${current + 1}쪽 · 전체 ${count}쪽",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.isDigit() }.take(7) },
                    label = { Text("이동할 쪽 (1~$count)") },
                    singleLine = true,
                    isError = text.isNotEmpty() && !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { if (valid) onJump(n!! - 1) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                Row {
                    TextButton(onClick = { onJump(0) }) { Text("처음") }
                    TextButton(onClick = { onJump(count / 2) }) { Text("가운데") }
                    TextButton(onClick = { onJump(count - 1) }) { Text("끝") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onJump(n!! - 1) }, enabled = valid) { Text("이동") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

/** 본문 아래 한 줄: 지금 챕터 · 진행률 · 시계 · 배터리 */
@Composable
private fun StatusLine(
    doc: Doc, chapters: List<Int>, current: Int, total: Int, pageNo: Int?, pageCount: Int?, color: Color, margin: Float,
) {
    val ctx = LocalContext.current
    val clock by produceState("") {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            val battery = runCatching {
                val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                if (level >= 0 && scale > 0) "  ·  배터리 ${level * 100 / scale}%" else ""
            }.getOrDefault("")
            value = fmt.format(Date()) + battery
            delay(20_000)
        }
    }
    val chapter = remember(chapters, current) {
        val n = chapters.indexOfLast { it <= current }
        if (n >= 0) doc.paras[chapters[n]].trim() else doc.title
    }
    val percent = if (total <= 1) 100 else current * 100 / (total - 1)
    val dim = color.copy(alpha = 0.55f)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = maxOf(12f, margin).dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(chapter, color = dim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        val where = if (pageNo != null && pageCount != null) "${pageNo + 1} / ${pageCount}쪽" else "$percent%"
        Text("$where  ·  $clock", color = dim, fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun BottomBar(
    current: Int,
    total: Int,
    onJump: (Int) -> Unit,
    pageNo: Int?,                  // null = 쪽수 계산 중 (그동안은 문단 기준으로 이동)
    pageCount: Int?,
    onJumpPage: (Int) -> Unit,
    onAskPage: () -> Unit,
    speaking: Boolean,
    ttsActive: Boolean,
    onToggleTts: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    autoScroll: Boolean?,          // null = 페이지 방식이라 쓸 수 없음
    onAutoScroll: () -> Unit,
    onSettings: () -> Unit,
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val byPage = pageNo != null && pageCount != null
    val max = if (byPage) pageCount!! - 1 else total - 1          // 막대의 끝 값
    val now = if (byPage) pageNo!! else current
    val shown = (dragging?.roundToInt() ?: now).coerceIn(0, maxOf(0, max))
    val percent = if (max <= 0) 100 else shown * 100 / max

    Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (max > 0) {
            Slider(
                colors = appSliderColors(),
                value = dragging ?: now.toFloat(),
                onValueChange = { dragging = it },
                onValueChangeFinished = {
                    val target = dragging?.roundToInt()
                    dragging = null
                    if (target != null) { if (byPage) onJumpPage(target) else onJump(target) }
                },
                valueRange = 0f..max.toFloat(),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrev, enabled = ttsActive) { Icon(Icons.Filled.SkipPrevious, "이전 문단") }
            FilledIconButton(onClick = onToggleTts) {
                Icon(if (speaking) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (speaking) "일시정지" else "읽어주기")
            }
            IconButton(onClick = onNext, enabled = ttsActive) { Icon(Icons.Filled.SkipNext, "다음 문단") }
            Spacer(Modifier.width(8.dp))
            // 쪽 번호를 누르면 번호를 직접 입력해서 이동할 수 있다
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = byPage, onClick = onAskPage),
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(
                        if (byPage) "${shown + 1} / ${pageCount}쪽" else "$percent%",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                    )
                    Text(
                        if (byPage) "$percent% · 눌러서 쪽 이동" else "쪽수 계산 중…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (autoScroll != null) {
                IconButton(onClick = onAutoScroll) {
                    Icon(
                        Icons.Filled.KeyboardDoubleArrowDown, "자동 스크롤",
                        tint = if (autoScroll) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "설정") }
        }
    }
}

// ───────────────────────── 페이지 방식 ─────────────────────────

/** 문서 안의 위치: [para] 문단의 [line] 번째 줄 */
private data class Pos(val para: Int, val line: Int)

/** 한 페이지에 그려지는 문단 조각: [from] 줄부터 [to] 줄 앞까지를 세로 위치 [y] 에 그린다 */
private class Slice(val para: Int, val layout: TextLayoutResult, val from: Int, val to: Int, val y: Float)

private class Page(val start: Pos, val end: Pos, val slices: List<Slice>)

/** 한 화면에 보이는 쪽들: 보통 한 쪽, 넓은 화면에서는 두 쪽 */
private class Screen(val pages: List<Page>) {
    val start: Pos get() = pages.first().start
    val end: Pos get() = pages.last().end
}

/**
 * 화면 크기와 글자 모양에 맞춰 페이지를 잘라 낸다.
 * 문서 전체를 미리 나누지 않고, 지금 위치에서 앞·뒤 한 페이지씩만 계산한다(큰 파일도 바로 열림).
 */
private class Paginator(
    private val doc: Doc,
    private val measurer: TextMeasurer,
    private val style: TextStyle,
    private val width: Int,
    private val height: Int,
    private val gap: Float,       // 문단 사이 간격
    private val blank: Float,     // 빈 줄 높이
    private val charWrap: Boolean,
) {
    private val cache = HashMap<Int, TextLayoutResult>()

    private fun layout(i: Int): TextLayoutResult {
        cache[i]?.let { return it }
        if (cache.size > 300) cache.clear()
        val text = if (charWrap) charWrapped(doc.paras[i]) else doc.paras[i]
        return measurer.measure(text, style, constraints = Constraints.fixedWidth(maxOf(1, width))).also { cache[i] = it }
    }

    /** [start] 에서 시작하는 한 페이지 */
    fun pageFrom(start: Pos): Page {
        val total = doc.paras.size
        val slices = ArrayList<Slice>()
        var y = 0f
        var p = start.para.coerceAtLeast(0)
        var line = start.line
        while (p < total) {
            if (doc.paras[p].isEmpty()) {
                if (slices.isNotEmpty()) y += blank
                p++; line = 0
                if (y >= height) break
                continue
            }
            val l = layout(p)
            if (line >= l.lineCount) { p++; line = 0; continue }
            val top = l.getLineTop(line)
            var to = line
            while (to < l.lineCount && y + (l.getLineBottom(to) - top) <= height) to++
            if (to == line) {
                if (slices.isNotEmpty()) return Page(start, Pos(p, line), slices)
                to = line + 1          // 한 줄이 화면보다 커도 최소 한 줄은 넣는다
            }
            slices += Slice(p, l, line, to, y)
            y += l.getLineBottom(to - 1) - top
            if (to < l.lineCount) return Page(start, Pos(p, to), slices)
            y += gap
            p++; line = 0
        }
        return Page(start, Pos(p, 0), slices)
    }

    /** [end] 바로 앞에서 끝나는 페이지의 시작 위치 */
    fun startBefore(end: Pos): Pos {
        var y = 0f
        var p = end.para
        var line = end.line
        var result = end
        while (true) {
            if (line == 0) {
                p--
                if (p < 0) return Pos(0, 0)
                if (doc.paras[p].isEmpty()) {
                    y += blank
                    if (y >= height) return result
                    continue
                }
                if (y > 0f) y += gap
                line = layout(p).lineCount
            }
            val l = layout(p)
            if (line > l.lineCount) line = l.lineCount
            while (line > 0) {
                val h = l.getLineBottom(line - 1) - l.getLineTop(line - 1)
                if (y + h > height) return if (result == end) Pos(p, line - 1) else result
                y += h
                line--
                result = Pos(p, line)
            }
        }
    }
}

@Composable
private fun PagedBody(
    doc: Doc,
    settings: ReaderSettings,
    style: TextStyle,
    columns: Int,
    bg: Color,
    highlight: Color,
    highlightPara: Int,
    anchor: Pos,
    onAnchor: (Pos) -> Unit,
    turns: SharedFlow<Int>,
    onPageInfo: (first: Int, last: Int, atEnd: Boolean) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val density = LocalDensity.current
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val marginPx = with(density) { settings.margin.dp.toPx() }
        val measurer = rememberTextMeasurer(cacheSize = 0)
        val colW = w / columns          // 한 쪽의 폭
        val total = doc.paras.size
        val pager = remember(doc, style, colW, h, settings.margin, settings.paraSpacing, settings.charWrap) {
            Paginator(
                doc, measurer, style,
                width = (colW - 2 * marginPx).toInt(),
                height = h,
                gap = with(density) { settings.paraSpacing.dp.toPx() },
                blank = with(density) { (settings.fontSize * 0.7f).dp.toPx() },
                charWrap = settings.charWrap,
            )
        }
        /** [start] 에서 시작하는 한 화면 (한 쪽 또는 두 쪽) */
        fun screenFrom(start: Pos): Screen {
            val pages = ArrayList<Page>(columns)
            var s = start
            repeat(columns) {
                if (pages.isEmpty() || s.para < total) {
                    val pg = pager.pageFrom(s)
                    pages += pg
                    s = pg.end
                }
            }
            return Screen(pages)
        }
        val current = remember(pager, anchor, columns) { screenFrom(anchor) }
        LaunchedEffect(current) {
            onPageInfo(
                current.pages.first().slices.firstOrNull()?.para ?: anchor.para,
                current.pages.last().slices.lastOrNull()?.para ?: anchor.para,
                current.end.para >= total,
            )
        }

        val progress = remember { Animatable(0f) }                       // 넘김 진행도 0..1
        var turning by remember { mutableStateOf<Pair<Int, Screen>?>(null) } // (방향, 넘어갈 화면)
        var busy by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val anim by rememberUpdatedState(settings.pageAnim)
        val reversed by rememberUpdatedState(settings.tapLayout == 1)     // 오른쪽→왼쪽으로 읽는 배치
        val commitAnchor by rememberUpdatedState(onAnchor)

        fun targetFor(dir: Int): Screen? =
            if (dir > 0) {
                if (current.end.para >= total) null else screenFrom(current.end)
            } else {
                var s = current.start
                repeat(columns) { s = pager.startBefore(s) }     // 두 쪽 보기면 두 쪽만큼 되돌아간다
                if (s == current.start) null else screenFrom(s)
            }
        val target by rememberUpdatedState<(Int) -> Screen?> { targetFor(it) }

        /** 넘김을 끝낸다: [commit] 이면 다음 페이지로 확정, 아니면 제자리로 */
        suspend fun settle(commit: Boolean) {
            val t = turning ?: return
            busy = true
            if (anim != 0) progress.animateTo(if (commit) 1f else 0f, tween(230))
            if (commit) commitAnchor(t.second.start)
            turning = null
            progress.snapTo(0f)
            withFrameNanos { }      // 새 위치가 화면에 반영된 뒤 다음 넘김을 받는다
            busy = false
        }

        // 탭·볼륨키로 넘기기
        LaunchedEffect(Unit) {
            turns.collect { dir ->
                if (busy || turning != null) return@collect
                val t = target(dir) ?: return@collect
                turning = dir to t
                settle(true)
            }
        }

        // 손가락으로 끌어서 넘기기
        val dragModifier = Modifier.pointerInput(Unit) {
            var dragX = 0f
            detectHorizontalDragGestures(
                onDragStart = { dragX = 0f },
                onDragEnd = { if (!busy) scope.launch { settle(progress.value > 0.18f) } },
                onDragCancel = { if (!busy) scope.launch { settle(false) } },
            ) { change, dx ->
                change.consume()
                if (busy) return@detectHorizontalDragGestures
                dragX += dx
                val dir = (if (dragX < 0) 1 else -1) * (if (reversed) -1 else 1)
                val t = turning
                if (t == null || t.first != dir) {
                    val pg = target(dir)
                    turning = if (pg != null) dir to pg else null
                }
                val fraction = if (turning != null) (abs(dragX) / size.width).coerceIn(0f, 1f) else 0f
                scope.launch { progress.snapTo(fraction) }
            }
        }

        @Composable
        fun PageLayer(screen: Screen, modifier: Modifier = Modifier) {
            Canvas(modifier.fillMaxSize()) {
                drawRect(bg)
                screen.pages.forEachIndexed { column, page ->
                    val left = column * colW.toFloat()
                    for (s in page.slices) {
                        val top = s.layout.getLineTop(s.from)
                        val height = s.layout.getLineBottom(s.to - 1) - top
                        if (s.para == highlightPara) {
                            drawRect(highlight, topLeft = Offset(left, s.y), size = Size(colW.toFloat(), height))
                        }
                        clipRect(left = left, top = s.y, right = left + colW, bottom = s.y + height) {
                            drawText(s.layout, topLeft = Offset(left + marginPx, s.y - top))
                        }
                    }
                }
            }
        }

        Box(Modifier.fillMaxSize().then(dragModifier)) {
            val t = turning
            if (t == null || anim == 0) {
                PageLayer(current)
            } else {
                val dir = t.first
                val next = t.second
                val sx = if (reversed) -1f else 1f
                when (anim) {
                    // 덮기: 종이를 한 장씩 걷어 내듯, 위에 있는 장만 움직인다
                    2 -> if (dir > 0) {
                        PageLayer(next)
                        PageLayer(current, Modifier.graphicsLayer {
                            translationX = -sx * progress.value * size.width
                            shadowElevation = 24f
                        })
                    } else {
                        PageLayer(current)
                        PageLayer(next, Modifier.graphicsLayer {
                            translationX = -sx * (1f - progress.value) * size.width
                            shadowElevation = 24f
                        })
                    }
                    // 흐려짐
                    3 -> {
                        PageLayer(current)
                        PageLayer(next, Modifier.graphicsLayer { alpha = progress.value })
                    }
                    // 위로 밀기
                    4 -> {
                        PageLayer(current, Modifier.graphicsLayer { translationY = -dir * progress.value * size.height })
                        PageLayer(next, Modifier.graphicsLayer { translationY = dir * (1f - progress.value) * size.height })
                    }
                    // 밀기: 두 장이 나란히 옆으로 움직인다
                    else -> {
                        PageLayer(current, Modifier.graphicsLayer { translationX = -dir * sx * progress.value * size.width })
                        PageLayer(next, Modifier.graphicsLayer { translationX = dir * sx * (1f - progress.value) * size.width })
                    }
                }
            }
        }
    }
}

// ───────────────────────── 보기 설정 ─────────────────────────

private class Theme(val name: String, val bg: Long, val text: Long)

private val THEMES = listOf(
    Theme("흰 종이", 0xFFFFFFFF, 0xFF222222),
    Theme("세피아", 0xFFF4ECD8, 0xFF5B4636),
    Theme("회색", 0xFFE0E0E0, 0xFF202020),
    Theme("연두", 0xFFCCE8CF, 0xFF1F3B24),
    Theme("어두움", 0xFF2B2B2B, 0xFFC8C8C8),
    Theme("검정", 0xFF000000, 0xFFB0B0B0),
)

private val SETTING_TABS = listOf("화면", "넘김", "읽어주기", "텍스트")
private val PAGE_ANIMS = listOf("없음", "밀기", "덮기", "흐려짐", "위로 밀기")
private val TAP_LAYOUTS = listOf("왼쪽 이전 · 오른쪽 다음", "왼쪽 다음 · 오른쪽 이전", "양쪽 모두 다음", "위 이전 · 아래 다음")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SettingsSheet(doc: Doc, onDismiss: () -> Unit) {
    val s by Store.settings.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    val hint = MaterialTheme.colorScheme.onSurfaceVariant

    // 본문이 가려지지 않도록 뒤 배경을 어둡게 하지 않는다 → 바꾸는 즉시 결과가 보인다
    ModalBottomSheet(onDismissRequest = onDismiss, scrimColor = Color.Transparent) {
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SETTING_TABS.forEachIndexed { i, label -> FilterChip(tab == i, { tab = i }, { Text(label) }) }
        }
        Column(
            Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp + WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            when (tab) {
                0 -> DisplaySettings(s)
                1 -> {
                    Label("넘기는 방식")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!s.pageMode, { Store.update { copy(pageMode = false) } }, { Text("세로 스크롤") })
                        FilterChip(s.pageMode, { Store.update { copy(pageMode = true) } }, { Text("페이지") })
                    }
                    if (s.pageMode) {
                        Label("넘김 효과")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PAGE_ANIMS.forEachIndexed { i, label ->
                                FilterChip(s.pageAnim == i, { Store.update { copy(pageAnim = i) } }, { Text(label) })
                            }
                        }
                        Text("화면을 옆으로 끌어서도 넘길 수 있습니다.", style = MaterialTheme.typography.bodySmall, color = hint)
                        SwitchRow("넓은 화면(태블릿·펼친 화면)에서 두 쪽 보기", s.twoColumn) { Store.update { copy(twoColumn = it) } }
                    } else {
                        SliderRow("자동 속도", s.autoScrollSpeed, 5f..150f, "${s.autoScrollSpeed.roundToInt()}") {
                            Store.update { copy(autoScrollSpeed = it.roundToInt().toFloat()) }
                        }
                        Text("자동 스크롤은 아래 메뉴의 겹화살표 버튼으로 켭니다. 화면을 끌면 멈춥니다.", style = MaterialTheme.typography.bodySmall, color = hint)
                    }

                    Label("화면을 눌렀을 때")
                    TAP_LAYOUTS.forEachIndexed { i, label ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .clickable { Store.update { copy(tapLayout = i) } }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ZonePreview(i, selected = s.tapLayout == i)
                            Spacer(Modifier.width(14.dp))
                            Text(
                                label,
                                fontWeight = if (s.tapLayout == i) FontWeight.Bold else FontWeight.Normal,
                                color = if (s.tapLayout == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Text("가운데를 누르면 메뉴가 열립니다.", style = MaterialTheme.typography.bodySmall, color = hint)

                    Label("조작")
                    SwitchRow("볼륨키로 넘기기", s.volumeKeys) { Store.update { copy(volumeKeys = it) } }
                    Text("전화가 오거나 통화 중일 때, 음악·영상 소리가 나는 중일 때는 볼륨키가 음량 조절로 동작합니다.", style = MaterialTheme.typography.bodySmall, color = hint)
                    SwitchRow("왼쪽 가장자리를 쓸어 밝기 조절", s.edgeBrightness) { Store.update { copy(edgeBrightness = it) } }

                    Label("화면")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("방향 자동", "세로 고정", "가로 고정").forEachIndexed { i, label ->
                            FilterChip(s.orientation == i, { Store.update { copy(orientation = i) } }, { Text(label) })
                        }
                    }
                    SwitchRow("전체 화면 (상태바·내비게이션바 숨김)", s.fullscreen) { Store.update { copy(fullscreen = it) } }
                    SwitchRow("아래 정보줄 (챕터·진행률·시계·배터리)", s.statusBar) { Store.update { copy(statusBar = it) } }
                    SwitchRow("읽는 동안 화면 켜 두기", s.keepScreenOn) { Store.update { copy(keepScreenOn = it) } }
                }
                2 -> {
                    VoiceSettings(s)
                    Label("읽는 방식")
                    SliderRow("속도", s.ttsRate, 0.5f..3.0f, String.format("%.1f배", s.ttsRate)) {
                        Store.update { copy(ttsRate = (it * 10).roundToInt() / 10f) }
                    }
                    SliderRow("음높이", s.ttsPitch, 0.5f..2.0f, String.format("%.1f", s.ttsPitch)) {
                        Store.update { copy(ttsPitch = (it * 10).roundToInt() / 10f) }
                    }
                    SwitchRow("장식 기호(★, ※, ─── 등)는 읽지 않기", s.ttsSkipSymbols) { Store.update { copy(ttsSkipSymbols = it) } }

                    val sleepMinutes by TtsBus.sleepMinutes.collectAsState()
                    val sleepUntil by TtsBus.sleepUntil.collectAsState()
                    Label(
                        "취침 타이머" + when {
                            sleepUntil > 0 -> "  ·  " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(sleepUntil)) + "쯤 멈춤"
                            sleepMinutes > 0 -> "  ·  읽기 시작하면 ${sleepMinutes}분 뒤 멈춤"
                            else -> ""
                        }
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 15, 30, 60, 90).forEach { m ->
                            FilterChip(sleepMinutes == m, { TtsBus.setSleep(m) }, { Text(if (m == 0) "끔" else "${m}분") })
                        }
                    }
                    Text(
                        "속도·음높이는 다음 문단부터 적용됩니다. 목소리는 기기 설정의 'TTS(텍스트 음성 변환)'에서 바꿀 수 있습니다.",
                        style = MaterialTheme.typography.bodySmall, color = hint,
                    )
                }
                else -> {
                    Label("인코딩 (글자가 깨져 보일 때)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            doc.forced == null,
                            { Store.setEncoding(doc.path, null) },
                            { Text(if (doc.forced == null) "자동 (${doc.charset})" else "자동") },
                        )
                        TextLoader.CHARSETS.forEach { (label, name) ->
                            FilterChip(doc.forced == name, { Store.setEncoding(doc.path, name) }, { Text(label) })
                        }
                    }
                    Text("이 파일에만 적용됩니다.", style = MaterialTheme.typography.bodySmall, color = hint)

                    Label("줄바꿈 정리")
                    SwitchRow("강제 줄바꿈 이어 붙이기", s.joinLines) { Store.update { copy(joinLines = it) } }
                    Text(
                        "일정한 글자 수마다 줄이 끊겨 있는 파일을 문단 단위로 다시 붙입니다. 그런 파일이 아니면 아무것도 바뀌지 않습니다. " +
                            "원본 파일은 건드리지 않습니다. 켜고 끌 때 문단 수가 달라져 읽던 위치·책갈피가 조금 어긋날 수 있습니다.",
                        style = MaterialTheme.typography.bodySmall, color = hint,
                    )
                }
            }
        }
    }
}

/** 탭 영역을 작은 그림으로 보여 준다 */
@Composable
private fun ZonePreview(layout: Int, selected: Boolean) {
    val line = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val fill = line.copy(alpha = 0.18f)
    val labels = when (layout) {
        0 -> listOf("이전", "메뉴", "다음")
        1 -> listOf("다음", "메뉴", "이전")
        2 -> listOf("다음", "메뉴", "다음")
        else -> listOf("이전", "메뉴", "다음")
    }
    val shape = RoundedCornerShape(6.dp)
    val cell: @Composable (String, Modifier) -> Unit = { text, m ->
        Box(m.background(if (text == "메뉴") Color.Transparent else fill), contentAlignment = Alignment.Center) {
            Text(text, fontSize = 10.sp, color = line)
        }
    }
    if (layout == 3) {
        Column(Modifier.size(84.dp, 60.dp).clip(shape).border(1.dp, line, shape)) {
            labels.forEach { cell(it, Modifier.weight(1f).fillMaxWidth()) }
        }
    } else {
        Row(Modifier.size(84.dp, 60.dp).clip(shape).border(1.dp, line, shape)) {
            labels.forEach { cell(it, Modifier.weight(1f).fillMaxHeight()) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DisplaySettings(s: ReaderSettings) {
    val ctx = LocalContext.current
    var fontsTick by remember { mutableIntStateOf(0) }
    val customFonts = remember(fontsTick) { fontsDir(ctx).list()?.sorted() ?: emptyList() }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val id = importFont(ctx, uri)
            if (id != null) {
                fontsTick++
                Store.update { copy(fontId = id) }
            } else {
                Toast.makeText(ctx, "글꼴 파일(ttf, otf)만 추가할 수 있습니다.", Toast.LENGTH_SHORT).show()
            }
        }
    }
    var themeTick by remember { mutableIntStateOf(0) }
    // 지금 고치는 색이 낮용인지 밤용인지 (휴대폰이 다크 모드이고 따라가기가 켜져 있으면 밤용)
    val night = s.autoTheme && isSystemInDarkTheme()
    val curText = if (night) s.nightTextColor else s.textColor
    val curBg = if (night) s.nightBgColor else s.bgColor
    fun setColors(text: Int?, bg: Int?) = Store.update {
        if (night) copy(nightTextColor = text ?: nightTextColor, nightBgColor = bg ?: nightBgColor)
        else copy(textColor = text ?: textColor, bgColor = bg ?: bgColor)
    }

    Label("테마")
    SwitchRow("휴대폰 다크 모드 따라가기", s.autoTheme) { v -> Store.update { copy(autoTheme = v) }; themeTick++ }
    Text(
        if (!s.autoTheme) "항상 아래에서 고른 색으로 표시합니다."
        else if (night) "휴대폰이 다크 모드입니다. 지금 고르는 색은 밤(다크 모드)용으로 저장됩니다."
        else "휴대폰이 라이트 모드입니다. 지금 고르는 색은 낮용으로 저장됩니다. 다크 모드가 되면 밤용 색으로 자동 전환됩니다.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        THEMES.forEach { t ->
            val selected = curBg == t.bg.toInt() && curText == t.text.toInt()
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(Color(t.bg))
                    .border(
                        if (selected) 3.dp else 1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        CircleShape,
                    )
                    .clickable {
                        setColors(t.text.toInt(), t.bg.toInt())
                        themeTick++
                    },
                contentAlignment = Alignment.Center,
            ) { Text("가", color = Color(t.text), fontWeight = FontWeight.Bold) }
        }
    }

    Label("색상 직접 지정")
    var target by remember { mutableIntStateOf(0) }   // 0 = 글자색, 1 = 배경색
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(target == 0, { target = 0 }, { Text("글자색") })
        FilterChip(target == 1, { target = 1 }, { Text("배경색") })
    }
    val initial = remember(target, themeTick, night) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(if (target == 0) curText else curBg, it) }
    }
    var hue by remember(target, themeTick, night) { mutableFloatStateOf(initial[0]) }
    var sat by remember(target, themeTick, night) { mutableFloatStateOf(initial[1]) }
    var value by remember(target, themeTick, night) { mutableFloatStateOf(initial[2]) }
    fun applyColor() {
        val c = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
        if (target == 0) setColors(c, null) else setColors(null, c)
    }
    SliderRow("색조", hue, 0f..360f, "${hue.roundToInt()}°") { hue = it; applyColor() }
    SliderRow("채도", sat, 0f..1f, "${(sat * 100).roundToInt()}%") { sat = it; applyColor() }
    SliderRow("밝기", value, 0f..1f, "${(value * 100).roundToInt()}%") { value = it; applyColor() }

    Label("글꼴")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("sans" to "고딕(기본)", "serif" to "명조", "mono" to "고정폭").forEach { (id, label) ->
            FilterChip(s.fontId == id, { Store.update { copy(fontId = id) } }, { Text(label) })
        }
        customFonts.forEach { name ->
            val id = "file:$name"
            FilterChip(s.fontId == id, { Store.update { copy(fontId = id) } }, { Text(name.substringBeforeLast('.')) })
        }
        AssistChip(onClick = { fontPicker.launch(arrayOf("*/*")) }, label = { Text("+ 글꼴 파일 추가") })
    }
    if (s.fontId.startsWith("file:")) {
        Text(
            "선택한 글꼴 삭제",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clickable {
                File(fontsDir(ctx), s.fontId.removePrefix("file:")).delete()
                Store.update { copy(fontId = "sans") }
                fontsTick++
            }.padding(vertical = 6.dp),
        )
    }

    Label("글자 배치")
    SliderRow("글자 크기", s.fontSize, 10f..48f, "${s.fontSize.roundToInt()}") {
        Store.update { copy(fontSize = it.roundToInt().toFloat()) }
    }
    SliderRow("줄 간격", s.lineHeight, 1.0f..2.6f, String.format("%.1f", s.lineHeight)) {
        Store.update { copy(lineHeight = (it * 10).roundToInt() / 10f) }
    }
    SliderRow("문단 간격", s.paraSpacing, 0f..32f, "${s.paraSpacing.roundToInt()}") {
        Store.update { copy(paraSpacing = it.roundToInt().toFloat()) }
    }
    SliderRow("좌우 여백", s.margin, 0f..80f, "${s.margin.roundToInt()}") {
        Store.update { copy(margin = it.roundToInt().toFloat()) }
    }
    SwitchRow("굵게", s.bold) { Store.update { copy(bold = it) } }
    SwitchRow("양쪽 정렬", s.justify) { Store.update { copy(justify = it) } }
    SwitchRow("문단 첫 줄 들여쓰기", s.indent) { Store.update { copy(indent = it) } }
    SwitchRow("글자 단위 줄바꿈 (오른쪽 끝까지 채움)", s.charWrap) { Store.update { copy(charWrap = it) } }

    Label("화면 밝기")
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilterChip(s.brightness < 0f, { Store.update { copy(brightness = -1f) } }, { Text("휴대폰과 같게") })
        Slider(
            colors = appSliderColors(),
            value = if (s.brightness < 0f) 0.5f else s.brightness,
            onValueChange = { v -> Store.update { copy(brightness = v.coerceIn(0.01f, 1f)) } },
            valueRange = 0.01f..1f,
            modifier = Modifier.weight(1f).padding(start = 12.dp),
        )
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
    )
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    onChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(72.dp))
        Slider(colors = appSliderColors(), value = value.coerceIn(range), onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text(
            display,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(52.dp).padding(start = 8.dp),
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// ───────────────────────── 목차 · 책갈피 ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NavSheet(doc: Doc, marks: List<Bookmark>, current: Int, onJump: (Int) -> Unit, onDismiss: () -> Unit) {
    val chapters = doc.chapters
    var tab by remember { mutableIntStateOf(if (chapters.isEmpty() && marks.isNotEmpty()) 1 else 0) }
    val lastIndex = maxOf(1, doc.paras.size - 1)
    // 지금 읽는 챕터 = 현재 위치보다 앞에 있는 마지막 챕터
    val currentChapter = chapters.indexOfLast { it <= current }
    val hint = MaterialTheme.colorScheme.onSurfaceVariant

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(tab == 0, { tab = 0 }, { Text("목차 ${chapters.size}") })
            FilterChip(tab == 1, { tab = 1 }, { Text("책갈피 ${marks.size}") })
        }
        if (tab == 0) {
            if (chapters.isEmpty()) {
                Text(
                    "목차를 찾지 못했습니다.\n'제1화', '3장', 'Chapter 2', '프롤로그' 같은 제목 줄을 인식합니다.",
                    color = hint, modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(
                    state = rememberLazyListState(maxOf(0, currentChapter - 2)),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
                ) {
                    items(chapters.size) { n ->
                        val idx = chapters[n]
                        Row(
                            Modifier.fillMaxWidth().clickable { onJump(idx) }.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                doc.paras[idx].trim(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (n == currentChapter) FontWeight.Bold else FontWeight.Normal,
                                color = if (n == currentChapter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text("${idx * 100 / lastIndex}%", style = MaterialTheme.typography.labelMedium, color = hint)
                        }
                    }
                }
            }
        } else {
            if (marks.isEmpty()) {
                Text("책갈피가 없습니다.\n위쪽 메뉴의 책갈피 버튼으로 지금 위치를 저장할 수 있습니다.", color = hint, modifier = Modifier.padding(20.dp))
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
                    items(marks, key = { it.index }) { b ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onJump(b.index) }.padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(b.text.ifBlank { "(빈 줄)" }, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${b.index * 100 / lastIndex}%  ·  " +
                                        java.text.SimpleDateFormat("M월 d일 HH:mm", java.util.Locale.KOREAN).format(java.util.Date(b.time)),
                                    style = MaterialTheme.typography.labelMedium, color = hint,
                                )
                            }
                            IconButton(onClick = { Store.toggleBookmark(doc.path, b.index, b.text) }) {
                                Icon(Icons.Filled.Delete, "책갈피 삭제", tint = hint)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

// ───────────────────────── 본문 검색 ─────────────────────────

private const val MAX_HITS = 300

private class Hit(val index: Int, val snippet: AnnotatedString)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchSheet(doc: Doc, onJump: (Int) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<Hit>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    val mark = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    val hint = MaterialTheme.colorScheme.onSurfaceVariant
    val lastIndex = maxOf(1, doc.paras.size - 1)

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            hits = emptyList()
            searched = false
            return@LaunchedEffect
        }
        delay(300)   // 입력이 멈추면 검색
        hits = withContext(Dispatchers.Default) {
            val out = ArrayList<Hit>()
            for (i in doc.paras.indices) {
                val p = doc.paras[i]
                val at = p.indexOf(q, ignoreCase = true)
                if (at < 0) continue
                val from = maxOf(0, at - 20)
                val to = minOf(p.length, at + q.length + 50)
                out += Hit(i, buildAnnotatedString {
                    if (from > 0) append("…")
                    append(p.substring(from, at))
                    withStyle(mark) { append(p.substring(at, at + q.length)) }
                    append(p.substring(at + q.length, to))
                    if (to < p.length) append("…")
                })
                if (out.size >= MAX_HITS) break
            }
            out
        }
        searched = true
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("본문에서 찾을 말") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        )
        if (searched) {
            Text(
                when {
                    hits.isEmpty() -> "찾는 내용이 없습니다."
                    hits.size >= MAX_HITS -> "처음 ${MAX_HITS}곳만 표시합니다."
                    else -> "${hits.size}곳에서 찾았습니다."
                },
                style = MaterialTheme.typography.labelMedium, color = hint,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
        LazyColumn(Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 560.dp)) {
            items(hits, key = { it.index }) { h ->
                Row(
                    Modifier.fillMaxWidth().clickable { onJump(h.index) }.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(h.snippet, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("${h.index * 100 / lastIndex}%", style = MaterialTheme.typography.labelMedium, color = hint, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

// ───────────────────────── 음성 엔진 · 목소리 선택 ─────────────────────────

private const val SAMSUNG_TTS = "com.samsung.SMT"
private val samsungBlocked = Build.VERSION.SDK_INT >= 35

private const val VOICE_SAMPLE = "안녕하세요. 이 목소리로 책을 읽어 드립니다. 오늘은 어디까지 읽으셨나요?"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceSettings(s: ReaderSettings) {
    val ctx = LocalContext.current
    val hint = MaterialTheme.colorScheme.onSurfaceVariant

    // 엔진 목록·목소리 목록을 알아내고 미리 듣기를 하기 위한 임시 연결
    var probe by remember(s.ttsEngine) { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(s.ttsEngine) {
        var mine: TextToSpeech? = null
        val listener = TextToSpeech.OnInitListener { status -> if (status == TextToSpeech.SUCCESS) probe = mine }
        mine = if (s.ttsEngine.isEmpty()) TextToSpeech(ctx.applicationContext, listener)
        else TextToSpeech(ctx.applicationContext, listener, s.ttsEngine)
        onDispose {
            runCatching { mine.stop(); mine.shutdown() }
            probe = null
        }
    }
    // 설치된 음성 엔진 (패키지명 to 이름). 삼성 TTS는 표준 목록에서 빠지는 경우가 있어 직접 조회한다.
    val engines = remember {
        runCatching {
            val pm = ctx.packageManager
            pm.queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)
                .map { it.serviceInfo.packageName to it.loadLabel(pm).toString() }
                .distinctBy { it.first }
                // Android 15부터 삼성 TTS는 삼성 앱 전용이라 골라도 다른 엔진으로 대체된다 → 목록에서 뺀다
                .filterNot { samsungBlocked && it.first == SAMSUNG_TTS }
        }.getOrDefault(emptyList())
    }
    val defaultPkg = remember {
        runCatching { Settings.Secure.getString(ctx.contentResolver, "tts_default_synth") }.getOrNull()
    }
    val defaultEngine = engines.firstOrNull { it.first == defaultPkg }?.second
    val voices = remember(probe) {
        runCatching {
            probe?.voices.orEmpty()
                .filter { it.locale.language == "ko" }
                .sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.name }))
        }.getOrDefault(emptyList())
    }

    fun preview(voiceName: String) {
        val t = probe ?: return
        runCatching {
            val v = t.voices?.firstOrNull { it.name == voiceName }
            if (v != null) t.voice = v else t.setLanguage(Locale.KOREAN)
            t.setSpeechRate(s.ttsRate)
            t.setPitch(s.ttsPitch)
            t.speak(VOICE_SAMPLE, TextToSpeech.QUEUE_FLUSH, null, "preview")
        }
    }

    Label("음성 엔진")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(s.ttsEngine.isEmpty(), {
            Store.update { copy(ttsEngine = "", ttsVoice = "") }
            TtsService.send(ctx, TtsService.ACTION_RELOAD)
        }, { Text(if (defaultEngine != null) "기기 기본 ($defaultEngine)" else "기기 기본") })
        engines.forEach { e ->
            FilterChip(s.ttsEngine == e.first, {
                Store.update { copy(ttsEngine = e.first, ttsVoice = "") }
                TtsService.send(ctx, TtsService.ACTION_RELOAD)
            }, { Text(e.second) })
        }
    }

    if (samsungBlocked && defaultPkg == SAMSUNG_TTS) {
        Text(
            "이 기기(Android 15 이상)에서는 삼성 TTS가 삼성 앱 전용이라, 기기 기본으로 두면 Google 음성으로 읽습니다.",
            style = MaterialTheme.typography.bodySmall, color = hint,
        )
    }

    Label("목소리" + if (voices.isNotEmpty()) " (한국어 ${voices.size}개)" else "")
    if (probe == null) {
        Text("음성 엔진에 연결하는 중…", style = MaterialTheme.typography.bodySmall, color = hint)
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(s.ttsVoice.isEmpty(), { Store.update { copy(ttsVoice = "") }; preview("") }, { Text("자동") })
            voices.forEachIndexed { i, v ->
                FilterChip(
                    s.ttsVoice == v.name,
                    { Store.update { copy(ttsVoice = v.name) }; preview(v.name) },
                    { Text("목소리 ${i + 1}" + if (v.isNetworkConnectionRequired) " · 온라인" else "") },
                )
            }
        }
        if (voices.isEmpty()) {
            Text("이 엔진에는 한국어 목소리가 없거나 음성 데이터가 설치되지 않았습니다.", style = MaterialTheme.typography.bodySmall, color = hint)
        } else {
            Text(
                "누르면 그 목소리로 미리 들려줍니다. '온라인' 표시는 인터넷이 있어야 나오는 목소리입니다." +
                    (voices.firstOrNull { it.name == s.ttsVoice }?.let { "\n선택: ${it.name}" } ?: ""),
                style = MaterialTheme.typography.bodySmall, color = hint,
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(onClick = { preview(s.ttsVoice) }, label = { Text("미리 듣기") })
        AssistChip(
            onClick = {
                runCatching {
                    ctx.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            },
            label = { Text("기기 TTS 설정 열기") },
        )
    }
}

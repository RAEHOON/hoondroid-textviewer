package com.hoondroid.textviewer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** 뷰어가 열려 있는 동안 하드웨어 키(볼륨키, 리모컨의 Page Up/Down)를 받아 간다 */
object ReaderKeys {
    /** (keyCode, 눌림 여부) → 처리했으면 true */
    var handler: ((Int, Boolean) -> Boolean)? = null
}

class MainActivity : ComponentActivity() {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val h = ReaderKeys.handler
        if (h != null && h(event.keyCode, event.action == KeyEvent.ACTION_DOWN)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppRoot() }
    }
}

@Composable
fun AppRoot() {
    // 읽어주기 중에 알림을 눌러 들어오면 듣던 책을 바로 연다
    var openPath by rememberSaveable {
        mutableStateOf(if (TtsBus.playing.value) TtsBus.path.value else null)
    }
    AppTheme {
        val path = openPath
        if (path == null) {
            LibraryScreen(onOpen = { openPath = it })
        } else {
            BackHandler { openPath = null }
            ReaderScreen(path = path, onBack = { openPath = null })
        }
    }
}

private fun requestAllFilesAccess(ctx: Context) {
    val pkg = Uri.parse("package:${ctx.packageName}")
    runCatching {
        ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkg))
    }.onFailure {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
    }
}

private val FILTERS = listOf("전체", "읽는 중", "안 읽음", "다 읽음", "압축파일")
/** 스토어 등록정보에 넣은 것과 같은 주소 (Google 사이트 도구에 게시) */
private const val PRIVACY_URL = "https://sites.google.com/view/hoons-textviewer-privacy"
private val SORTS = listOf("이름순", "최근 읽은 순", "파일 수정일순", "크기순", "폴더별로 묶기")
private const val SORT_BY_FOLDER = 4

/** 모든 파일이 들어 있는 가장 안쪽 폴더. 폴더 보기는 여기서 시작한다 */
private fun commonFolder(files: List<TxtFile>): String {
    var common: List<String>? = null
    var last: String? = null
    for (f in files) {
        val folder = f.folder
        if (folder == last) continue
        last = folder
        val parts = folder.split('/')
        val c = common
        if (c == null) common = parts else {
            var n = 0
            while (n < c.size && n < parts.size && c[n] == parts[n]) n++
            if (n < c.size) common = c.subList(0, n)
        }
    }
    return common?.joinToString("/") ?: ""
}

private class LeftOut(val total: Int, val reading: Int)

/** 폴더를 서재에서 빼기 전에 한 번 묻는다 (길게 누르다 실수로 빠지는 일을 막는다) */
@Composable
private fun ConfirmHide(name: String, withChildren: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("서재에서 뺄까요?") },
        text = {
            Text(
                "'$name' 폴더" + (if (withChildren) "와 그 안의 폴더" else "") + "가 서재 목록에서 빠집니다. " +
                    "파일은 지워지지 않고, ≡ 메뉴의 '서재 폴더 관리'에서 다시 넣을 수 있습니다."
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("빼기") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

/** 화면에 보여 줄 폴더 경로 */
fun prettyFolder(folder: String): String = folder.replace("/storage/emulated/0", "내장 저장공간")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(Library.hasAccess(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = Library.hasAccess(ctx) }
    val legacyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
    }

    val allFiles by Library.files.collectAsState()
    val hidden by Store.hiddenFolders.collectAsState()
    val minKb by Store.minKb.collectAsState()
    // 서재에서 뺀 폴더의 파일과, 정해 둔 크기보다 작은 txt 는 목록에서 뺀다
    val files = remember(allFiles, hidden, minKb) {
        if (hidden.isEmpty() && minKb == 0) allFiles
        else allFiles.filter { f -> f.folder !in hidden && (f.isZip || f.size >= minKb * 1024L) }
    }
    val scanning by Library.scanning.collectAsState()
    val books by Store.books.collectAsState()
    // 서재에서 빠져 안 보이는 파일 수 (그중 읽던 책 수)
    val left = remember(allFiles, files, books) {
        if (allFiles.size == files.size) LeftOut(0, 0) else {
            val seen = files.mapTo(HashSet()) { it.path }
            var reading = 0
            for (f in allFiles) if (f.path !in seen && !f.isZip && books[f.path].status() == ReadStatus.READING) reading++
            LeftOut(allFiles.size - files.size, reading)
        }
    }

    LaunchedEffect(granted) { if (granted && !Library.scannedOnce) Library.refresh(ctx) }

    var filter by rememberSaveable { mutableStateOf(0) }
    var sort by rememberSaveable { mutableStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var zipFor by remember { mutableStateOf<TxtFile?>(null) }
    val adsRemoved by Ads.removed.collectAsState()
    var removeAds by remember { mutableStateOf(false) }
    if (removeAds) RemoveAdsDialog(onDismiss = { removeAds = false })
    var folderManager by remember { mutableStateOf(false) }
    if (folderManager) FolderManagerDialog(allFiles, onDismiss = { folderManager = false })
    zipFor?.let { z -> ZipDialog(z, onDismiss = { zipFor = null }, onOpen = { p -> zipFor = null; onOpen(p) }) }

    // 폴더 보기: 지금 들어와 있는 폴더와 그 아래만 다룬다
    val folderView by Store.folderView.collectAsState()
    val savedDir by Store.lastDir.collectAsState()
    val root = remember(files) { commonFolder(files) }
    val dir = if (savedDir == root || savedDir.startsWith("$root/")) savedDir else root
    val scoped = remember(files, folderView, dir) {
        if (!folderView) files else files.filter { it.folder == dir || it.folder.startsWith("$dir/") }
    }
    // 폴더마다 보던 자리를 기억해 두었다가 돌아오면 되살린다
    val positions = remember { HashMap<String, Pair<Int, Int>>() }
    val gridState = remember(dir, folderView) {
        val p = if (folderView) positions[dir] else null
        LazyGridState(p?.first ?: 0, p?.second ?: 0)
    }
    fun goTo(target: String) {
        positions[dir] = gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
        if (target.length > dir.length) positions.remove(target)  // 안으로 들어갈 때는 맨 위부터
        Store.setLastDir(target)
    }
    val canGoUp = folderView && root.isNotEmpty() && dir != root

    val counts = remember(scoped, books) {
        val c = IntArray(5)
        c[0] = scoped.size
        for (f in scoped) if (f.isZip) c[4]++ else when (books[f.path].status()) {
            ReadStatus.READING -> c[1]++
            ReadStatus.UNREAD -> c[2]++
            ReadStatus.FINISHED -> c[3]++
        }
        c
    }
    val visible = remember(scoped, books, filter, sort, query) {
        var list = scoped.asSequence()
        if (query.isNotBlank()) list = list.filter { it.name.contains(query.trim(), ignoreCase = true) }
        list = when (filter) {
            1 -> list.filter { !it.isZip && books[it.path].status() == ReadStatus.READING }
            2 -> list.filter { !it.isZip && books[it.path].status() == ReadStatus.UNREAD }
            3 -> list.filter { !it.isZip && books[it.path].status() == ReadStatus.FINISHED }
            4 -> list.filter { it.isZip }
            else -> list
        }
        when (sort) {
            1 -> list.sortedByDescending { books[it.path]?.lastOpened ?: 0L }
            2 -> list.sortedByDescending { it.modified }
            3 -> list.sortedByDescending { it.size }
            SORT_BY_FOLDER -> list.sortedWith(compareBy({ it.folder.lowercase() }, { it.name.lowercase() }))
            else -> list.sortedBy { it.name.lowercase() }
        }.toList()
    }

    // 검색 중에는 폴더를 가리지 않고 아래 파일을 모두 한 목록으로 보여 준다
    val flat = !folderView || query.isNotBlank()
    val subfolders = remember(visible, dir, flat) {
        if (flat) emptyList() else {
            val m = HashMap<String, Int>()
            for (f in visible) if (f.folder.length > dir.length) {
                val name = f.folder.substring(dir.length + 1).substringBefore('/')
                m[name] = (m[name] ?: 0) + 1
            }
            m.entries.map { it.key to it.value }.sortedBy { it.first.lowercase() }
        }
    }
    val shown = remember(visible, dir, flat) { if (flat) visible else visible.filter { it.folder == dir } }

    BackHandler(enabled = canGoUp) { goTo(dir.substringBeforeLast('/')) }
    BackHandler(enabled = searching) { searching = false; query = "" }

    // 처음 검색이 끝났을 때 폴더가 여러 개면, 서재에 넣을 폴더를 한 번 고르게 한다
    LaunchedEffect(scanning, allFiles) {
        if (!scanning && Library.scannedOnce && !Store.folderIntroShown) {
            Store.markFolderIntroShown()
            if (allFiles.distinctBy { it.folder }.size > 1) folderManager = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searching) {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("파일 이름 검색") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else Text(
                        "출처모를당신의그텍스트파일내가읽어줄게요텍스트뷰어",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                        Icon(if (searching) Icons.Filled.Close else Icons.Filled.Search, "검색")
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, "정렬")
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SORTS.forEachIndexed { i, label ->
                                DropdownMenuItem(
                                    text = { Text(if (i == sort) "✓ $label" else label) },
                                    onClick = { sort = i; sortMenu = false },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("서재 폴더 관리") },
                                onClick = { folderManager = true; sortMenu = false },
                            )
                            DropdownMenuItem(
                                text = { Text(if (adsRemoved) "광고 제거됨" else "광고 제거") },
                                onClick = { removeAds = true; sortMenu = false },
                            )
                            DropdownMenuItem(
                                text = { Text("개인정보처리방침") },
                                onClick = {
                                    sortMenu = false
                                    // 브라우저가 없는 기기에서도 앱이 죽지 않게 한다
                                    runCatching {
                                        ctx.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                },
                            )
                        }
                    }
                    IconButton(onClick = { if (granted) Library.refresh(ctx) }, enabled = !scanning) {
                        Icon(Icons.Filled.Refresh, "다시 검색")
                    }
                },
            )
        },
        bottomBar = { AdBanner() },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (!granted) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "기기에 있는 모든 txt 파일을 찾으려면\n'모든 파일에 대한 접근' 권한이 필요합니다.",
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = {
                        if (Build.VERSION.SDK_INT >= 30) requestAllFilesAccess(ctx)
                        else legacyPermission.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }) { Text("권한 허용하기") }
                }
                return@Column
            }

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FILTERS.forEachIndexed { i, label ->
                    FilterChip(
                        selected = filter == i,
                        onClick = { filter = i },
                        label = { Text("$label ${counts[i]}") },
                    )
                }
            }
            if (scanning) LinearProgressIndicator(Modifier.fillMaxWidth(), trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)

            if (files.isNotEmpty()) Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (folderView) {
                    IconButton(onClick = { goTo(dir.substringBeforeLast('/')) }, enabled = canGoUp) {
                        Icon(Icons.Filled.ArrowUpward, "위 폴더로")
                    }
                    Text(
                        prettyFolder(dir),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.StartEllipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else Text(
                    "모든 폴더의 파일",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                )
                TextButton(onClick = { Store.setFolderView(!folderView) }) {
                    Text(if (folderView) "전체 목록" else "폴더로 보기")
                }
            }

            // 뺀 폴더나 크기 기준 때문에 안 보이는 파일이 있으면 숨기지 않고 알려 준다
            if (left.total > 0 && files.isNotEmpty()) Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "서재에서 빠진 파일 ${left.total}개" +
                        (if (left.reading > 0) " (읽던 책 ${left.reading}권 포함)" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (left.reading > 0) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { folderManager = true }) { Text("다시 넣기") }
            }

            if (shown.isEmpty() && subfolders.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (scanning) CircularProgressIndicator()
                    else Text(
                        when {
                            allFiles.isEmpty() -> "txt·zip 파일을 찾지 못했습니다."
                            files.isEmpty() -> "서재에 보여 줄 파일이 없습니다.\n≡ 메뉴의 '서재 폴더 관리'에서 폴더를 켜 주세요."
                            else -> "해당하는 파일이 없습니다."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                // 폰에서는 한 줄, 태블릿에서는 여러 줄로 자동 배치
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 300.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(subfolders, key = { "dir:" + it.first }) { (name, count) ->
                        val path = "$dir/$name"
                        FolderCard(
                            name, count,
                            onOpen = { goTo(path) },
                            onHide = {
                                Store.hideFolders(
                                    scoped.asSequence().map { it.folder }
                                        .filter { it == path || it.startsWith("$path/") }.toSet()
                                )
                            },
                        )
                    }
                    if (flat && sort == SORT_BY_FOLDER) {
                        // 폴더 이름을 제목 줄로 두고 그 아래에 파일을 묶는다
                        var last: String? = null
                        for (f in shown) {
                            if (f.folder != last) {
                                last = f.folder
                                val folder = f.folder
                                item(key = "folder:$folder", span = { GridItemSpan(maxLineSpan) }) {
                                    Text(
                                        prettyFolder(folder),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                                    )
                                }
                            }
                            item(key = f.path) {
                                FileCard(f, books[f.path], onOpen = { if (f.isZip) zipFor = f else onOpen(f.path) })
                            }
                        }
                    } else items(shown, key = { it.path }) { f ->
                        FileCard(
                            f, books[f.path], showFolder = flat,
                            onOpen = { if (f.isZip) zipFor = f else onOpen(f.path) },
                        )
                    }
                }
            }
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileCard(f: TxtFile, state: BookState?, showFolder: Boolean = true, onOpen: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var confirmHide by remember { mutableStateOf(false) }
    if (confirmHide) ConfirmHide(
        f.folder.substringAfterLast('/'), withChildren = false,
        onConfirm = { Store.hideFolder(f.folder); confirmHide = false },
        onDismiss = { confirmHide = false },
    )
    val status = state.status()
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onOpen, onLongClick = { menu = true }),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    f.name.removeSuffix(".txt").removeSuffix(".TXT"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (status == ReadStatus.UNREAD && !f.isZip) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (status == ReadStatus.FINISHED) scheme.onSurfaceVariant else scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (f.isZip) "압축파일" else when (status) {
                        ReadStatus.UNREAD -> "안 읽음"
                        ReadStatus.READING -> "${(state!!.progress * 100).toInt()}%"
                        ReadStatus.FINISHED -> "다 읽음"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = when (status) {
                        ReadStatus.READING -> scheme.primary
                        ReadStatus.UNREAD -> scheme.tertiary
                        ReadStatus.FINISHED -> scheme.onSurfaceVariant
                    },
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (showFolder) prettyFolder(f.folder) + " · " + formatSize(f.size) else formatSize(f.size),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (status == ReadStatus.READING) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { state!!.progress },
                    modifier = Modifier.fillMaxWidth(),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (status != ReadStatus.UNREAD && !f.isZip) DropdownMenuItem(
                    text = { Text("안 읽음으로 되돌리기 (처음부터)") },
                    onClick = { Store.markUnread(f.path); menu = false },
                )
                if (status != ReadStatus.FINISHED && !f.isZip) DropdownMenuItem(
                    text = { Text("다 읽음으로 표시") },
                    onClick = { Store.markFinished(f.path); menu = false },
                )
                DropdownMenuItem(
                    text = { Text("이 폴더를 서재에서 빼기 (${f.folder.substringAfterLast('/')})") },
                    onClick = { confirmHide = true; menu = false },
                )
            }
        }
    }
}

/** 폴더 보기의 폴더 한 줄. 누르면 그 폴더 안으로 들어간다 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderCard(name: String, count: Int, onOpen: () -> Unit, onHide: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var confirmHide by remember { mutableStateOf(false) }
    if (confirmHide) ConfirmHide(
        name, withChildren = true,
        onConfirm = { onHide(); confirmHide = false },
        onDismiss = { confirmHide = false },
    )
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onOpen, onLongClick = { menu = true }),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Folder, null, tint = FolderYellow)
            Spacer(Modifier.width(12.dp))
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text("${count}개", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = scheme.onSurfaceVariant)
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("이 폴더를 서재에서 빼기 (하위 폴더 포함)") },
                    onClick = { confirmHide = true; menu = false },
                )
            }
        }
    }
}

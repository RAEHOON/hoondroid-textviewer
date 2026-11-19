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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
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
private val SORTS = listOf("이름순", "최근 읽은 순", "파일 수정일순", "크기순")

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
    // 숨긴 폴더(와 그 하위 폴더)의 파일은 목록에서 뺀다
    val files = remember(allFiles, hidden) {
        if (hidden.isEmpty()) allFiles
        else allFiles.filter { f -> hidden.none { f.folder == it || f.folder.startsWith("$it/") } }
    }
    val scanning by Library.scanning.collectAsState()
    val books by Store.books.collectAsState()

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
    zipFor?.let { z -> ZipDialog(z, onDismiss = { zipFor = null }, onOpen = { p -> zipFor = null; onOpen(p) }) }

    val counts = remember(files, books) {
        val c = IntArray(5)
        c[0] = files.size
        for (f in files) if (f.isZip) c[4]++ else when (books[f.path].status()) {
            ReadStatus.READING -> c[1]++
            ReadStatus.UNREAD -> c[2]++
            ReadStatus.FINISHED -> c[3]++
        }
        c
    }
    val visible = remember(files, books, filter, sort, query) {
        var list = files.asSequence()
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
            else -> list.sortedBy { it.name.lowercase() }
        }.toList()
    }

    BackHandler(enabled = searching) { searching = false; query = "" }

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
                            if (hidden.isNotEmpty()) DropdownMenuItem(
                                text = { Text("숨긴 폴더 ${hidden.size}개 다시 보이기") },
                                onClick = { Store.unhideAll(); sortMenu = false },
                            )
                            HorizontalDivider()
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
            if (scanning) LinearProgressIndicator(Modifier.fillMaxWidth())

            if (visible.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (scanning) CircularProgressIndicator()
                    else Text(
                        if (files.isEmpty()) "txt·zip 파일을 찾지 못했습니다." else "해당하는 파일이 없습니다.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                // 폰에서는 한 줄, 태블릿에서는 여러 줄로 자동 배치
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 300.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(visible, key = { it.path }) { f ->
                        FileCard(f, books[f.path], onOpen = { if (f.isZip) zipFor = f else onOpen(f.path) })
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
private fun FileCard(f: TxtFile, state: BookState?, onOpen: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val status = state.status()
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surfaceContainer,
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
                f.folder.replace("/storage/emulated/0", "내장 저장공간") + " · " + formatSize(f.size),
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
                    text = { Text("이 폴더 숨기기 (${f.folder.substringAfterLast('/')})") },
                    onClick = { Store.hideFolder(f.folder); menu = false },
                )
            }
        }
    }
}

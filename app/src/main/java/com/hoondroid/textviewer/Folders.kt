package com.hoondroid.textviewer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private class FolderRow(val path: String, val txt: Int, val zip: Int)

/** 작은 txt 를 감추는 기준 (KB). 0 은 감추지 않음 */
private val MIN_SIZES = listOf(0, 5, 20, 100)

/**
 * 서재 폴더 관리: 검색된 폴더를 모두 보여 주고, 서재에 넣을 폴더만 켜 두게 한다.
 * 검색은 계속 기기 전체에서 하고, 여기서는 보여 줄지만 정한다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderManagerDialog(allFiles: List<TxtFile>, onDismiss: () -> Unit) {
    val hidden by Store.hiddenFolders.collectAsState()
    val minKb by Store.minKb.collectAsState()
    val autoInclude by Store.autoInclude.collectAsState()
    val folders = remember(allFiles) {
        allFiles.groupBy { it.folder }
            .map { (path, list) -> FolderRow(path, list.count { !it.isZip }, list.count { it.isZip }) }
            .sortedBy { it.path.lowercase() }
    }
    val included = folders.count { it.path !in hidden }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("서재 폴더 관리") },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "닫기") } },
                    actions = { TextButton(onClick = onDismiss) { Text("완료") } },
                )
            },
        ) { pad ->
            LazyColumn(Modifier.fillMaxSize().padding(pad)) {
                item(key = "#head") {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            "txt·zip 파일이 있는 폴더입니다. 서재에 보여 줄 폴더만 켜 두세요. " +
                                "끈 폴더의 파일은 지워지지 않고 목록에서만 빠집니다.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "폴더 ${folders.size}개 중 ${included}개 켜짐",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { Store.unhideAll() }) { Text("모두 켜기") }
                            TextButton(onClick = { Store.hideFolders(folders.map { it.path }) }) { Text("모두 끄기") }
                        }
                    }
                    HorizontalDivider()
                }
                items(folders, key = { it.path }) { f ->
                    val on = f.path !in hidden
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { if (on) Store.hideFolder(f.path) else Store.showFolder(f.path) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                f.path.substringAfterLast('/').ifEmpty { prettyFolder(f.path) },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (on) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                prettyFolder(f.path),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.StartEllipsis,
                            )
                            Text(
                                listOfNotNull(
                                    if (f.txt > 0) "txt ${f.txt}개" else null,
                                    if (f.zip > 0) "zip ${f.zip}개" else null,
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = on,
                            onCheckedChange = { if (it) Store.showFolder(f.path) else Store.hideFolder(f.path) },
                        )
                    }
                }
                item(key = "#options") {
                    HorizontalDivider()
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("새로 생긴 폴더 자동으로 넣기", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "끄면 다음 검색부터 새로 발견된 폴더는 꺼진 채로 추가됩니다.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(checked = autoInclude, onCheckedChange = { Store.setAutoInclude(it) })
                        }
                        Spacer(Modifier.padding(top = 16.dp))
                        Text("작은 txt 파일 감추기", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "메모나 기록 파일처럼 작은 txt 를 서재에서 뺍니다. zip 은 그대로 보입니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (kb in MIN_SIZES) FilterChip(
                                selected = minKb == kb,
                                onClick = { Store.setMinKb(kb) },
                                label = { Text(if (kb == 0) "감추지 않음" else "${kb}KB 미만") },
                            )
                        }
                    }
                }
            }
        }
    }
}

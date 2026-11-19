package com.hoondroid.textviewer

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** zip 압축파일 안을 들여다보고 txt 파일을 꺼낸다. */
object Archive {
    class Entry(val name: String, val size: Long) {
        val isText: Boolean get() = name.endsWith(".txt", ignoreCase = true)
        val shortName: String get() = name.substringAfterLast('/')
    }

    /** [files] = 꺼낸(또는 이미 있던) txt 파일, [existed] = 이미 있어서 건너뛴 개수 */
    class Result(val files: List<File>, val existed: Int, val folder: File)

    class Failure(message: String) : Exception(message)

    /** 한 파일이 이보다 크면 꺼내지 않는다 (잘못된 압축파일로 저장공간이 가득 차는 것을 막는다) */
    private const val MAX_ENTRY = 500L * 1024 * 1024

    // 예전 한글 Windows 에서 만든 zip 은 파일 이름이 CP949 로 들어 있다
    private val NAME_CHARSETS = listOf("UTF-8", "x-windows-949")

    private fun <T> open(file: File, block: (ZipFile, List<ZipEntry>) -> T): T {
        var last: Exception? = null
        for (cs in NAME_CHARSETS) {
            val zip: ZipFile
            val entries: List<ZipEntry>
            try {
                zip = ZipFile(file, Charset.forName(cs))
            } catch (e: Exception) {
                last = e
                continue
            }
            try {
                entries = zip.entries().toList()       // 이름을 못 읽으면 여기서 예외가 난다
            } catch (e: Exception) {
                last = e
                runCatching { zip.close() }
                continue
            }
            return zip.use { block(it, entries) }
        }
        throw Failure("압축파일을 열지 못했습니다. 파일이 깨졌거나 zip 형식이 아닙니다." + (last?.message?.let { "\n($it)" } ?: ""))
    }

    fun list(file: File): List<Entry> = open(file) { _, entries ->
        entries.filter { !it.isDirectory }.map { Entry(it.name, it.size) }.sortedBy { it.name.lowercase() }
    }

    /** txt 파일을 압축파일 옆의 같은 이름 폴더에 꺼낸다. [only] 가 있으면 그 항목만. */
    fun extract(file: File, only: String? = null): Result = open(file) { zip, entries ->
        val folder = File(file.parentFile, file.name.substringBeforeLast('.').trim().ifEmpty { "압축풀기" })
        val root = folder.canonicalPath + File.separator
        val out = ArrayList<File>()
        var existed = 0
        for (e in entries) {
            if (e.isDirectory || !e.name.endsWith(".txt", ignoreCase = true)) continue
            if (only != null && e.name != only) continue
            val target = File(folder, e.name).canonicalFile
            // 압축파일 안의 이름이 "../" 등으로 폴더 밖을 가리키면 무시한다
            if (!target.path.startsWith(root)) continue
            if (e.size > MAX_ENTRY) throw Failure("'${target.name}' 파일이 너무 커서 꺼내지 않았습니다.")
            if (target.exists() && target.length() == e.size) {
                existed++
                out += target
                continue
            }
            target.parentFile?.mkdirs()
            val tmp = File(target.path + ".part")
            try {
                zip.getInputStream(e).use { input ->
                    tmp.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > MAX_ENTRY) throw Failure("'${target.name}' 파일이 너무 커서 꺼내지 않았습니다.")
                            output.write(buf, 0, n)
                        }
                    }
                }
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) throw Failure("'${target.name}' 파일을 저장하지 못했습니다.")
            } catch (ex: Failure) {
                tmp.delete()
                throw ex
            } catch (ex: Exception) {
                tmp.delete()
                throw Failure("'${target.name}' 파일을 꺼내지 못했습니다. 암호가 걸린 압축파일은 풀 수 없습니다.")
            }
            out += target
        }
        Result(out, existed, folder)
    }
}

private fun sizeText(bytes: Long): String = when {
    bytes < 0 -> ""
    bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}

/** 압축파일 안의 파일 목록을 보여 주고 txt 를 꺼낸다. [onOpen] = 꺼낸 txt 를 바로 열기 */
@Composable
fun ZipDialog(zip: TxtFile, onDismiss: () -> Unit, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    var entries by remember { mutableStateOf<List<Archive.Entry>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(zip.path) {
        try {
            entries = withContext(Dispatchers.IO) { Archive.list(File(zip.path)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "압축파일을 열지 못했습니다."
        }
    }

    fun extract(only: Archive.Entry?) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val r = withContext(Dispatchers.IO) { Archive.extract(File(zip.path), only?.name) }
                Library.refresh(ctx)
                if (only != null) {
                    r.files.firstOrNull()?.let { onOpen(it.absolutePath) }
                } else {
                    val fresh = r.files.size - r.existed
                    val msg = buildString {
                        append("txt ${fresh}개를 '${r.folder.name}' 폴더에 꺼냈습니다.")
                        if (r.existed > 0) append(" (이미 있던 ${r.existed}개는 그대로 둠)")
                    }
                    Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                    onDismiss()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "꺼내지 못했습니다."
            } finally {
                busy = false
            }
        }
    }

    val list = entries
    val textCount = list?.count { it.isText } ?: 0
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(zip.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                when {
                    error != null -> Text(error!!, color = scheme.error)
                    list == null -> CircularProgressIndicator()
                    else -> {
                        Text(
                            "파일 ${list.size}개 · txt ${textCount}개" +
                                if (textCount > 0) "\ntxt 를 누르면 꺼내서 바로 엽니다." else "\n꺼낼 수 있는 txt 파일이 없습니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.padding(top = 8.dp))
                        HorizontalDivider()
                        LazyColumn(Modifier.heightIn(max = 360.dp)) {
                            items(list) { e ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = e.isText && !busy) { extract(e) }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            e.shortName,
                                            color = if (e.isText) scheme.onSurface else scheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val dir = e.name.substringBeforeLast('/', "")
                                        if (dir.isNotEmpty()) Text(
                                            dir,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        sizeText(e.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
                if (busy) Text("꺼내는 중…", style = MaterialTheme.typography.bodySmall, color = scheme.primary)
            }
        },
        confirmButton = {
            if (error == null && textCount > 0) TextButton(onClick = { extract(null) }, enabled = !busy) {
                Text("txt ${textCount}개 모두 꺼내기")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("닫기") } },
    )
}

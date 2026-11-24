package com.hoondroid.textviewer

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Library.init(this)
        Ads.init(this)
        Billing.init(this)
    }
}

// ───────────────────────── 설정 / 읽기 상태 저장 ─────────────────────────

data class ReaderSettings(
    // 화면
    val fontId: String = "sans",          // sans | serif | mono | file:<파일명>
    val fontSize: Float = 18f,
    val lineHeight: Float = 1.6f,
    val margin: Float = 20f,
    val paraSpacing: Float = 4f,          // 문단 사이 간격(dp)
    val bold: Boolean = false,
    val justify: Boolean = false,         // 양쪽 정렬
    val indent: Boolean = false,          // 문단 첫 줄 들여쓰기
    val charWrap: Boolean = false,        // 글자 단위 줄바꿈 (한글을 단어 중간에서도 끊음)
    val textColor: Int = 0xFF222222.toInt(),
    val bgColor: Int = 0xFFFFFFFF.toInt(),
    val autoTheme: Boolean = true,        // 휴대폰 다크 모드를 따라 밤 색상으로 자동 전환
    val nightTextColor: Int = 0xFFBDBDBD.toInt(),
    val nightBgColor: Int = 0xFF121212.toInt(),
    val brightness: Float = -1f,          // -1 = 휴대폰 밝기를 그대로 따름
    // 넘김·조작
    val pageMode: Boolean = false,        // false = 세로 스크롤, true = 페이지 단위
    val pageAnim: Int = 1,                // 0 없음, 1 밀기, 2 덮기, 3 흐려짐, 4 위로 밀기
    val twoColumn: Boolean = true,        // 태블릿·펼친 화면처럼 넓으면 두 쪽을 나란히
    val tapLayout: Int = 0,               // 0 좌:이전/우:다음, 1 좌:다음/우:이전, 2 양쪽 다음, 3 위:이전/아래:다음
    val volumeKeys: Boolean = true,
    val edgeBrightness: Boolean = true,   // 왼쪽 가장자리를 위아래로 쓸어 밝기 조절
    val autoScrollSpeed: Float = 30f,     // dp/초
    val orientation: Int = 0,             // 0 자동, 1 세로 고정, 2 가로 고정
    val fullscreen: Boolean = false,      // 상태바·내비게이션바 숨기기
    val statusBar: Boolean = true,        // 하단 정보줄 (챕터·진행률·시계·배터리)
    val keepScreenOn: Boolean = true,
    // 읽어주기
    val ttsRate: Float = 1f,
    val ttsPitch: Float = 1f,
    val ttsSkipSymbols: Boolean = true,   // 장식 기호는 읽지 않음
    val ttsEngine: String = "",           // 음성 엔진 패키지명 (빈 값 = 기기 기본 엔진)
    val ttsVoice: String = "",            // 목소리 이름 (빈 값 = 엔진의 기본 한국어 목소리)
    // 텍스트
    val joinLines: Boolean = false,       // 강제 줄바꿈 이어 붙이기
)

private fun ReaderSettings.toJson(): JSONObject = JSONObject()
    .put("fontId", fontId).put("fontSize", fontSize.toDouble()).put("lineHeight", lineHeight.toDouble())
    .put("margin", margin.toDouble()).put("paraSpacing", paraSpacing.toDouble()).put("bold", bold)
    .put("justify", justify).put("indent", indent).put("charWrap", charWrap)
    .put("textColor", textColor).put("bgColor", bgColor).put("brightness", brightness.toDouble())
    .put("pageMode", pageMode).put("pageAnim", pageAnim).put("tapLayout", tapLayout)
    .put("volumeKeys", volumeKeys).put("edgeBrightness", edgeBrightness)
    .put("autoScrollSpeed", autoScrollSpeed.toDouble()).put("orientation", orientation)
    .put("fullscreen", fullscreen).put("statusBar", statusBar).put("keepScreenOn", keepScreenOn)
    .put("ttsRate", ttsRate.toDouble()).put("ttsPitch", ttsPitch.toDouble()).put("ttsSkipSymbols", ttsSkipSymbols)
    .put("joinLines", joinLines).put("twoColumn", twoColumn)
    .put("ttsEngine", ttsEngine).put("ttsVoice", ttsVoice)
    .put("autoTheme", autoTheme).put("nightTextColor", nightTextColor).put("nightBgColor", nightBgColor)

private fun settingsFrom(o: JSONObject): ReaderSettings {
    val d = ReaderSettings()
    fun f(key: String, def: Float) = o.optDouble(key, def.toDouble()).toFloat()
    return ReaderSettings(
        fontId = o.optString("fontId", d.fontId),
        fontSize = f("fontSize", d.fontSize),
        lineHeight = f("lineHeight", d.lineHeight),
        margin = f("margin", d.margin),
        paraSpacing = f("paraSpacing", d.paraSpacing),
        bold = o.optBoolean("bold", d.bold),
        justify = o.optBoolean("justify", d.justify),
        indent = o.optBoolean("indent", d.indent),
        charWrap = o.optBoolean("charWrap", d.charWrap),
        textColor = o.optInt("textColor", d.textColor),
        bgColor = o.optInt("bgColor", d.bgColor),
        brightness = f("brightness", d.brightness),
        pageMode = o.optBoolean("pageMode", d.pageMode),
        pageAnim = o.optInt("pageAnim", d.pageAnim),
        tapLayout = o.optInt("tapLayout", d.tapLayout),
        volumeKeys = o.optBoolean("volumeKeys", d.volumeKeys),
        edgeBrightness = o.optBoolean("edgeBrightness", d.edgeBrightness),
        autoScrollSpeed = f("autoScrollSpeed", d.autoScrollSpeed),
        orientation = o.optInt("orientation", d.orientation),
        fullscreen = o.optBoolean("fullscreen", d.fullscreen),
        statusBar = o.optBoolean("statusBar", d.statusBar),
        keepScreenOn = o.optBoolean("keepScreenOn", d.keepScreenOn),
        ttsRate = f("ttsRate", d.ttsRate),
        ttsPitch = f("ttsPitch", d.ttsPitch),
        ttsSkipSymbols = o.optBoolean("ttsSkipSymbols", d.ttsSkipSymbols),
        joinLines = o.optBoolean("joinLines", d.joinLines),
        twoColumn = o.optBoolean("twoColumn", d.twoColumn),
        ttsEngine = o.optString("ttsEngine", d.ttsEngine).let { if (it == "azure") "" else it },
        ttsVoice = o.optString("ttsVoice", d.ttsVoice),
        autoTheme = o.optBoolean("autoTheme", d.autoTheme),
        nightTextColor = o.optInt("nightTextColor", d.nightTextColor),
        nightBgColor = o.optInt("nightBgColor", d.nightBgColor),
    )
}

data class Bookmark(val index: Int, val text: String, val time: Long)

data class BookState(
    val index: Int = 0,        // 마지막으로 보던 문단
    val total: Int = 0,        // 전체 문단 수
    val lastOpened: Long = 0,  // 마지막으로 연 시각
    val finished: Boolean = false,
) {
    val progress: Float
        get() = when {
            finished -> 1f
            total <= 1 -> 0f
            else -> (index.toFloat() / (total - 1)).coerceIn(0f, 1f)
        }
}

enum class ReadStatus { UNREAD, READING, FINISHED }

fun BookState?.status(): ReadStatus = when {
    this == null -> ReadStatus.UNREAD
    finished -> ReadStatus.FINISHED
    lastOpened > 0 -> ReadStatus.READING
    else -> ReadStatus.UNREAD
}

object Store {
    private lateinit var prefs: SharedPreferences
    val settings = MutableStateFlow(ReaderSettings())
    val books = MutableStateFlow<Map<String, BookState>>(emptyMap())
    val bookmarks = MutableStateFlow<Map<String, List<Bookmark>>>(emptyMap())
    /** 파일별로 직접 지정한 인코딩 (없으면 자동 판별) */
    val encodings = MutableStateFlow<Map<String, String>>(emptyMap())
    /** 서재에서 뺀 폴더 (그 폴더 바로 안의 파일만 해당, 하위 폴더는 따로 정한다) */
    val hiddenFolders = MutableStateFlow<Set<String>>(emptySet())
    /** 이 크기(KB)보다 작은 txt 는 서재에서 감춘다. 0 이면 감추지 않는다 */
    val minKb = MutableStateFlow(0)
    /** 새로 발견된 폴더를 자동으로 서재에 넣을지 */
    val autoInclude = MutableStateFlow(true)
    /** 처음 검색이 끝난 뒤 '서재 폴더 관리'를 한 번 보여 줬는지 */
    var folderIntroShown = false
        private set
    /** 서재를 폴더를 따라 들어가며 볼지 (끄면 모든 파일을 한 목록으로) */
    val folderView = MutableStateFlow(true)
    /** 폴더 보기에서 마지막으로 보던 폴더 */
    val lastDir = MutableStateFlow("")

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences("store", Context.MODE_PRIVATE)
        runCatching { settings.value = settingsFrom(JSONObject(prefs.getString("settings", "{}")!!)) }
        runCatching {
            val o = JSONObject(prefs.getString("books", "{}")!!)
            val map = HashMap<String, BookState>()
            for (path in o.keys()) {
                val b = o.getJSONObject(path)
                map[path] = BookState(b.optInt("i"), b.optInt("n"), b.optLong("t"), b.optBoolean("f"))
            }
            books.value = map
        }
        runCatching {
            val o = JSONObject(prefs.getString("bookmarks", "{}")!!)
            val map = HashMap<String, List<Bookmark>>()
            for (path in o.keys()) {
                val arr = o.getJSONArray(path)
                map[path] = List(arr.length()) {
                    val b = arr.getJSONObject(it)
                    Bookmark(b.optInt("i"), b.optString("s"), b.optLong("t"))
                }
            }
            bookmarks.value = map
        }
        runCatching {
            val o = JSONObject(prefs.getString("encodings", "{}")!!)
            val map = HashMap<String, String>()
            for (path in o.keys()) map[path] = o.getString(path)
            encodings.value = map
        }
        runCatching {
            val arr = JSONArray(prefs.getString("hidden", "[]")!!)
            hiddenFolders.value = List(arr.length()) { arr.getString(it) }.toSet()
        }
        minKb.value = prefs.getInt("minKb", 0)
        autoInclude.value = prefs.getBoolean("autoInclude", true)
        folderIntroShown = prefs.getBoolean("folderIntro", false)
        folderView.value = prefs.getBoolean("folderView", true)
        lastDir.value = prefs.getString("lastDir", "") ?: ""
    }

    /** 지금까지 검색에서 한 번이라도 나온 폴더 */
    fun knownFolders(): Set<String> = prefs.getStringSet("knownFolders", emptySet())!!.toSet()

    fun rememberFolders(all: Set<String>) {
        prefs.edit().putStringSet("knownFolders", all).apply()
    }

    fun setFolderView(on: Boolean) {
        folderView.value = on
        prefs.edit().putBoolean("folderView", on).apply()
    }

    fun setLastDir(dir: String) {
        lastDir.value = dir
        prefs.edit().putString("lastDir", dir).apply()
    }

    fun update(f: ReaderSettings.() -> ReaderSettings) {
        val s = settings.value.f()
        settings.value = s
        prefs.edit().putString("settings", s.toJson().toString()).apply()
    }

    /** 현재 읽는 위치를 저장한다. 끝까지 읽었으면 '다 읽음'으로 남는다. */
    fun setPosition(path: String, index: Int, total: Int, atEnd: Boolean) {
        val old = books.value[path]
        val now = System.currentTimeMillis()
        val finished = (old?.finished ?: false) || atEnd
        if (old != null && old.index == index && old.total == total &&
            old.finished == finished && now - old.lastOpened < 60_000
        ) return
        put(path, BookState(index, total, now, finished))
    }

    fun markUnread(path: String) {
        books.value = books.value - path
        save()
    }

    fun markFinished(path: String) {
        val old = books.value[path] ?: BookState()
        put(path, old.copy(finished = true, lastOpened = System.currentTimeMillis()))
    }

    /** 해당 문단에 책갈피가 있으면 지우고, 없으면 추가한다 */
    fun toggleBookmark(path: String, index: Int, text: String) {
        val list = bookmarks.value[path] ?: emptyList()
        val next = if (list.any { it.index == index }) list.filter { it.index != index }
        else (list + Bookmark(index, text.take(80), System.currentTimeMillis())).sortedBy { it.index }
        bookmarks.value = if (next.isEmpty()) bookmarks.value - path else bookmarks.value + (path to next)
        val o = JSONObject()
        for ((p, marks) in bookmarks.value) {
            val arr = JSONArray()
            for (b in marks) arr.put(JSONObject().put("i", b.index).put("s", b.text).put("t", b.time))
            o.put(p, arr)
        }
        prefs.edit().putString("bookmarks", o.toString()).apply()
    }

    /** [charset] 이 null 이면 자동 판별로 되돌린다 */
    fun setEncoding(path: String, charset: String?) {
        encodings.value = if (charset == null) encodings.value - path else encodings.value + (path to charset)
        val o = JSONObject()
        for ((p, c) in encodings.value) o.put(p, c)
        prefs.edit().putString("encodings", o.toString()).apply()
    }

    fun hideFolder(folder: String) = setHidden(hiddenFolders.value + folder)
    fun showFolder(folder: String) = setHidden(hiddenFolders.value - folder)
    fun hideFolders(folders: Collection<String>) = setHidden(hiddenFolders.value + folders)
    fun unhideAll() = setHidden(emptySet())

    fun setMinKb(kb: Int) {
        minKb.value = kb
        prefs.edit().putInt("minKb", kb).apply()
    }

    fun setAutoInclude(on: Boolean) {
        autoInclude.value = on
        prefs.edit().putBoolean("autoInclude", on).apply()
    }

    fun markFolderIntroShown() {
        folderIntroShown = true
        prefs.edit().putBoolean("folderIntro", true).apply()
    }

    private fun setHidden(set: Set<String>) {
        hiddenFolders.value = set
        prefs.edit().putString("hidden", JSONArray(set.toList()).toString()).apply()
    }

    private fun put(path: String, state: BookState) {
        books.value = books.value + (path to state)
        save()
    }

    private fun save() {
        val o = JSONObject()
        for ((path, b) in books.value) {
            o.put(path, JSONObject().put("i", b.index).put("n", b.total).put("t", b.lastOpened).put("f", b.finished))
        }
        prefs.edit().putString("books", o.toString()).apply()
    }
}

// ───────────────────────── 기기 내 txt 파일 검색 ─────────────────────────

data class TxtFile(val path: String, val name: String, val size: Long, val modified: Long) {
    val folder: String get() = path.substringBeforeLast('/', "")
    /** zip 압축파일 (누르면 안의 파일 목록을 보여 준다) */
    val isZip: Boolean get() = name.endsWith(".zip", ignoreCase = true)
}

object Library {
    val files = MutableStateFlow<List<TxtFile>>(emptyList())
    val scanning = MutableStateFlow(false)
    var scannedOnce = false
        private set

    private lateinit var cache: File
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun init(ctx: Context) {
        cache = File(ctx.filesDir, "library.json")
        runCatching {
            if (!cache.exists()) return
            val arr = JSONArray(cache.readText())
            files.value = List(arr.length()) {
                val o = arr.getJSONObject(it)
                TxtFile(o.getString("p"), o.getString("n"), o.getLong("s"), o.getLong("m"))
            }
        }
    }

    fun hasAccess(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else ctx.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    /** 내장 저장공간 + SD카드 등 모든 저장소의 최상위 폴더 */
    private fun roots(ctx: Context): List<File> {
        val out = LinkedHashSet<String>()
        out += Environment.getExternalStorageDirectory().absolutePath
        for (dir in ctx.getExternalFilesDirs(null)) {
            val p = dir?.absolutePath ?: continue
            val i = p.indexOf("/Android/")
            if (i > 0) out += p.substring(0, i)
        }
        return out.map(::File)
    }

    fun refresh(ctx: Context) {
        if (scanning.value) return
        scanning.value = true
        val app = ctx.applicationContext
        scope.launch {
            try {
                val found = ArrayList<TxtFile>()
                val seen = HashSet<String>()
                for (root in roots(app)) {
                    val stack = ArrayDeque<File>()
                    stack.addLast(root)
                    while (stack.isNotEmpty()) {
                        val dir = stack.removeLast()
                        val children = dir.listFiles() ?: continue
                        for (f in children) {
                            val name = f.name
                            if (name.startsWith(".")) continue
                            if (f.isDirectory) {
                                // Android/data, Android/obb 는 접근이 막혀 있고 책이 있을 곳도 아니다
                                if (dir == root && name == "Android") continue
                                stack.addLast(f)
                            } else if (name.endsWith(".txt", ignoreCase = true) || name.endsWith(".zip", ignoreCase = true)) {
                                val size = f.length()
                                if (size > 0 && seen.add(f.absolutePath)) {
                                    found += TxtFile(f.absolutePath, name, size, f.lastModified())
                                }
                            }
                        }
                    }
                }
                found.sortBy { it.name.lowercase() }
                // '새 폴더 자동으로 넣기'를 껐으면, 지난번 검색에 없던 폴더는 뺀 상태로 시작한다
                // 한 번이라도 본 폴더는 기억해 둔다. 검색이 한 번 덜 됐다가 다시 잡힌 폴더를
                // '새 폴더'로 잘못 알고 빼 버리지 않기 위해서다.
                val before = files.value
                val hadHistory = scannedOnce || before.isNotEmpty()
                val known = Store.knownFolders() + before.map { it.folder }
                val now = found.mapTo(HashSet()) { it.folder }
                if (!Store.autoInclude.value && hadHistory) {
                    val fresh = now - known
                    if (fresh.isNotEmpty()) Store.hideFolders(fresh)
                }
                Store.rememberFolders(known + now)
                files.value = found
                scannedOnce = true
                runCatching {
                    val arr = JSONArray()
                    for (t in found) {
                        arr.put(JSONObject().put("p", t.path).put("n", t.name).put("s", t.size).put("m", t.modified))
                    }
                    cache.writeText(arr.toString())
                }
            } finally {
                scanning.value = false
            }
        }
    }
}

// ───────────────────────── 텍스트 읽기 ─────────────────────────

class Doc(
    val path: String,
    val title: String,
    val paras: List<String>,
    val charset: String,
    val forced: String?,     // 직접 지정한 인코딩 (자동이면 null)
    val joined: Boolean,     // 강제 줄바꿈을 이어 붙였는지
) {
    /** 목차: 챕터 제목으로 보이는 문단의 위치 (제N화, N장, Chapter N, 프롤로그 …) */
    val chapters: List<Int> by lazy {
        val out = ArrayList<Int>()
        for (i in paras.indices) {
            val p = paras[i]
            if (p.length > 60 || p.isEmpty()) continue
            if (CHAPTER.containsMatchIn(p.trim())) out += i
        }
        out
    }

    private companion object {
        val CHAPTER = Regex(
            """^[\[<(【〈《#\s]*(""" +
                """제\s*[0-9０-９일이삼사오육칠팔구십백천]+\s*[화장편부권회절막]""" +
                """|[0-9]{1,5}\s*[화장회편](?![가-힣])""" +
                """|(chapter|part|episode|ep\.?|ch\.?)\s*[0-9]+""" +
                """|(chapter|part)\s+[ivxlc]+\b""" +
                """|(프롤로그|에필로그|외전|서장|종장|막간|후기|작가의 말|prologue|epilogue)(?![가-힣a-z])""" +
                ")",
            RegexOption.IGNORE_CASE
        )
    }
}

/** 지금 열려 있는 문서. 뷰어와 읽어주기 서비스가 함께 쓴다. */
object Session {
    @Volatile
    var doc: Doc? = null
}

object TextLoader {
    private const val MAX_PARA = 1500

    /** 직접 고를 수 있는 인코딩 (표시 이름 to Charset 이름) */
    val CHARSETS = listOf(
        "UTF-8" to "UTF-8",
        "한글 (CP949/EUC-KR)" to "x-windows-949",
        "UTF-16 LE" to "UTF-16LE",
        "UTF-16 BE" to "UTF-16BE",
        "일본어 (Shift_JIS)" to "Shift_JIS",
        "중국어 간체 (GBK)" to "GBK",
        "중국어 번체 (Big5)" to "Big5",
    )

    fun load(file: File, forced: String?, join: Boolean): Doc {
        val (text, charset) = decode(file.readBytes(), forced)
        var lines: List<String> = text.lineSequence().map { it.trim().trim('　') }.toList()
        if (join) lines = joinWrapped(lines)

        val paras = ArrayList<String>()
        var lastBlank = true
        for (line in lines) {
            if (line.isBlank()) {
                if (!lastBlank) paras += ""      // 빈 줄이 여러 개면 하나로 합친다
                lastBlank = true
            } else {
                lastBlank = false
                if (line.length <= MAX_PARA) paras += line else splitLong(line, paras)
            }
        }
        if (paras.isNotEmpty() && paras.last().isEmpty()) paras.removeAt(paras.size - 1)
        return Doc(file.absolutePath, file.nameWithoutExtension, paras, charset, forced, join)
    }

    /**
     * 일정한 글자 수에서 강제로 줄을 끊어 놓은 파일을 문단 단위로 다시 이어 붙인다.
     * 그런 파일이 아니라고 판단되면(줄 길이가 고르지 않으면) 아무것도 바꾸지 않는다.
     */
    private fun joinWrapped(lines: List<String>): List<String> {
        val lens = lines.filter { it.isNotBlank() }.map { it.length }.sorted()
        if (lens.size < 50) return lines
        val width = lens[(lens.size * 0.9).toInt()]          // 대부분의 줄이 끊기는 폭
        if (width < 15 || width > 90) return lines
        if (lens.count { it >= width * 0.85 } < lens.size * 0.4) return lines
        // 폭이 정확히 같은 줄이 많으면 단어 중간에서 끊은 것이므로 공백 없이 붙인다
        val exact = lens.count { it == width || it == width - 1 } > lens.size * 0.3
        val terminal = ".!?。…”\"’'」』)]>"

        val out = ArrayList<String>()
        val sb = StringBuilder()
        fun flush() { if (sb.isNotEmpty()) { out += sb.toString(); sb.setLength(0) } }
        for (line in lines) {
            if (line.isBlank()) { flush(); out += ""; continue }
            if (sb.isNotEmpty() && !exact) sb.append(' ')
            sb.append(line)
            if (line.length < width * 0.75 || line.last() in terminal) flush()
        }
        flush()
        return out
    }

    /** 줄바꿈 없이 아주 긴 문단은 문장 끝에서 잘라 나눈다 (화면 표시·읽어주기 단위) */
    private fun splitLong(line: String, out: MutableList<String>) {
        var start = 0
        while (line.length - start > MAX_PARA) {
            val end = start + MAX_PARA
            var cut = -1
            for (i in end - 1 downTo start + MAX_PARA / 3) {
                val c = line[i]
                if (c == '.' || c == '!' || c == '?' || c == '。' || c == '”' || c == '"') { cut = i + 1; break }
            }
            if (cut < 0) {
                val sp = line.lastIndexOf(' ', end - 1)
                cut = if (sp > start + MAX_PARA / 3) sp + 1 else end
            }
            out += line.substring(start, cut).trim()
            start = cut
        }
        val rest = line.substring(start).trim()
        if (rest.isNotEmpty()) out += rest
    }

    private fun charsetOrNull(name: String): Charset? = runCatching { Charset.forName(name) }.getOrNull()

    /** 인코딩 판별: 직접 지정 → BOM → UTF-8 → UTF-16 → 한글 완성형(CP949/EUC-KR) */
    private fun decode(b: ByteArray, forced: String?): Pair<String, String> {
        fun at(i: Int) = b[i].toInt() and 0xFF
        val bom = when {
            b.size >= 3 && at(0) == 0xEF && at(1) == 0xBB && at(2) == 0xBF -> 3 to Charsets.UTF_8
            b.size >= 2 && at(0) == 0xFF && at(1) == 0xFE -> 2 to Charsets.UTF_16LE
            b.size >= 2 && at(0) == 0xFE && at(1) == 0xFF -> 2 to Charsets.UTF_16BE
            else -> null
        }
        if (forced != null) {
            val cs = charsetOrNull(forced) ?: charsetOrNull("EUC-KR") ?: Charsets.UTF_8
            val skip = if (bom != null && bom.second == cs) bom.first else 0
            return String(b, skip, b.size - skip, cs) to cs.name()
        }
        if (bom != null) return String(b, bom.first, b.size - bom.first, bom.second) to bom.second.name()

        try {
            val dec = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            return dec.decode(ByteBuffer.wrap(b)).toString() to "UTF-8"
        } catch (_: CharacterCodingException) {
        }

        // BOM 없는 UTF-16: 0x00 바이트가 한쪽 자리에 몰려 있다
        val n = minOf(b.size, 4096)
        var zeroEven = 0
        var zeroOdd = 0
        for (i in 0 until n) if (b[i].toInt() == 0) { if (i % 2 == 0) zeroEven++ else zeroOdd++ }
        if (zeroOdd > n / 8 && zeroEven < n / 64) return String(b, Charsets.UTF_16LE) to "UTF-16LE"
        if (zeroEven > n / 8 && zeroOdd < n / 64) return String(b, Charsets.UTF_16BE) to "UTF-16BE"

        val korean = sequenceOf("x-windows-949", "windows-949", "MS949", "EUC-KR")
            .mapNotNull { charsetOrNull(it) }
            .firstOrNull() ?: Charsets.UTF_8
        return String(b, korean) to korean.name()
    }
}

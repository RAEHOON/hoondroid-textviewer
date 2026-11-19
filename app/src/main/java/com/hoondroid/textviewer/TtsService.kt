package com.hoondroid.textviewer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

/** 읽어주기 상태. 뷰어 화면이 이걸 보고 따라 스크롤한다. */
object TtsBus {
    val playing = MutableStateFlow(false)
    val path = MutableStateFlow<String?>(null)
    val index = MutableStateFlow(0)

    /** 취침 타이머: 설정한 분(0 = 끔)과 실제로 멈출 시각(0 = 아직 시작 안 함) */
    val sleepMinutes = MutableStateFlow(0)
    val sleepUntil = MutableStateFlow(0L)

    fun setSleep(minutes: Int) {
        sleepMinutes.value = minutes
        // 읽는 중이면 지금부터, 아니면 읽기 시작할 때부터 센다
        sleepUntil.value = if (minutes > 0 && playing.value) System.currentTimeMillis() + minutes * 60_000L else 0L
    }
}

/**
 * 읽어주기 서비스. 포그라운드(미디어 재생) 서비스로 돌기 때문에
 * 앱을 내리거나 화면을 꺼도 계속 읽는다. 알림·잠금화면·이어폰 버튼으로 조작할 수 있다.
 */
class TtsService : Service(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ready = false
    private var doc: Doc? = null
    private var index = 0
    private var playing = false
    private var resumeOnFocusGain = false
    private var foreground = false

    private val main = Handler(Looper.getMainLooper())
    private lateinit var session: MediaSessionCompat
    private lateinit var audio: AudioManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var noisyRegistered = false

    private val audioAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnFocusGain = false
                pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> if (playing) {
                pause(abandonFocus = false)   // 전화·내비 안내 등: 끝나면 다시 이어서
                resumeOnFocusGain = true
            }
            AudioManager.AUDIOFOCUS_GAIN -> if (resumeOnFocusGain) {
                resumeOnFocusGain = false
                play()
            }
        }
    }

    private val focusRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(audioAttrs)
            .setOnAudioFocusChangeListener(focusListener, main)
            .build()
    }

    /** 이어폰이 뽑히면 멈춘다 */
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) = pause()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        audio = getSystemService(AUDIO_SERVICE) as AudioManager
        wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "txtviewer:tts")

        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "읽어주기", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            }
        )

        session = MediaSessionCompat(this, "TtsService").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = play()
                override fun onPause() = pause()
                override fun onSkipToNext() = skip(1)
                override fun onSkipToPrevious() = skip(-1)
                override fun onStop() = stopEverything()
            })
        }
        createEngine()
    }

    /** 설정에서 고른 음성 엔진으로 (다시) 연결한다. 읽는 중이었다면 연결된 뒤 이어서 읽는다. */
    private fun createEngine() {
        ready = false
        runCatching { tts?.stop(); tts?.shutdown() }
        val pkg = Store.settings.value.ttsEngine
        tts = if (pkg.isEmpty()) TextToSpeech(applicationContext, this)
        else TextToSpeech(applicationContext, this, pkg)
    }

    private var appliedVoice: String? = null

    /** 설정에서 고른 목소리를 적용한다. 없으면 엔진의 기본 한국어 목소리 */
    private fun applyVoice(engine: TextToSpeech) {
        val name = Store.settings.value.ttsVoice
        appliedVoice = name
        val voice = if (name.isEmpty()) null
        else runCatching { engine.voices?.firstOrNull { it.name == name } }.getOrNull()
        if (voice != null) {
            engine.voice = voice
        } else {
            val r = engine.setLanguage(Locale.KOREAN)
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.getDefault())
            }
        }
    }

    override fun onInit(status: Int) {
        main.post {
            val engine = tts
            if (status != TextToSpeech.SUCCESS && Store.settings.value.ttsEngine.isNotEmpty()) {
                // 고른 엔진을 쓸 수 없으면 기기 기본 엔진으로 되돌린다
                Toast.makeText(this, "선택한 음성 엔진을 사용할 수 없어 기기 기본 엔진으로 바꿉니다.", Toast.LENGTH_LONG).show()
                Store.update { copy(ttsEngine = "", ttsVoice = "") }
                createEngine()
                return@post
            }
            if (status != TextToSpeech.SUCCESS || engine == null) {
                Toast.makeText(this, "음성 엔진(TTS)을 사용할 수 없습니다. 기기 설정에서 TTS 엔진을 확인해 주세요.", Toast.LENGTH_LONG).show()
                stopEverything()
                return@post
            }
            applyVoice(engine)
            engine.setAudioAttributes(audioAttrs)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    main.post { onUtteranceFinished(utteranceId) }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    main.post { onUtteranceFinished(utteranceId) }
                }
                override fun onError(utteranceId: String?, errorCode: Int) {
                    main.post { onUtteranceFinished(utteranceId) }
                }
            })
            ready = true
            if (playing) speakCurrent()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                val i = intent.getIntExtra(EXTRA_INDEX, -1)
                val current = Session.doc
                if (i >= 0 && current != null) {
                    doc = current
                    index = i.coerceIn(0, maxOf(0, current.paras.size - 1))
                }
                enterForeground()
                if (doc == null) stopEverything() else play()
            }
            ACTION_PAUSE -> { enterForeground(); pause() }
            ACTION_NEXT -> { enterForeground(); skip(1) }
            ACTION_PREV -> { enterForeground(); skip(-1) }
            ACTION_STOP -> { enterForeground(); stopEverything() }
            ACTION_RELOAD -> { enterForeground(); createEngine() }
            else -> { enterForeground(); if (doc == null) stopEverything() }
        }
        return START_NOT_STICKY
    }

    private fun enterForeground() {
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), type)
            foreground = true
        }
    }

    // ───────── 재생 제어 ─────────

    private fun play() {
        if (doc == null) return
        if (audio.requestAudioFocus(focusRequest) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        playing = true
        if (TtsBus.sleepMinutes.value > 0 && TtsBus.sleepUntil.value == 0L) {
            TtsBus.sleepUntil.value = System.currentTimeMillis() + TtsBus.sleepMinutes.value * 60_000L
        }
        wakeLock?.let { if (!it.isHeld) it.acquire(8 * 60 * 60 * 1000L) }
        if (!noisyRegistered) {
            ContextCompat.registerReceiver(
                this, noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyRegistered = true
        }
        session.isActive = true
        publish()
        if (ready) speakCurrent()
    }

    private fun pause(abandonFocus: Boolean = true) {
        val was = playing
        playing = false
        tts?.stop()
        if (abandonFocus) {
            resumeOnFocusGain = false
            audio.abandonAudioFocusRequest(focusRequest)
        }
        wakeLock?.let { if (it.isHeld) it.release() }
        if (noisyRegistered) {
            runCatching { unregisterReceiver(noisyReceiver) }
            noisyRegistered = false
        }
        if (was || foreground) publish()
    }

    private fun skip(delta: Int) {
        val d = doc ?: return
        var i = index + delta
        while (i in d.paras.indices && d.paras[i].isBlank()) i += delta
        index = i.coerceIn(0, maxOf(0, d.paras.size - 1))
        if (playing) speakCurrent() else {
            Store.setPosition(d.path, index, d.paras.size, false)
            publish()
        }
    }

    private fun speakCurrent() {
        val d = doc ?: return
        val engine = tts ?: return
        // 취침 타이머: 문단이 끝나는 지점에서 멈춘다 (문장 중간에 끊지 않음)
        val until = TtsBus.sleepUntil.value
        if (until > 0 && System.currentTimeMillis() >= until) {
            TtsBus.sleepMinutes.value = 0
            TtsBus.sleepUntil.value = 0L
            Store.setPosition(d.path, index.coerceIn(0, maxOf(0, d.paras.size - 1)), d.paras.size, false)
            pause()
            return
        }
        val s = Store.settings.value
        var i = index
        var text = ""
        while (i < d.paras.size) {
            text = if (s.ttsSkipSymbols) cleanForSpeech(d.paras[i]) else d.paras[i]
            if (text.isNotBlank()) break
            i++
        }
        if (i >= d.paras.size) {
            // 끝까지 다 읽음
            index = maxOf(0, d.paras.size - 1)
            Store.setPosition(d.path, index, d.paras.size, true)
            pause()
            return
        }
        index = i
        Store.setPosition(d.path, i, d.paras.size, false)
        publish()

        if (s.ttsVoice != appliedVoice) applyVoice(engine)
        engine.setSpeechRate(s.ttsRate)
        engine.setPitch(s.ttsPitch)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), "p$i")
    }

    private fun onUtteranceFinished(id: String?) {
        if (!playing || id != "p$index") return
        index++
        speakCurrent()
    }

    private fun stopEverything() {
        pause()
        TtsBus.playing.value = false
        TtsBus.path.value = null
        session.isActive = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        foreground = false
        stopSelf()
    }

    // ───────── 상태 알림 ─────────

    private fun publish() {
        val d = doc
        TtsBus.path.value = d?.path
        TtsBus.index.value = index
        TtsBus.playing.value = playing

        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, d?.title ?: "")
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, progressText())
                .build()
        )
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_STOP or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
                )
                .setState(
                    if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                    PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN,
                    if (playing) 1f else 0f
                )
                .build()
        )
        if (foreground) {
            runCatching {
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
            }
        }
    }

    private fun progressText(): String {
        val d = doc ?: return ""
        val n = d.paras.size
        val pct = if (n <= 1) 0 else index * 100 / (n - 1)
        return "$pct% · ${index + 1} / $n"
    }

    private fun action(icon: Int, title: String, action: String, requestCode: Int): NotificationCompat.Action {
        val pi = PendingIntent.getService(
            this, requestCode, Intent(this, TtsService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Action(icon, title, pi)
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(doc?.title ?: "읽어주기")
            .setContentText(progressText())
            .setContentIntent(open)
            .setOngoing(playing)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(action(android.R.drawable.ic_media_previous, "이전 문단", ACTION_PREV, 1))
            .addAction(
                if (playing) action(android.R.drawable.ic_media_pause, "일시정지", ACTION_PAUSE, 2)
                else action(android.R.drawable.ic_media_play, "재생", ACTION_PLAY, 3)
            )
            .addAction(action(android.R.drawable.ic_media_next, "다음 문단", ACTION_NEXT, 4))
            .addAction(action(android.R.drawable.ic_menu_close_clear_cancel, "닫기", ACTION_STOP, 5))
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    override fun onDestroy() {
        pause()
        TtsBus.playing.value = false
        TtsBus.path.value = null
        tts?.shutdown()
        tts = null
        session.release()
        super.onDestroy()
    }

    companion object {
        private val DECORATION = Regex("[※★☆◆◇■□●○◎▶◀▷◁▲▼△▽♥♡♪♬♩*#=~_^|<>\\[\\]{}【】〈〉《》「」『』]")
        private val RULES = Regex("[-—―─━ㅡ=·.]{4,}|[-—―─━]{2,}")

        /** 읽어줄 때 소리 내지 않을 장식 기호와 구분선을 지운다 */
        fun cleanForSpeech(text: String): String =
            text.replace(DECORATION, " ").replace(RULES, " ").trim()

        const val ACTION_PLAY = "com.hoondroid.textviewer.PLAY"
        const val ACTION_PAUSE = "com.hoondroid.textviewer.PAUSE"
        const val ACTION_NEXT = "com.hoondroid.textviewer.NEXT"
        const val ACTION_PREV = "com.hoondroid.textviewer.PREV"
        const val ACTION_STOP = "com.hoondroid.textviewer.STOP"
        const val ACTION_RELOAD = "com.hoondroid.textviewer.RELOAD"   // 음성 엔진을 바꿨을 때
        const val EXTRA_INDEX = "index"
        private const val CHANNEL = "tts"
        private const val NOTIFICATION_ID = 1

        /** [index] 문단부터 지금 열린 문서를 읽기 시작한다 */
        fun play(ctx: Context, index: Int) {
            ContextCompat.startForegroundService(
                ctx, Intent(ctx, TtsService::class.java).setAction(ACTION_PLAY).putExtra(EXTRA_INDEX, index)
            )
        }

        fun send(ctx: Context, action: String) {
            if (TtsBus.path.value == null) return   // 서비스가 돌고 있지 않으면 무시
            ctx.startService(Intent(ctx, TtsService::class.java).setAction(action))
        }
    }
}

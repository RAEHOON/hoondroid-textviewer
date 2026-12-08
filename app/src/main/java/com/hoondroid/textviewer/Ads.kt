package com.hoondroid.textviewer

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import kotlin.concurrent.thread

/** 광고. 서재(파일 목록) 화면 아래에만 나오고, 책을 읽는 화면에는 나오지 않는다. */
object Ads {
    private var started = false

    /** 광고를 처음 보여 줄 때 한 번만 광고 SDK 를 켠다 */
    fun ensureStarted(ctx: Context) {
        if (started) return
        started = true
        val app = ctx.applicationContext
        thread { runCatching { MobileAds.initialize(app) } }
    }
}

/** 화면 아래의 광고 자리 */
@Composable
fun AdBanner() {
    val ctx = LocalContext.current
    val widthDp = LocalConfiguration.current.screenWidthDp
    val size = remember(widthDp) { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(ctx, widthDp) }
    LaunchedEffect(Unit) { Ads.ensureStarted(ctx) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.navigationBarsPadding()) {
            // 광고가 아직 안 떴거나 인터넷이 없어도 자리는 그대로 두어 화면이 출렁이지 않게 한다
            Box(Modifier.fillMaxWidth().height(size.height.dp), contentAlignment = Alignment.Center) {
                Text(
                    "광고",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val view = remember(widthDp) {
                    AdView(ctx).apply {
                        setAdSize(size)
                        adUnitId = ctx.getString(R.string.admob_banner_id)
                        runCatching { loadAd(AdRequest.Builder().build()) }
                    }
                }
                DisposableEffect(view) { onDispose { view.destroy() } }
                AndroidView(factory = { view })
            }
        }
    }
}

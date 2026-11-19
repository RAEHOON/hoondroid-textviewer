package com.hoondroid.textviewer

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.concurrent.thread

/** 광고 표시 여부. 광고는 서재(파일 목록) 화면 아래에만 나오고, 책을 읽는 화면에는 나오지 않는다. */
object Ads {
    private lateinit var prefs: SharedPreferences

    /** 광고 제거를 구매했으면 true */
    val removed = MutableStateFlow(false)
    private var started = false

    fun init(app: Application) {
        prefs = app.getSharedPreferences("ads", Context.MODE_PRIVATE)
        removed.value = prefs.getBoolean("removed", false)
    }

    fun setRemoved(value: Boolean) {
        if (removed.value == value) return
        removed.value = value
        prefs.edit().putBoolean("removed", value).apply()
    }

    /** 광고를 처음 보여 줄 때 한 번만 광고 SDK 를 켠다 (광고 제거를 샀으면 아예 켜지 않는다) */
    fun ensureStarted(ctx: Context) {
        if (started) return
        started = true
        val app = ctx.applicationContext
        thread { runCatching { MobileAds.initialize(app) } }
    }
}

/** Google Play 결제로 '광고 제거'(한 번 사면 계속 유지)를 판다. */
object Billing : PurchasesUpdatedListener {
    /** Play Console 의 '인앱 상품'에 같은 ID 로 상품을 만들어야 한다 */
    const val PRODUCT = "remove_ads"

    private var client: BillingClient? = null
    private var details: ProductDetails? = null

    /** 스토어에 등록된 가격 (예: ₩2,200). 아직 못 받아 왔으면 null */
    val price = MutableStateFlow<String?>(null)
    val message = MutableStateFlow<String?>(null)

    fun init(app: Application) {
        val c = BillingClient.newBuilder(app)
            .setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
        client = c
        runCatching {
            c.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh()
                }

                override fun onBillingServiceDisconnected() {}
            })
        }
    }

    /** 가격을 받아 오고, 예전에 산 적이 있으면 되살린다 (폰을 바꾸거나 다시 설치했을 때) */
    fun refresh(byUser: Boolean = false) {
        val c = client ?: return
        runCatching {
            val product = QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT).setProductType(BillingClient.ProductType.INAPP).build()
            c.queryProductDetailsAsync(
                QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()
            ) { r, found ->
                if (r.responseCode == BillingClient.BillingResponseCode.OK) {
                    details = found.productDetailsList.firstOrNull()
                    price.value = details?.oneTimePurchaseOfferDetails?.formattedPrice
                }
            }
            c.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
            ) { r, list ->
                if (r.responseCode == BillingClient.BillingResponseCode.OK) {
                    val owned = handle(list)
                    // 환불된 구매는 목록에서 사라진다
                    if (!owned && list.none { it.products.contains(PRODUCT) }) Ads.setRemoved(false)
                    if (byUser) message.value = if (owned) "구매 내역을 확인했습니다. 광고가 제거되었습니다." else "구매 내역이 없습니다."
                } else if (byUser) {
                    message.value = "Google Play 에 연결하지 못했습니다."
                }
            }
        }.onFailure { if (byUser) message.value = "Google Play 에 연결하지 못했습니다." }
    }

    fun buy(activity: Activity) {
        val c = client
        val d = details
        if (c == null || d == null) {
            message.value = "지금은 구매할 수 없습니다. Google Play 에서 설치한 앱에서만 구매할 수 있습니다."
            refresh()
            return
        }
        val params = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).build()
        val r = c.launchBillingFlow(
            activity,
            BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(params)).build(),
        )
        if (r.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) refresh(byUser = true)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (handle(purchases.orEmpty())) message.value = "고맙습니다. 광고가 제거되었습니다."
                else if (purchases.orEmpty().any { it.purchaseState == Purchase.PurchaseState.PENDING })
                    message.value = "결제가 끝나면 광고가 제거됩니다."
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refresh(byUser = true)
            BillingClient.BillingResponseCode.USER_CANCELED -> {}
            else -> message.value = "구매하지 못했습니다."
        }
    }

    /** 결제가 끝난 '광고 제거' 구매가 있으면 광고를 끄고 true */
    private fun handle(purchases: List<Purchase>): Boolean {
        var owned = false
        for (p in purchases) {
            if (!p.products.contains(PRODUCT) || p.purchaseState != Purchase.PurchaseState.PURCHASED) continue
            owned = true
            // 3일 안에 '확인' 처리를 하지 않으면 Google 이 자동으로 환불한다
            if (!p.isAcknowledged) runCatching {
                client?.acknowledgePurchase(
                    AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()
                ) {}
            }
        }
        if (owned) Ads.setRemoved(true)
        return owned
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** 화면 아래의 광고 자리. 광고 제거를 샀으면 아무것도 차지하지 않는다. */
@Composable
fun AdBanner() {
    val removed by Ads.removed.collectAsState()
    if (removed) {
        Spacer(Modifier.navigationBarsPadding())
        return
    }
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

/** '광고 제거' 안내와 구매 버튼 */
@Composable
fun RemoveAdsDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val removed by Ads.removed.collectAsState()
    val price by Billing.price.collectAsState()
    val message by Billing.message.collectAsState()
    LaunchedEffect(Unit) { Billing.message.value = null; Billing.refresh() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("광고 제거") },
        text = {
            Column {
                Text(
                    if (removed) "광고가 제거되어 있습니다."
                    else "한 번 구매하면 서재 화면 아래의 광고가 계속 나오지 않습니다.\n" +
                        "같은 Google 계정이면 폰을 바꾸거나 다시 설치해도 '구매 복원'으로 되살릴 수 있습니다."
                )
                message?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            if (!removed) TextButton(onClick = { ctx.findActivity()?.let { Billing.buy(it) } }) {
                Text(price?.let { "$it 에 구매" } ?: "구매")
            }
        },
        dismissButton = {
            if (!removed) TextButton(onClick = { Billing.refresh(byUser = true) }) { Text("구매 복원") }
            TextButton(onClick = onDismiss) { Text("닫기") }
        },
    )
}

package com.subkeeper.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.subkeeper.app.util.AppLanguage
import com.subkeeper.app.util.L10n
import com.subkeeper.app.util.L10n.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

internal val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** User preferences. Each property is Compose state backed by SharedPreferences. */
object Settings {
    const val DEFAULT_CURRENCY = "CNY"
    const val DEFAULT_ACCENT = "#007AFF"
    const val DEFAULT_REMINDER_MINUTES = 9 * 60
    val reminderDayOptions = listOf(0, 1, 2, 3, 5, 7)

    private lateinit var prefs: SharedPreferences

    var baseCurrency by mutableStateOf(DEFAULT_CURRENCY)
        private set
    var themeHex by mutableStateOf(DEFAULT_ACCENT)
        private set
    var reminderMinutes by mutableIntStateOf(DEFAULT_REMINDER_MINUTES)
        private set
    var defaultReminderDays by mutableIntStateOf(1)
        private set
    var allSort by mutableStateOf(AllSort.CATEGORY)
        private set

    fun init(context: Context) {
        prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        baseCurrency = prefs.getString("baseCurrency", DEFAULT_CURRENCY)!!.takeIf(Currencies::isSupported) ?: DEFAULT_CURRENCY
        themeHex = prefs.getString("themeColor", DEFAULT_ACCENT)!!
        reminderMinutes = prefs.getInt("reminderMinutes", DEFAULT_REMINDER_MINUTES)
        defaultReminderDays = prefs.getInt("defaultReminderDays", 1)
        allSort = AllSort.from(prefs.getString("allSort", null))
        L10n.preference = AppLanguage.from(prefs.getString("appLanguage", null))
    }

    fun updateBaseCurrency(code: String) { baseCurrency = code; prefs.edit().putString("baseCurrency", code).apply() }
    fun updateTheme(hex: String) { themeHex = hex; prefs.edit().putString("themeColor", hex).apply() }
    fun updateReminderMinutes(m: Int) { reminderMinutes = m; prefs.edit().putInt("reminderMinutes", m).apply() }
    fun updateDefaultReminderDays(d: Int) { defaultReminderDays = d; prefs.edit().putInt("defaultReminderDays", d).apply() }
    fun updateLanguage(language: AppLanguage) { L10n.preference = language; prefs.edit().putString("appLanguage", language.raw).apply() }

    fun updateAllSort(sort: AllSort) { allSort = sort; prefs.edit().putString("allSort", sort.raw).apply() }

    /** True the first time it is asked. Whoever picks another icon by hand later keeps it. */
    fun takeBrandLogoTurn(): Boolean {
        if (prefs.getBoolean("hasBrandLogos", false)) return false
        prefs.edit().putBoolean("hasBrandLogos", true).apply()
        return true
    }

    fun reminderDayTitle(days: Int): String =
        if (days == 0) t("扣费当天", "On the billing day")
        else t("提前 $days 天", if (days == 1) "1 day before" else "$days days before")
}

/** All subscriptions, kept in memory as Compose state and saved to a JSON file after every change. */
object SubscriptionStore {
    val items = mutableStateListOf<Subscription>()
    private lateinit var file: File
    private var onChange: (() -> Unit)? = null

    fun init(context: Context, onChange: () -> Unit) {
        file = File(context.filesDir, "subscriptions.json")
        this.onChange = onChange
        items.clear()
        runCatching { items.addAll(json.decodeFromString(ListSerializer(Subscription.serializer()), file.readText())) }
    }

    fun get(id: String) = items.firstOrNull { it.id == id }

    fun upsert(subscription: Subscription) {
        val index = items.indexOfFirst { it.id == subscription.id }
        if (index >= 0) items[index] = subscription else items += subscription
        save()
    }

    fun delete(id: String) { items.removeAll { it.id == id }; save() }

    fun togglePaused(id: String) { get(id)?.let { upsert(it.copy(isPaused = !it.isPaused)) } }

    fun replaceAll(list: List<Subscription>) { items.clear(); items.addAll(list); save() }

    private fun save() {
        val text = json.encodeToString(ListSerializer(Subscription.serializer()), items.toList())
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(text)
        tmp.renameTo(file)
        onChange?.invoke()
    }

    /** Existing subscriptions whose name matches a template pick up its official logo or card face, once. */
    fun applyBrandLogos() {
        if (!Settings.takeBrandLogoTurn()) return
        val byName = Templates.all.associateBy { it.name }
        var changed = false
        items.toList().forEachIndexed { i, s ->
            val tpl = byName[s.name] ?: return@forEachIndexed
            if (!(tpl.icon.startsWith("logo:") || tpl.icon.startsWith("card:")) || s.icon == tpl.icon) return@forEachIndexed
            items[i] = s.copy(icon = tpl.icon, colorHex = tpl.color)
            changed = true
        }
        if (changed) save()
    }
}

object Templates {
    var all: List<ServiceTemplate> = emptyList()
        private set

    /** Every brand logo used by the templates, for the icon picker. */
    val brandIcons: List<String> get() = all.map { it.icon }.filter { it.startsWith("logo:") }.distinct()

    fun init(context: Context) {
        all = context.assets.open("templates.json").use {
            json.decodeFromString(ListSerializer(ServiceTemplate.serializer()), it.readBytes().decodeToString())
        }
    }

    fun named(name: String) = all.first { it.name == name }

    /** A well-known name, however it is capitalized. */
    fun known(name: String) = all.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
}

@Serializable
private data class CachedRates(val ecbDate: String, val ecbPerEUR: Map<String, Double>)

/** Daily reference rates published by the European Central Bank. */
object Rates {
    var revision by mutableIntStateOf(0)
        private set
    var isRefreshing by mutableStateOf(false)
        private set
    var lastError by mutableStateOf<String?>(null)
        private set
    var ecbDate by mutableStateOf("")
        private set

    @Volatile
    private var perEUR: Map<String, Double> = mapOf("EUR" to 1.0, "USD" to 1.0704, "GBP" to 0.83648, "CNY" to 7.1757)
    private lateinit var cache: File

    val sourceSummary: String
        get() = if (ecbDate.isEmpty()) t("尚未获取汇率", "Rates not loaded yet")
        else t("欧洲央行参考汇率 · $ecbDate", "ECB reference rates · $ecbDate")

    fun init(context: Context) {
        ecbDate = "2026-12-18"
        cache = File(context.filesDir, "exchange-rates.json")
        runCatching {
            val c = json.decodeFromString(CachedRates.serializer(), cache.readText())
            if (c.ecbPerEUR.isNotEmpty()) { perEUR = c.ecbPerEUR; ecbDate = c.ecbDate }
        }
    }

    fun unitRate(from: String, to: String): Double? {
        if (from == to) return 1.0
        val s = perEUR[from] ?: return null
        val d = perEUR[to] ?: return null
        if (s == 0.0) return null
        return d / s
    }

    fun convert(amount: Double, from: String, to: String): Double = unitRate(from, to)?.let { amount * it } ?: amount

    suspend fun refresh() {
        if (isRefreshing) return
        isRefreshing = true
        lastError = null
        val result = withContext(Dispatchers.IO) { runCatching { fetch() }.getOrNull() }
        if (result == null) {
            lastError = t("暂时无法更新汇率，正在使用上次保存的汇率。", "Couldn't update rates. Using the last saved rates.")
        } else {
            perEUR = result.second
            ecbDate = result.first
            runCatching { cache.writeText(json.encodeToString(CachedRates.serializer(), CachedRates(ecbDate, perEUR))) }
            revision++
        }
        isRefreshing = false
    }

    private fun fetch(): Pair<String, Map<String, Double>>? {
        val conn = URL("https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml").openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        try {
            if (conn.responseCode != 200) return null
            val xml = conn.inputStream.use { it.readBytes().decodeToString() }
            val date = Regex("""time=['"]([0-9-]+)['"]""").find(xml)?.groupValues?.get(1) ?: return null
            val rates = mutableMapOf("EUR" to 1.0)
            Regex("""currency=['"]([A-Z]{3})['"]\s+rate=['"]([0-9.]+)['"]""").findAll(xml).forEach {
                val code = it.groupValues[1]
                if (Currencies.isSupported(code)) rates[code] = it.groupValues[2].toDouble()
            }
            if (!Currencies.codes.all { it in rates }) return null
            return date to rates
        } finally {
            conn.disconnect()
        }
    }
}

object SampleData {
    fun make(today: LocalDate = LocalDate.now()): List<Subscription> {
        fun make(
            name: String, nextIn: Int, periodsAgo: Int, paymentMethod: String,
            isTrial: Boolean = false, isPaused: Boolean = false, notes: String = "",
        ): Subscription {
            val tpl = Templates.named(name)
            val next = today.plusDays(nextIn.toLong())
            val start = if (isTrial) next else tpl.cycle.occurrence(-periodsAgo, next)
            return Subscription(
                name = tpl.name, price = tpl.price, currencyCode = tpl.currency, cycleUnit = tpl.unit,
                cycleCount = tpl.count, startDate = start.toString(), category = tpl.category, icon = tpl.icon,
                colorHex = tpl.color, paymentMethod = paymentMethod, notes = notes, urlString = tpl.url,
                isPaused = isPaused, isTrial = isTrial,
            )
        }
        return listOf(
            make("iCloud+ 200GB", 1, 26, "Apple ID 余额", notes = "家人共享"),
            make("Netflix", 2, 14, "招商银行信用卡"),
            make("Claude Pro", 3, 0, "Visa 信用卡", isTrial = true, notes = "试用结束前记得评估"),
            make("Spotify", 5, 31, "PayPal"),
            make("ChatGPT Plus", 9, 18, "Visa 信用卡"),
            make("哔哩哔哩大会员", 14, 40, "支付宝"),
            make("爱奇艺 VIP", 20, 9, "微信支付"),
            make("健身房月卡", 23, 6, "储蓄卡"),
            make("Keep 会员", 41, 4, "支付宝"),
            make("Microsoft 365", 118, 2, "支付宝"),
            make("京东 PLUS", 203, 3, "京东白条"),
            make("百度网盘超级会员", 12, 11, "微信支付", isPaused = true, notes = "暂时用不到，先停掉"),
            make("招商银行经典版白金卡", 46, 2, "招商银行信用卡", notes = "参考年费，消费达标后可按规定减免"),
            make("American Express Platinum", 80, 1, "American Express", notes = "Reference annual fee"),
        )
    }
}

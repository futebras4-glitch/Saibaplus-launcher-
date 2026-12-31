package com.saibaplus.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.media.tv.TvContract
import android.media.tv.TvInputManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.tvprovider.media.tv.TvContractCompat
import coil.load

data class AppInfo(
    val label: String,
    val packageName: String,
    val icon: Drawable,
    val isGame: Boolean,
    val isFootballOrMedia: Boolean
)

data class RecommendationItem(
    val title: String,
    val subtitle: String,
    val appBadge: String,
    val packageName: String,
    val deepLinkUri: Uri?,
    val posterUri: Uri?,
    val fallbackIcon: Drawable?
)

data class HdmiInputItem(
    val title: String,
    val subtitle: String,
    val inputId: String?,
    val iconEmoji: String
)

sealed class ChannelRow {
    data class AppsRow(val title: String, val apps: List<AppInfo>) : ChannelRow()
    data class ProgramsRow(val title: String, val items: List<RecommendationItem>) : ChannelRow()
    data class HdmiRow(val title: String, val inputs: List<HdmiInputItem>) : ChannelRow()
}

class MainActivity : AppCompatActivity() {

    private lateinit var recyclerChannels: RecyclerView
    private lateinit var heroAmbientBg: View
    private lateinit var heroBannerImage: ImageView
    private lateinit var heroBadge: TextView
    private lateinit var heroTitle: TextView
    private lateinit var heroSubtitle: TextView
    private lateinit var btnWatchNow: TextView

    private lateinit var tabHome: TextView
private lateinit var tabLive: TextView
private lateinit var tabMovies: TextView
private lateinit var tabSeries: TextView
private lateinit var tabTvShows: TextView
private lateinit var tabFootball: TextView
private lateinit var tabGames: TextView
private lateinit var tabApps: TextView


    private var allApps: List<AppInfo> = emptyList()
    private var featuredItems: List<RecommendationItem> = emptyList()
    private var currentHeroAction: (() -> Unit)? = null

    private val bannerHandler = Handler(Looper.getMainLooper())
    private var bannerIndex = 0

    private val bannerRunnable = object : Runnable {
        override fun run() {
            if (featuredItems.isNotEmpty()) {
                val item = featuredItems[bannerIndex % featuredItems.size]
                updateHeroBanner(
                    badge = "DESTAQUE • ${item.appBadge}  (${(bannerIndex % featuredItems.size) + 1}/${featuredItems.size})",
                    title = item.title,
                    subtitle = item.subtitle,
                    posterUri = item.posterUri,
                    bgColor = "#1A264C"
                ) { openRecommendation(item) }
                bannerIndex++
            }
            bannerHandler.postDelayed(this, 6500L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        recyclerChannels = findViewById(R.id.recyclerChannels)
        heroAmbientBg = findViewById(R.id.heroAmbientBg)
        heroBannerImage = findViewById(R.id.heroBannerImage)
        heroBadge = findViewById(R.id.heroBadge)
        heroTitle = findViewById(R.id.heroTitle)
        heroSubtitle = findViewById(R.id.heroSubtitle)
        btnWatchNow = findViewById(R.id.btnWatchNow)

                tabHome = findViewById(R.id.tabHome)
        tabLive = findViewById(R.id.tabLive)
        tabMovies = findViewById(R.id.tabMovies)
        tabSeries = findViewById(R.id.tabSeries)
        tabTvShows = findViewById(R.id.tabTvShows)
        tabFootball = findViewById(R.id.tabFootball)
        tabGames = findViewById(R.id.tabGames)
        tabApps = findViewById(R.id.tabApps)


        val btnCleanRam = findViewById<TextView>(R.id.btnCleanRam)
        setupFocusColors(btnCleanRam)
        btnCleanRam.setOnClickListener { optimizeRam() }

        val btnSettings = findViewById<TextView>(R.id.btnSettings)
        setupFocusColors(btnSettings)
                btnSettings.setOnClickListener {
            val options = arrayOf(
                "🏠 Definir como Launcher Principal (Acessibilidade)",
                "⚙️ Configurações do Sistema Android / TCL"
            )
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Opções SAIBAPLUS Launcher")
                .setItems(options) { _, which ->
                    if (which == 0) {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        Toast.makeText(this, "Ative 'SAIBAPLUS Launcher' na lista", Toast.LENGTH_LONG).show()
                    } else {
                        startActivity(Intent(Settings.ACTION_SETTINGS))
                    }
                }
                .show()
        }


        setupFocusColors(btnWatchNow)
        btnWatchNow.setOnClickListener { currentHeroAction?.invoke() }

        recyclerChannels.layoutManager = LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false)

        allApps = loadInstalledApps()
        setupTabs()
        selectTab("HOME")
        tabHome.requestFocus()
        bannerHandler.post(bannerRunnable)
    }

    override fun onDestroy() {
        super.onDestroy()
        bannerHandler.removeCallbacks(bannerRunnable)
    }

    private fun setupFocusColors(view: TextView) {
        view.setOnFocusChangeListener { _, hasFocus ->
            view.setTextColor(if (hasFocus) Color.BLACK else Color.WHITE)
        }
    }

    private fun setupTabs() {
                val tabs = listOf(
            tabHome to "HOME",
            tabLive to "LIVE",
            tabMovies to "MOVIES",
            tabSeries to "SERIES",
            tabTvShows to "TVSHOWS",
            tabFootball to "FOOTBALL",
            tabGames to "GAMES",
            tabApps to "APPS"
        )

        for ((tabView, tabKey) in tabs) {
            tabView.setOnClickListener { selectTab(tabKey) }
            tabView.setOnFocusChangeListener { _, hasFocus ->
                tabView.setTextColor(if (hasFocus) Color.BLACK else Color.WHITE)
                if (hasFocus) selectTab(tabKey)
            }
        }
    }

    private fun updateHeroBanner(
        badge: String,
        title: String,
        subtitle: String,
        posterUri: Uri?,
        bgColor: String = "#1A264C",
        onWatch: (() -> Unit)? = null
    ) {
        heroAmbientBg.setBackgroundColor(Color.parseColor(bgColor))
        heroBadge.text = badge
        heroTitle.text = title
        heroSubtitle.text = subtitle
        currentHeroAction = onWatch

        if (posterUri != null) {
            heroBannerImage.visibility = View.VISIBLE
            heroBannerImage.load(posterUri) {
                crossfade(true)
            }
        } else {
            heroBannerImage.setImageDrawable(null)
            heroBannerImage.visibility = View.GONE
        }
    }

    private fun selectTab(tab: String) {
        tabHome.isSelected = (tab == "HOME")
        tabLive.isSelected = (tab == "LIVE")
        tabMovies.isSelected = (tab == "MOVIES")
        tabSeries.isSelected = (tab == "SERIES")
        tabTvShows.isSelected = (tab == "TVSHOWS")
        tabFootball.isSelected = (tab == "FOOTBALL")
        tabGames.isSelected = (tab == "GAMES")
        tabApps.isSelected = (tab == "APPS")

        val rows = mutableListOf<ChannelRow>()

        when (tab) {
            "HOME" -> {
                val junk = listOf("quick panel", "t-exhibition", "t-solo", "passive", "user center", "tcl channel", "demo")
                val priority = listOf("nuvio", "stremio", "youtube", "globoplay", "premiere", "mercado", "browsehere", "prime")
                val cleanHome = allApps
                    .filterNot { app -> junk.any { (app.label + app.packageName).lowercase().contains(it) } }
                    .sortedBy { app ->
                        val idx = priority.indexOfFirst { (app.label + app.packageName).lowercase().contains(it) }
                        if (idx != -1) idx else 999
                    }
                rows.add(ChannelRow.AppsRow("Seus Aplicativos", if (cleanHome.isNotEmpty()) cleanHome else allApps))

                val watchNext = loadWatchNextPrograms()
                if (watchNext.isNotEmpty()) {
                    rows.add(ChannelRow.ProgramsRow("Nuvio & Apps • Continuar Assistindo", watchNext))
                }

                val tvChannels = loadTvPreviewChannels()
                for ((channelTitle, programs) in tvChannels) {
                    if (programs.isNotEmpty()) {
                        rows.add(ChannelRow.ProgramsRow(channelTitle, programs))
                    }
                }

                if (watchNext.isEmpty() && tvChannels.isEmpty()) {
                    rows.add(ChannelRow.ProgramsRow("Sugestões • Filmes, Séries & Ao Vivo", buildFallbackSuggestions()))
                }

                rows.add(ChannelRow.HdmiRow("Entradas da TV & HDMI", loadHdmiInputs()))
                featuredItems = (watchNext + tvChannels.values.flatten() + buildFallbackSuggestions()).distinctBy { it.title }.take(8)
            }

            "LIVE" -> {
                val liveShortcuts = listOf(
                    RecommendationItem(
                        title = "TV Aberta • Antena Digital (DTV)",
                        subtitle = "Canais Locais HD • Sintonizador TCL",
                        appBadge = "TV ABERTA",
                        packageName = "com.tcl.tv",
                        deepLinkUri = Uri.parse("content://android.media.tv/channel"),
                        posterUri = Uri.parse("https://unsplash.com"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "TCL Channel • TV Grátis",
                        subtitle = "Canais Ao Vivo Gratuitos TCL",
                        appBadge = "TCL CHANNEL",
                        packageName = "com.tcl.tvplus",
                        deepLinkUri = null,
                        posterUri = Uri.parse("https://unsplash.com"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "Ao Vivo no Nuvio • IPTV",
                        subtitle = "Grade Completa de Canais Ao Vivo",
                        appBadge = "NUVIO LIVE",
                        packageName = "com.nuvio.tv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("https://unsplash.com"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "Globoplay • Agora na TV",
                        subtitle = "Sinal Ao Vivo Gratuito",
                        appBadge = "AO VIVO",
                        packageName = "com.globo.globotv",
                        deepLinkUri = Uri.parse("https://globo.com"),
                        posterUri = Uri.parse("https://unsplash.com"),
                        fallbackIcon = null
                    )
                )
                rows.add(ChannelRow.ProgramsRow("Fontes de TV Ao Vivo", liveShortcuts))

                val liveChannels = loadTvPreviewChannels().filterKeys {
                    val k = it.lowercase()
                    k.contains("tv") || k.contains("live") || k.contains("vivo") || k.contains("globo") || k.contains("tcl")
                }
                for ((title, items) in liveChannels) {
                    rows.add(ChannelRow.ProgramsRow(title, items))
                }

                updateHeroBanner(
                    badge = "TV AO VIVO • TCL & NUVIO",
                    title = "TV Aberta, TCL Channel & Nuvio Ao Vivo",
                    subtitle = "Acesse rapidamente canais digitais, programação gratuita da TCL e streams ao vivo",
                    posterUri = Uri.parse("https://unsplash.com"),
                    bgColor = "#0D2B45"
                ) { openRecommendation(liveShortcuts.first()) }
            }

            "MOVIES" -> {
                val movieCards = listOf(
                    RecommendationItem(
                        title = "Catálogo de Filmes • Nuvio",
                        subtitle = "Lançamentos & Clássicos Dublados PT-BR",
                        appBadge = "NUVIO FILMES",
                        packageName = "com.nuvio.tv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("https://unsplash.com"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "Filmes Grátis • Mercado Play",
                        subtitle = "Cinema Gratuito sem Assinatura",
                        appBadge = "GRÁTIS",
                        packageName = "com.mercadolibre.android.tv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("https://unsplash.com"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "Filmes Completos • YouTube",
                        subtitle = "Seleção Oficial Gratuita Dublada",
                        appBadge = "YOUTUBE",
                        packageName = "com.google.android.youtube.tv",
                        deepLinkUri = Uri.parse("https://youtube.com"),
                        posterUri = Uri.parse("https://unsplash.com"),
                        fallbackIcon = null
                    )
                )
                rows.add(ChannelRow.ProgramsRow("Filmes em Destaque • Abrir Direto", movieCards))

                val watchNextMovies = loadWatchNextPrograms().filter { !it.subtitle.contains("T", ignoreCase = true) }
                if (watchNextMovies.isNotEmpty()) {
                    rows.add(ChannelRow.ProgramsRow("Continuar Assistindo Filmes", watchNextMovies))
                }

                updateHeroBanner(
                    badge = "CINEMA EM CASA • 4K HDR",
                    title = "Filmes Dublados & Lançamentos",
                    subtitle = "Abra direto seus filmes no Nuvio, Mercado Play e plataformas instaladas",
                    posterUri = Uri.parse("https://unsplash.com"),
                    bgColor = "#2B102F"
                ) { openRecommendation(movieCards.first()) }
            }

            "SERIES" -> {
                val seriesCards = listOf(
                    RecommendationItem(
                        title = "Séries em Alta • Nuvio",
                        subtitle = "Temporadas Completas Dubladas",
                        appBadge = "NUVIO SÉRIES",
                        packageName = "com.nuvio.tv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("https://unsplash.com"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "Novelas & Séries • Globoplay",
                        subtitle = "Capítulos Completos e Originais",
                        appBadge = "GLOBOPLAY",
                        packageName = "com.globo.globotv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("https://unsplash.com"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "Séries & Animes • Stremio",
                        subtitle = "Catálogo Completo em Alta Definição",
                        appBadge = "STREMIO",
                        packageName = "com.stremio.one",
                        deepLinkUri = null,
                        posterUri = Uri.parse("https://unsplash.com"),
                        fallbackIcon = null
                    )
                )
                rows.add(ChannelRow.ProgramsRow("Séries & Novelas • Acesso Direto", seriesCards))

                val watchNextSeries = loadWatchNextPrograms()
                if (watchNextSeries.isNotEmpty()) {
                    rows.add(ChannelRow.ProgramsRow("Próximos Episódios", watchNextSeries))
                }

                updateHeroBanner(


    private fun loadWatchNextPrograms(): List<RecommendationItem> {
        val list = mutableListOf<RecommendationItem>()
        try {
            val projection = arrayOf(
                TvContractCompat.WatchNextPrograms.COLUMN_TITLE,
                TvContractCompat.WatchNextPrograms.COLUMN_EPISODE_TITLE,
                TvContractCompat.WatchNextPrograms.COLUMN_PACKAGE_NAME,
                TvContractCompat.WatchNextPrograms.COLUMN_INTENT_URI,
                TvContractCompat.WatchNextPrograms.COLUMN_POSTER_ART_URI
            )
            contentResolver.query(TvContractCompat.WatchNextPrograms.CONTENT_URI, projection, null, null, null)?.use { c ->
                val tIdx = c.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_TITLE)
                val eIdx = c.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_EPISODE_TITLE)
                val pIdx = c.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_PACKAGE_NAME)
                val iIdx = c.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_INTENT_URI)
                val aIdx = c.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_POSTER_ART_URI)
                while (c.moveToNext()) {
                    val title = if (tIdx >= 0) c.getString(tIdx) ?: continue else continue
                    val ep = if (eIdx >= 0) c.getString(eIdx) else null
                    val pkg = if (pIdx >= 0) c.getString(pIdx) ?: "" else ""
                    val intentStr = if (iIdx >= 0) c.getString(iIdx) else null
                    val posterStr = if (aIdx >= 0) c.getString(aIdx) else null
                    val appMatch = allApps.find { it.packageName == pkg }
                    val badge = appMatch?.label ?: pkg.substringAfterLast(".")
                    list.add(
                        RecommendationItem(
                            title = title,
                            subtitle = if (!ep.isNullOrBlank()) ep else "Continuar assistindo em $badge",
                            appBadge = badge.uppercase(),
                            packageName = pkg,
                            deepLinkUri = intentStr?.let { Uri.parse(it) },
                            posterUri = posterStr?.let { Uri.parse(it) },
                            fallbackIcon = appMatch?.icon
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun loadTvPreviewChannels(): Map<String, List<RecommendationItem>> {
        val grouped = linkedMapOf<String, MutableList<RecommendationItem>>()
        val channelNames = mutableMapOf<Long, Pair<String, String>>()

        try {
            val chProj = arrayOf(
                TvContractCompat.Channels._ID,
                TvContractCompat.Channels.COLUMN_DISPLAY_NAME,
                TvContractCompat.Channels.COLUMN_PACKAGE_NAME
            )
            contentResolver.query(TvContractCompat.Channels.CONTENT_URI, chProj, null, null, null)?.use { c ->
                val idIdx = c.getColumnIndex(TvContractCompat.Channels._ID)
                val nameIdx = c.getColumnIndex(TvContractCompat.Channels.COLUMN_DISPLAY_NAME)
                val pkgIdx = c.getColumnIndex(TvContractCompat.Channels.COLUMN_PACKAGE_NAME)
                while (c.moveToNext()) {
                    val id = if (idIdx >= 0) c.getLong(idIdx) else continue
                    val chName = if (nameIdx >= 0) c.getString(nameIdx) ?: "" else ""
                    val pkg = if (pkgIdx >= 0) c.getString(pkgIdx) ?: "" else ""
                    val appLabel = allApps.find { it.packageName == pkg }?.label ?: pkg.substringAfterLast(".")
                    val fullTitle = if (chName.isNotBlank() && !chName.equals(appLabel, true)) "$appLabel • $chName" else appLabel
                    channelNames[id] = fullTitle to pkg
                }
            }

            val progProj = arrayOf(
                TvContractCompat.PreviewPrograms.COLUMN_CHANNEL_ID,
                TvContractCompat.PreviewPrograms.COLUMN_TITLE,
                TvContractCompat.PreviewPrograms.COLUMN_SHORT_DESCRIPTION,
                TvContractCompat.PreviewPrograms.COLUMN_INTENT_URI,
                TvContractCompat.PreviewPrograms.COLUMN_POSTER_ART_URI,
                TvContractCompat.PreviewPrograms.COLUMN_THUMBNAIL_URI
            )
            contentResolver.query(TvContractCompat.PreviewPrograms.CONTENT_URI, progProj, null, null, null)?.use { c ->
                val chIdIdx = c.getColumnIndex(TvContractCompat.PreviewPrograms.COLUMN_CHANNEL_ID)
                val tIdx = c.getColumnIndex(TvContractCompat.PreviewPrograms.COLUMN_TITLE)
                val dIdx = c.getColumnIndex(TvContractCompat.PreviewPrograms.COLUMN_SHORT_DESCRIPTION)
                val iIdx = c.getColumnIndex(TvContractCompat.PreviewPrograms.COLUMN_INTENT_URI)
                val pIdx = c.getColumnIndex(TvContractCompat.PreviewPrograms.COLUMN_POSTER_ART_URI)
                val thIdx = c.getColumnIndex(TvContractCompat.PreviewPrograms.COLUMN_THUMBNAIL_URI)

                while (c.moveToNext()) {
                    val chId = if (chIdIdx >= 0) c.getLong(chIdIdx) else continue
                    val info = channelNames[chId] ?: continue
                    val title = if (tIdx >= 0) c.getString(tIdx) ?: continue else continue
                    val desc = if (dIdx >= 0) c.getString(dIdx) ?: "" else ""
                    val intentStr = if (iIdx >= 0) c.getString(iIdx) else null
                    val posterStr = (if (pIdx >= 0) c.getString(pIdx) else null) ?: (if (thIdx >= 0) c.getString(thIdx) else null)

                    val appMatch = allApps.find { it.packageName == info.second }
                    val list = grouped.getOrPut(info.first) { mutableListOf() }
                    if (list.size < 15) {
                        list.add(
                            RecommendationItem(
                                title = title,
                                                                subtitle = if (desc.isNotBlank()) desc else info.first,
                                appBadge = (appMatch?.label ?: info.first).uppercase(),
                                packageName = info.second,
                                deepLinkUri = intentStr?.let { Uri.parse(it) },
                                posterUri = posterStr?.let { Uri.parse(it) },
                                fallbackIcon = appMatch?.icon
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }
        return grouped
    }

    private fun buildFallbackSuggestions(): List<RecommendationItem> {
        val list = mutableListOf<RecommendationItem>()
        val catalog = listOf(
            Triple("nuvio", "Nuvio • Continuar & Ao Vivo", "Séries, filmes dublados e canais ao vivo"),
            Triple("globo", "Globoplay • Assista ao Vivo", "Agora na Globo, novelas e esportes"),
            Triple("mercado", "Mercado Play • Filmes & Séries", "Catálogo gratuito em alta definição"),
            Triple("youtube", "YouTube • Inscrições & Em Alta", "Vídeos recomendados e transmissões"),
            Triple("browsehere", "BrowseHere • Navegador Web", "Séries, animes e sites na TV"),
            Triple("stremio", "Stremio • Cinema em Casa", "Estreias em 4K e lançamentos")
        )
        for ((key, title, sub) in catalog) {
            val app = allApps.find { (it.label + it.packageName).lowercase().contains(key) } ?: continue
            list.add(RecommendationItem(title, sub, app.label.uppercase(), app.packageName, null, null, app.icon))
        }
        return list
    }

    private fun loadHdmiInputs(): List<HdmiInputItem> {
        val inputs = mutableListOf<HdmiInputItem>()
        try {
            val tvManager = getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
            tvManager?.tvInputList?.forEach { info ->
                val label = info.loadLabel(this)?.toString() ?: ""
                if (label.contains("HDMI", true) || label.contains("AV", true) || info.type == android.media.tv.TvInputInfo.TYPE_HDMI) {
                    inputs.add(HdmiInputItem(label.ifBlank { "HDMI" }, "Entrada Externa TCL", info.id, "🔌"))
                }
            }
        } catch (_: Exception) {
        }
        if (inputs.isEmpty()) {
            inputs.add(HdmiInputItem("HDMI 1", "Console / TV Box", null, "🔌"))
            inputs.add(HdmiInputItem("HDMI 2", "Dispositivo Externo", null, "🔌"))
            inputs.add(HdmiInputItem("HDMI 3 (eARC)", "Soundbar / Receiver", null, "🔊"))
            inputs.add(HdmiInputItem("AV", "Entrada Composta", null, "📺"))
        }
        return inputs
    }

    private fun openHdmiInput(item: HdmiInputItem) {
        try {
            if (item.inputId != null) {
                val uri = TvContract.buildChannelUriForPassthroughInput(item.inputId)
                startActivity(Intent(Intent.ACTION_VIEW, uri))
                return
            }
            startActivity(Intent("android.settings.INPUT_SOURCE_SETTINGS"))
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "Use o botão Input do controle TCL para ${item.title}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openRecommendation(item: RecommendationItem) {
        try {
            if (item.deepLinkUri != null) {
                startActivity(Intent.parseUri(item.deepLinkUri.toString(), Intent.URI_INTENT_SCHEME))
                return
            }
        } catch (_: Exception) {
        }
        val launch = packageManager.getLeanbackLaunchIntentForPackage(item.packageName)
            ?: packageManager.getLaunchIntentForPackage(item.packageName)
        launch?.let { startActivity(it) }
    }

    private fun optimizeRam() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memBefore = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memBefore)
        am.runningAppProcesses?.forEach { proc -> proc.pkgList?.forEach { pkg -> if (pkg != packageName) am.killBackgroundProcesses(pkg) } }
        allApps.forEach { if (it.packageName != packageName) am.killBackgroundProcesses(it.packageName) }
        val memAfter = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memAfter)
        val freedMb = (memAfter.availMem - memBefore.availMem).coerceAtLeast(0L) / (1024 * 1024)
        val availMb = memAfter.availMem / (1024 * 1024)
        updateHeroBanner("OTIMIZAÇÃO • RAM LIVRE: ${availMb} MB", "Memória RAM Otimizada!", if (freedMb > 0) "${freedMb} MB liberados." else "${availMb} MB livres.", null, "#0D3B4C")
        Toast.makeText(this, "RAM otimizada! Livre: ${availMb} MB", Toast.LENGTH_SHORT).show()
    }

    private fun loadInstalledApps(): List<AppInfo> {
        val pm = packageManager
        val appMap = linkedMapOf<String, AppInfo>()
        val sportsKeywords = listOf("youtube", "globo", "premiere", "star", "espn", "disney", "paramount", "max", "hbo", "prime", "netflix", "stremio", "nuvio", "iptv", "pluto", "tnt", "caze", "sport", "futebol", "dazn")
        val gameKeywords = listOf("game", "jogo", "efootball", "pes", "fifa", "retroarch", "ppsspp", "dolphin", "xbox", "geforce", "steam", "asphalt", "beach", "mario")

        val installedApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }
        for (appInfo in installedApps) {
            val pkg = appInfo.packageName
            if (pkg == packageName || appMap.containsKey(pkg)) continue
            val launchIntent = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg) ?: continue
            val label = pm.getApplicationLabel(appInfo).toString()
            val icon = pm.getApplicationIcon(appInfo)
            @Suppress("DEPRECATION")
            val flagGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            val catGame = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo.category == ApplicationInfo.CATEGORY_GAME
            val lowerName = (label + pkg).lowercase()
            appMap[pkg] = AppInfo(label, pkg, icon, flagGame || catGame || gameKeywords.any { lowerName.contains(it) }, sportsKeywords.any { lowerName.contains(it) })
        }
        return appMap.values.sortedBy { it.label.lowercase() }
    }

    inner class ChannelRowsAdapter(private val rows: List<ChannelRow>) : RecyclerView.Adapter<ChannelRowsAdapter.RowHolder>() {
        inner class RowHolder(v: View) : RecyclerView.ViewHolder(v) {
            val title: TextView = v.findViewById(R.id.rowTitle)
            val recycler: RecyclerView = v.findViewById(R.id.rowRecycler)
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            RowHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_channel_row, parent, false))

        override fun onBindViewHolder(holder: RowHolder, position: Int) {
            holder.recycler.layoutManager = LinearLayoutManager(holder.itemView.context, LinearLayoutManager.HORIZONTAL, false)
            when (val row = rows[position]) {
                is ChannelRow.AppsRow -> {
                    holder.title.text = row.title
                    holder.recycler.adapter = AppAdapter(row.apps)
                }
                is ChannelRow.ProgramsRow -> {
                    holder.title.text = row.title
                    holder.recycler.adapter = ProgramAdapter(row.items)
                }
                is ChannelRow.HdmiRow -> {
                    holder.title.text = row.title
                    holder.recycler.adapter = HdmiAdapter(row.inputs)
                }
            }
        }
        override fun getItemCount() = rows.size
    }

    inner class ProgramAdapter(private val items: List<RecommendationItem>) : RecyclerView.Adapter<ProgramAdapter.Holder>() {
        inner class Holder(v: View) : RecyclerView.ViewHolder(v) {
            val poster: ImageView = v.findViewById(R.id.recPoster)
            val badge: TextView = v.findViewById(R.id.recBadge)
            val title: TextView = v.findViewById(R.id.recTitle)
            val subtitle: TextView = v.findViewById(R.id.recSubtitle)
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_recommendation, parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = items[position]
            holder.badge.text = item.appBadge
            holder.title.text = item.title
            holder.subtitle.text = item.subtitle
            if (item.posterUri != null) {
                holder.poster.setPadding(0, 0, 0, 0)
                holder.poster.scaleType = ImageView.ScaleType.CENTER_CROP
                holder.poster.load(item.posterUri) { crossfade(true) }
            } else {
                holder.poster.setPadding(24, 24, 24, 24)
                holder.poster.scaleType = ImageView.ScaleType.FIT_CENTER
                holder.poster.setImageDrawable(item.fallbackIcon)
            }
            holder.itemView.setOnClickListener { openRecommendation(item) }
            holder.itemView.setOnFocusChangeListener { v, hasFocus ->
                v.animate().scaleX(if (hasFocus) 1.07f else 1.0f).scaleY(if (hasFocus) 1.07f else 1.0f).setDuration(140).start()
                if (hasFocus) {
                    updateHeroBanner("EM DESTAQUE • ${item.appBadge}", item.title, item.subtitle, item.posterUri) { openRecommendation(item) }
                }
            }
        }
        override fun getItemCount() = items.size
    }

            inner class AppAdapter(private val apps: List<AppInfo>) : RecyclerView.Adapter<AppAdapter.Holder>() {
        inner class Holder(v: View) : RecyclerView.ViewHolder(v) {
            val banner: ImageView = v.findViewById(R.id.appBanner)
            val icon: ImageView = v.findViewById(R.id.appIcon)
            val name: TextView = v.findViewById(R.id.appName)
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val app = apps[position]
            holder.name.text = app.label
            holder.banner.visibility = View.GONE
            holder.icon.visibility = View.VISIBLE
            holder.icon.setImageDrawable(app.icon)
            holder.itemView.setOnClickListener {
                val launch = packageManager.getLeanbackLaunchIntentForPackage(app.packageName)
                    ?: packageManager.getLaunchIntentForPackage(app.packageName)
                launch?.let { startActivity(it) }
            }
            holder.itemView.setOnFocusChangeListener { v, hasFocus ->
                v.animate().scaleX(if (hasFocus) 1.12f else 1.0f).scaleY(if (hasFocus) 1.12f else 1.0f).setDuration(140).start()
                if (hasFocus) {
                    updateHeroBanner("APLICATIVO • SAIBAPLUS TV", app.label, "Pressione OK ou Assista agora para abrir ${app.label}.", null) {
                        val launch = packageManager.getLeanbackLaunchIntentForPackage(app.packageName)
                            ?: packageManager.getLaunchIntentForPackage(app.packageName)
                        launch?.let { startActivity(it) }
                    }
                }
            }
        }
        override fun getItemCount() = apps.size
    }

    inner class HdmiAdapter(private val inputs: List<HdmiInputItem>) : RecyclerView.Adapter<HdmiAdapter.Holder>() {
        inner class Holder(v: View) : RecyclerView.ViewHolder(v) {
            val icon: TextView = v.findViewById(R.id.hdmiIcon)
            val title: TextView = v.findViewById(R.id.hdmiTitle)
            val subtitle: TextView = v.findViewById(R.id.hdmiSubtitle)
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_hdmi, parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = inputs[position]
            holder.icon.text = item.iconEmoji
            holder.title.text = item.title
            holder.subtitle.text = item.subtitle
            holder.itemView.setOnClickListener { openHdmiInput(item) }
            holder.itemView.setOnFocusChangeListener { v, hasFocus ->
                v.animate().scaleX(if (hasFocus) 1.07f else 1.0f).scaleY(if (hasFocus) 1.07f else 1.0f).setDuration(140).start()
                if (hasFocus) {
                    updateHeroBanner("ENTRADA DE VÍDEO • TCL TV", item.title, item.subtitle, null, "#1E2430") { openHdmiInput(item) }
                }
            }
        }
        override fun getItemCount() = inputs.size
    }
}
                       

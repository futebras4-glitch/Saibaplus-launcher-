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
        btnSettings.setOnClickListener { startActivity(Intent(Settings.ACTION_SETTINGS)) }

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
        val imgBase = "https://" + "images." + "unsplash" + ".com/"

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
                val tvApp = allApps.find {
                    val s = (it.label + it.packageName).lowercase()
                    !s.contains("globo") && (s.contains("live tv") || s.contains("tv ao vivo") || s.contains("dtv") || it.packageName == "com.tcl.tv" || it.packageName.contains("tvcenter"))
                }
                val tclChannelApp = allApps.find {
                    val s = (it.label + it.packageName).lowercase()
                    s.contains("tcl channel") || s.contains("tvplus") || s.contains("tcl.channel")
                }
                val nuvioApp = allApps.find {
                    (it.label + it.packageName).lowercase().contains("nuvio")
                }

                val liveShortcuts = listOf(
                    RecommendationItem(
                        title = "TV Aberta • Antena Digital (DTV)",
                        subtitle = "Canais Locais HD • Sintonizador TCL",
                        appBadge = "TV ABERTA",
                        packageName = tvApp?.packageName ?: "com.tcl.tv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("${imgBase}photo-1593784991095-a205069470b6?w=800"),
                        fallbackIcon = tvApp?.icon
                    ),
                    RecommendationItem(
                        title = "TCL Channel • TV Grátis",
                        subtitle = "Canais Ao Vivo Gratuitos TCL",
                        appBadge = "TCL CHANNEL",
                        packageName = tclChannelApp?.packageName ?: "com.tcl.channel",
                        deepLinkUri = null,
                        posterUri = Uri.parse("${imgBase}photo-1522869635100-9f4c5e86aa37?w=800"),
                        fallbackIcon = tclChannelApp?.icon
                    ),
                    RecommendationItem(
                        title = "Nuvio + IPTV • Canais Ao Vivo",
                        subtitle = "Grade Completa de TV & Esportes Ao Vivo",
                        appBadge = "NUVIO IPTV",
                        packageName = nuvioApp?.packageName ?: "com.nuvio.app",
                        deepLinkUri = null,
                        posterUri = Uri.parse("${imgBase}photo-1574375927938-d5a98e8ffe85?w=800"),
                        fallbackIcon = nuvioApp?.icon
                    )
                )
                rows.add(ChannelRow.ProgramsRow("TV Ao Vivo • Antena, TCL Channel & Nuvio", liveShortcuts))

                val liveChannels = loadTvPreviewChannels().filterKeys {
                    val k = it.lowercase()
                    !k.contains("globo") && (k.contains("tv") || k.contains("live") || k.contains("vivo") || k.contains("tcl") || k.contains("nuvio"))
                }
                for ((title, items) in liveChannels) {
                    rows.add(ChannelRow.ProgramsRow(title, items))
                }

                updateHeroBanner(
                    badge = "TV AO VIVO • ANTENA, TCL CHANNEL & NUVIO",
                    title = "TV Aberta (DTV), TCL Channel & Nuvio + IPTV",
                    subtitle = "Acesse os canais da antena, programação gratuita TCL e sua grade IPTV",
                    posterUri = Uri.parse("${imgBase}photo-1593784991095-a205069470b6?w=1280"),
                    bgColor = "#0D2B45"
                ) { openRecommendation(liveShortcuts.first()) }
            }

            }

            "MOVIES" -> {
                val movieCards = listOf(
                    RecommendationItem(
                        title = "Catálogo de Filmes • Nuvio",
                        subtitle = "Lançamentos & Clássicos Dublados PT-BR",
                        appBadge = "NUVIO FILMES",
                        packageName = "com.nuvio.tv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("${imgBase}photo-1536440136628-849c177e76a1?w=800"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "Filmes Grátis • Mercado Play",
                        subtitle = "Cinema Gratuito sem Assinatura",
                        appBadge = "GRÁTIS",
                        packageName = "com.mercadolibre.android.tv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("${imgBase}photo-1489599849927-2ee91cede3ba?w=800"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "Filmes Completos • YouTube",
                        subtitle = "Seleção Oficial Gratuita Dublada",
                        appBadge = "YOUTUBE",
                        packageName = "com.google.android.youtube.tv",
                        deepLinkUri = Uri.parse("https://" + "www.youtube" + ".com/results?search_query=filmes+completos+dublados+hd"),
                        posterUri = Uri.parse("${imgBase}photo-1440404653325-ab127d49abc1?w=800"),
                        fallbackIcon = null
                    )
                )
                rows.add(ChannelRow.ProgramsRow("Carregando Filmes em Alta...", movieCards))

                updateHeroBanner(
                    badge = "CINEMA EM CASA • 4K HDR",
                    title = "Filmes Dublados & Lançamentos",
                    subtitle = "Abra direto seus filmes no Nuvio, Mercado Play e plataformas instaladas",
                    posterUri = Uri.parse("${imgBase}photo-1536440136628-849c177e76a1?w=1280"),
                    bgColor = "#2B102F"
                ) { openRecommendation(movieCards.first()) }

                fetchOpenCatalog("movie", "com.nuvio.tv", "FILME HD") { realMovies ->
                    val updatedRows = mutableListOf<ChannelRow>()
                    updatedRows.add(ChannelRow.ProgramsRow("Filmes em Alta • Capas Reais", realMovies))
                    updatedRows.add(ChannelRow.ProgramsRow("Apps de Cinema", movieCards))
                    recyclerChannels.adapter = ChannelRowsAdapter(updatedRows)
                    val top = realMovies.first()
                    updateHeroBanner("FILME EM DESTAQUE • HD", top.title, top.subtitle, top.posterUri, "#2B102F") {
                        openRecommendation(top)
                    }
                }
            }

            "SERIES" -> {
                val seriesCards = listOf(
                    RecommendationItem(
                        title = "Séries em Alta • Nuvio",
                        subtitle = "Temporadas Completas Dubladas",
                        appBadge = "NUVIO SÉRIES",
                        packageName = "com.nuvio.tv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("${imgBase}photo-1522869635100-9f4c5e86aa37?w=800"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "Novelas & Séries • Globoplay",
                        subtitle = "Capítulos Completos e Originais",
                        appBadge = "GLOBOPLAY",
                        packageName = "com.globo.globotv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("${imgBase}photo-1517604931442-7e0c8ed2963c?w=800"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "Séries & Animes • Stremio",
                        subtitle = "Catálogo Completo em Alta Definição",
                        appBadge = "STREMIO",
                        packageName = "com.stremio.one",
                        deepLinkUri = null,
                        posterUri = Uri.parse("${imgBase}photo-1578022761797-b8636ac1773c?w=800"),
                        fallbackIcon = null
                    )
                )
                rows.add(ChannelRow.ProgramsRow("Carregando Séries em Alta...", seriesCards))
                updateHeroBanner(
                    badge = "MARATONA DE SÉRIES",
                    title = "Suas Séries e Novelas Favoritas",
                    subtitle = "Retome exatamente do episódio onde parou no Nuvio, Globoplay e Stremio",
                    posterUri = Uri.parse("${imgBase}photo-1522869635100-9f4c5e86aa37?w=1280"),
                    bgColor = "#14243B"
                ) { openRecommendation(seriesCards.first()) }

                fetchOpenCatalog("series", "com.nuvio.tv", "SÉRIE HD") { realSeries ->
                    val updatedRows = mutableListOf<ChannelRow>()
                    updatedRows.add(ChannelRow.ProgramsRow("Séries em Alta • Capas Reais", realSeries))
                    updatedRows.add(ChannelRow.ProgramsRow("Apps de Séries & Novelas", seriesCards))
                    recyclerChannels.adapter = ChannelRowsAdapter(updatedRows)
                    val top = realSeries.first()
                    updateHeroBanner("SÉRIE EM DESTAQUE • HD", top.title, top.subtitle, top.posterUri, "#14243B") {
                        openRecommendation(top)
                    }
                }
            }

            "TVSHOWS" -> {
                val tvShowCards = listOf(
                    RecommendationItem(
                        title = "Reality Shows Internacionais • Nuvio",
                        subtitle = "Episódios Dublados & Legendados",
                        appBadge = "REALITY",
                        packageName = "com.nuvio.tv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("${imgBase}photo-1598899134739-24c46f58b8c0?w=800"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "Programas de Auditório & Variedades",
                        subtitle = "Globoplay • Melhores Momentos",
                        appBadge = "VARIEDADES",
                        packageName = "com.globo.globotv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("${imgBase}photo-1516280440614-37939bbacd81?w=800"),
                        fallbackIcon = null
                    )
                )
                rows.add(ChannelRow.ProgramsRow("Programas de TV, Reality & Variedades", tvShowCards))
                updateHeroBanner(
                    badge = "PROGRAMAS DE TV & REALITY",
                    title = "Reality Shows, Auditório & Entretenimento",
                    subtitle = "Assista aos principais programas da TV brasileira e reality shows",
                    posterUri = Uri.parse("${imgBase}photo-1598899134739-24c46f58b8c0?w=1280"),
                    bgColor = "#2E1C0B"
                ) { openRecommendation(tvShowCards.first()) }
            }
            "FOOTBALL" -> {
                val todayMatchesCards = listOf(
                    RecommendationItem(
                        title = "Jogos de Hoje • Brasileirão & Copa",
                        subtitle = "Transmissão Ao Vivo • Globoplay / Premiere",
                        appBadge = "HOJE AO VIVO",
                        packageName = "com.globo.globotv",
                        deepLinkUri = Uri.parse("https://" + "globoplay.globo" + ".com/agora-na-tv/"),
                        posterUri = Uri.parse("${imgBase}photo-1574629810360-7efbbe195018?w=800"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "Champions League & Ligas Europeias",
                        subtitle = "Partidas do Dia • Nuvio Esportes",
                        appBadge = "EUROPA",
                        packageName = "com.nuvio.tv",
                        deepLinkUri = null,
                        posterUri = Uri.parse("${imgBase}photo-1522778119026-d647f0596c20?w=800"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "CazéTV & Transmissões Gratuitas",
                        subtitle = "Jogos Ao Vivo no YouTube",
                        appBadge = "GRÁTIS HD",
                        packageName = "com.google.android.youtube.tv",
                        deepLinkUri = Uri.parse("https://" + "www.youtube" + ".com/@CazeTV/streams"),
                        posterUri = Uri.parse("${imgBase}photo-1508098682722-e99c43a406b2?w=800"),
                        fallbackIcon = null
                    )
                )
                rows.add(ChannelRow.ProgramsRow("Jogos do Dia • Principais Ligas", todayMatchesCards))
                val sports = allApps.filter { it.isFootballOrMedia }
                rows.add(ChannelRow.AppsRow("Apps de Futebol & Transmissão", if (sports.isNotEmpty()) sports else allApps))
                updateHeroBanner(
                    badge = "ARENA FUTEBOL • JOGOS DO DIA",
                    title = "Brasileirão, Libertadores & Champions League",
                    subtitle = "Clique direto na partida para abrir a transmissão ao vivo na sua TV",
                    posterUri = Uri.parse("${imgBase}photo-1574629810360-7efbbe195018?w=1280"),
                    bgColor = "#0B3B1E"
                ) { openRecommendation(todayMatchesCards.first()) }
            }

            "GAMES" -> {
                val gamePassCards = listOf(
                    RecommendationItem(
                        title = "Xbox Cloud Gaming (Game Pass)",
                        subtitle = "Jogar Direto na Nuvem pela TV",
                        appBadge = "GAME PASS",
                        packageName = "com.tcl.browser",
                        deepLinkUri = Uri.parse("https://" + "www.xbox" + ".com/pt-BR/play"),
                        posterUri = Uri.parse("${imgBase}photo-1605901309584-818e25960a8f?w=800"),
                        fallbackIcon = null
                    ),
                    RecommendationItem(
                        title = "EA Sports FC / eFootball • Cloud",
                        subtitle = "Abrir Direto no Xbox Cloud",
                        appBadge = "FUTEBOL CLOUD",
                        packageName = "com.tcl.browser",
                        deepLinkUri = Uri.parse("https://" + "www.xbox" + ".com/pt-BR/play/games/ea-sports-fc-24/9PJ25077C1V9"),
                        posterUri = Uri.parse("${imgBase}photo-1511512578047-dfb367046420?w=800"),
                        fallbackIcon = null
                    )
                )
                rows.add(ChannelRow.ProgramsRow("Xbox Game Pass Nativo • Cloud Gaming", gamePassCards))
                val games = allApps.filter { it.isGame }
                if (games.isNotEmpty()) {
                    rows.add(ChannelRow.AppsRow("Jogos Instalados na TV", games))
                }
                rows.add(ChannelRow.HdmiRow("Consoles & Entradas HDMI", loadHdmiInputs()))
                updateHeroBanner(
                    badge = "MODO JOGO • XBOX GAME PASS",
                    title = "Xbox Cloud Gaming & Consoles HDMI",
                    subtitle = "Inicie jogos do Game Pass direto pela nuvem ou alterne para o seu console",
                    posterUri = Uri.parse("${imgBase}photo-1605901309584-818e25960a8f?w=1280"),
                    bgColor = "#104A1A"
                ) { openRecommendation(gamePassCards.first()) }
            }

            "APPS" -> {
                rows.add(ChannelRow.AppsRow("Todos os Aplicativos (${allApps.size})", allApps))
                rows.add(ChannelRow.HdmiRow("Entradas da TV & HDMI", loadHdmiInputs()))
                updateHeroBanner(
                    badge = "BIBLIOTECA COMPLETA",
                    title = "Todos os Aplicativos",
                    subtitle = "Lista completa dos aplicativos instalados na sua TV TCL",
                    posterUri = null,
                    bgColor = "#1A264C"
                )
            }
        }

        recyclerChannels.adapter = ChannelRowsAdapter(rows)
    }

                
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
               try { TvContractCompat.requestChannelBrowsable(this, id) } catch (_: Exception) {}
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
        data class SuggestionEntry(val key: String, val title: String, val sub: String, val img: String)
                val base = "https://" + "images." + "unsplash" + ".com/"
        val catalog = listOf(

            SuggestionEntry("nuvio", "Nuvio • Filmes & Séries Dublados", "Continuar assistindo & Ao Vivo", "${base}photo-1536440136628-849c177e76a1?w=800"),
            SuggestionEntry("globo", "Globoplay • Novelas & Ao Vivo", "Agora na Globo, séries e esportes", "${base}photo-1522869635100-9f4c5e86aa37?w=800"),
            SuggestionEntry("mercado", "Mercado Play • Cinema Grátis", "Filmes e séries gratuitos em HD", "${base}photo-1489599849927-2ee91cede3ba?w=800"),
            SuggestionEntry("youtube", "YouTube • SaibaPlus & Tech", "Vídeos recomendados e transmissões", "${base}photo-1611162617474-5b21e879e113?w=800"),
            SuggestionEntry("browsehere", "BrowseHere • Web & Cloud Gaming", "Séries, animes e Xbox Cloud na TV", "${base}photo-1605901309584-818e25960a8f?w=800"),
            SuggestionEntry("stremio", "Stremio • Catálogo 4K HDR", "Estreias e lançamentos em alta definição", "${base}photo-1578022761797-b8636ac1773c?w=800")
        )


        for (entry in catalog) {
            val app = allApps.find { (it.label + it.packageName).lowercase().contains(entry.key) } ?: continue
            list.add(
                RecommendationItem(
                    title = entry.title,
                    subtitle = entry.sub,
                    appBadge = app.label.uppercase(),
                    packageName = app.packageName,
                    deepLinkUri = null,
                    posterUri = Uri.parse(entry.img),
                    fallbackIcon = app.icon
                )
            )
        }
        return list
    }

    private fun fetchOpenCatalog(type: String, targetPkg: String, badge: String, onResult: (List<RecommendationItem>) -> Unit) {
        Thread {
            try {
                val host = "v3-cinemeta." + "strem" + ".io"
                val urlStr = "https://$host/catalog/$type/top.json"
                val jsonStr = java.net.URL(urlStr).readText()
                val metas = org.json.JSONObject(jsonStr).getJSONArray("metas")
                val items = mutableListOf<RecommendationItem>()
                val fallbackApp = allApps.find { it.packageName.contains("nuvio") || it.packageName.contains("stremio") }

                for (i in 0 until minOf(metas.length(), 15)) {
                    val obj = metas.getJSONObject(i)
                    val title = obj.optString("name")
                    val year = obj.optString("releaseInfo")
                    val imdbId = obj.optString("id")
                    val bgUrl = obj.optString("background").ifBlank { obj.optString("poster") }
                    if (title.isNotBlank() && bgUrl.startsWith("http")) {
                        items.add(
                            RecommendationItem(
                                title = title,
                                subtitle = if (year.isNotBlank()) "$year • Abrir Direto" else "Assistir Agora",
                                appBadge = badge,
                                packageName = fallbackApp?.packageName ?: targetPkg,
                                deepLinkUri = Uri.parse("stremio:///detail/$type/$imdbId"),
                                posterUri = Uri.parse(bgUrl),
                                fallbackIcon = fallbackApp?.icon
                            )
                        )
                    }
                }
                if (items.isNotEmpty()) {
                    runOnUiThread { onResult(items) }
                }
            } catch (_: Exception) {}
        }.start()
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
                val intent = Intent.parseUri(item.deepLinkUri.toString(), Intent.URI_INTENT_SCHEME).apply {
                    setPackage(item.packageName)
                }
                startActivity(intent)
                return
            }
        } catch (_: Exception) {
            try {
                if (item.deepLinkUri != null) {
                    startActivity(Intent(Intent.ACTION_VIEW, item.deepLinkUri))
                    return
                }
            } catch (_: Exception) {}
        }
        val launch = packageManager.getLeanbackLaunchIntentForPackage(item.packageName)
            ?: packageManager.getLaunchIntentForPackage(item.packageName)
        if (launch != null) {
            startActivity(launch)
        } else if (item.packageName == "com.tcl.tv") {
            val firstTvInput = loadHdmiInputs().firstOrNull()
            if (firstTvInput != null) openHdmiInput(firstTvInput)
        } else {
            Toast.makeText(this, "App não encontrado: ${item.title}", Toast.LENGTH_SHORT).show()
        }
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
                holder.poster.load(item.posterUri) {
                    crossfade(true)
                    error(android.R.drawable.ic_menu_gallery)
                }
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
                       

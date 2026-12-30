package com.saibaplus.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Drawable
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

data class HeroBannerSlide(
    val badge: String,
    val title: String,
    val subtitle: String,
    val bgColor: String,
    val targetPackage: String
)

class MainActivity : AppCompatActivity() {

    private lateinit var recyclerApps: RecyclerView
    private lateinit var recyclerRecommendations: RecyclerView
    private lateinit var heroAmbientBg: View
    private lateinit var heroBadge: TextView
    private lateinit var heroTitle: TextView
    private lateinit var heroSubtitle: TextView
    private lateinit var sectionTitle: TextView
    private lateinit var recSectionTitle: TextView

    private lateinit var tabHome: TextView
    private lateinit var tabFootball: TextView
    private lateinit var tabGames: TextView
    private lateinit var tabApps: TextView

    private var allApps: List<AppInfo> = emptyList()
    private val bannerHandler = Handler(Looper.getMainLooper())
    private var bannerIndex = 0

    private val heroSlides = listOf(
        HeroBannerSlide(
            badge = "DESTAQUE • NUVIO STREAMING",
            title = "Filmes & Séries Dublados",
            subtitle = "Continue de onde parou ou explore seus catálogos no Nuvio.",
            bgColor = "#1A264C",
            targetPackage = "nuvio"
        ),
        HeroBannerSlide(
            badge = "AO VIVO • ESPORTES & FUTEBOL",
            title = "Transmissões & Jogos do Dia",
            subtitle = "Acesse rapidamente Globoplay, Premiere, YouTube e canais esportivos.",
            bgColor = "#0F3D24",
            targetPackage = "globo"
        ),
        HeroBannerSlide(
            badge = "CINEMA EM CASA • STREMIO",
            title = "Estreias em 4K & HDR",
            subtitle = "Seus addons favoritos reunidos com carregamento rápido na TCL TV.",
            bgColor = "#2B194D",
            targetPackage = "stremio"
        ),
        HeroBannerSlide(
            badge = "EM ALTA • YOUTUBE TV",
            title = "Vídeos, Tutoriais & Ao Vivo",
            subtitle = "Assista aos seus canais inscritos e transmissões em alta definição.",
            bgColor = "#3D141C",
            targetPackage = "youtube"
        )
    )

    private val bannerRunnable = object : Runnable {
        override fun run() {
            if (heroSlides.isNotEmpty()) {
                val slide = heroSlides[bannerIndex % heroSlides.size]
                heroAmbientBg.setBackgroundColor(Color.parseColor(slide.bgColor))
                heroBadge.text = "${slide.badge}  (${(bannerIndex % heroSlides.size) + 1}/${heroSlides.size})"
                heroTitle.text = slide.title
                heroSubtitle.text = slide.subtitle
                bannerIndex++
            }
            bannerHandler.postDelayed(this, 6000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        recyclerApps = findViewById(R.id.recyclerApps)
        recyclerRecommendations = findViewById(R.id.recyclerRecommendations)
        heroAmbientBg = findViewById(R.id.heroAmbientBg)
        heroBadge = findViewById(R.id.heroBadge)
        heroTitle = findViewById(R.id.heroTitle)
        heroSubtitle = findViewById(R.id.heroSubtitle)
        sectionTitle = findViewById(R.id.sectionTitle)
        recSectionTitle = findViewById(R.id.recSectionTitle)

        tabHome = findViewById(R.id.tabHome)
        tabFootball = findViewById(R.id.tabFootball)
        tabGames = findViewById(R.id.tabGames)
        tabApps = findViewById(R.id.tabApps)

        val btnCleanRam = findViewById<TextView>(R.id.btnCleanRam)
        setupTabFocusColors(btnCleanRam)
        btnCleanRam.setOnClickListener { optimizeRam() }

        val btnSettings = findViewById<TextView>(R.id.btnSettings)
        setupTabFocusColors(btnSettings)
        btnSettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }

        recyclerRecommendations.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        recyclerApps.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)

        allApps = loadInstalledApps()
        loadRecommendationsAndWatchNext()
        setupTabs()
        selectTab("HOME")
        tabHome.requestFocus()
        bannerHandler.post(bannerRunnable)
    }

    override fun onDestroy() {
        super.onDestroy()
        bannerHandler.removeCallbacks(bannerRunnable)
    }

    private fun setupTabs() {
        val tabs = listOf(
            tabHome to "HOME",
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

    private fun setupTabFocusColors(view: TextView) {
        view.setOnFocusChangeListener { _, hasFocus ->
            view.setTextColor(if (hasFocus) Color.BLACK else Color.WHITE)
        }
    }

    private fun selectTab(tab: String) {
        tabHome.isSelected = (tab == "HOME")
        tabFootball.isSelected = (tab == "FOOTBALL")
        tabGames.isSelected = (tab == "GAMES")
        tabApps.isSelected = (tab == "APPS")

        when (tab) {
            "HOME" -> {
                sectionTitle.text = "Seus Aplicativos"
                val junk = listOf("quick panel", "t-exhibition", "t-solo", "passive", "user center", "tcl channel", "demo", "manual")
                val priority = listOf("nuvio", "stremio", "youtube", "globoplay", "premiere", "prime", "netflix", "disney", "max", "star", "spotify")

                val cleanHome = allApps
                    .filterNot { app -> junk.any { (app.label + app.packageName).lowercase().contains(it) } }
                    .sortedBy { app ->
                        val idx = priority.indexOfFirst { (app.label + app.packageName).lowercase().contains(it) }
                        if (idx != -1) idx else 999
                    }
                updateGrid(if (cleanHome.isNotEmpty()) cleanHome else allApps)
            }
            "FOOTBALL" -> {
                heroAmbientBg.setBackgroundColor(Color.parseColor("#0F3D24"))
                heroBadge.text = "ARENA FUTEBOL • AO VIVO"
                heroTitle.text = "Transmissões & Esportes"
                heroSubtitle.text = "Abra rapidamente YouTube, Globoplay, Premiere, Star+, Stremio, Nuvio e esportes."
                sectionTitle.text = "Apps de Futebol & Transmissão"
                val sports = allApps.filter { it.isFootballOrMedia }
                updateGrid(if (sports.isNotEmpty()) sports else allApps)
            }
            "GAMES" -> {
                heroAmbientBg.setBackgroundColor(Color.parseColor("#2B194D"))
                heroBadge.text = "MODO JOGO • ANDROID TV"
                heroTitle.text = "Central de Jogos"
                heroSubtitle.text = "Todos os seus jogos e emuladores instalados reunidos em um só lugar."
                sectionTitle.text = "Jogos Instalados"
                val games = allApps.filter { it.isGame }
                updateGrid(if (games.isNotEmpty()) games else allApps)
            }
            "APPS" -> {
                heroAmbientBg.setBackgroundColor(Color.parseColor("#1E2430"))
                heroBadge.text = "BIBLIOTECA COMPLETA"
                heroTitle.text = "Todos os Aplicativos"
                heroSubtitle.text = "Lista completa dos aplicativos instalados na sua televisão."
                sectionTitle.text = "Todos os Apps (${allApps.size})"
                updateGrid(allApps)
            }
        }
    }
    private fun loadRecommendationsAndWatchNext() {
        val items = mutableListOf<RecommendationItem>()

        // 1. Tenta ler a fila oficial "Continuar Assistindo" (Nuvio, Stremio, Prime, etc.)
        try {
            val projection = arrayOf(
                TvContractCompat.WatchNextPrograms.COLUMN_TITLE,
                TvContractCompat.WatchNextPrograms.COLUMN_EPISODE_TITLE,
                TvContractCompat.WatchNextPrograms.COLUMN_PACKAGE_NAME,
                TvContractCompat.WatchNextPrograms.COLUMN_INTENT_URI,
                TvContractCompat.WatchNextPrograms.COLUMN_POSTER_ART_URI
            )
            contentResolver.query(
                TvContractCompat.WatchNextPrograms.CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val titleIdx = cursor.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_TITLE)
                val epIdx = cursor.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_EPISODE_TITLE)
                val pkgIdx = cursor.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_PACKAGE_NAME)
                val intentIdx = cursor.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_INTENT_URI)
                val posterIdx = cursor.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_POSTER_ART_URI)

                while (cursor.moveToNext()) {
                    val title = if (titleIdx >= 0) cursor.getString(titleIdx) ?: "Continuar assistindo" else "Continuar assistindo"
                    val ep = if (epIdx >= 0) cursor.getString(epIdx) else null
                    val pkg = if (pkgIdx >= 0) cursor.getString(pkgIdx) ?: "" else ""
                    val intentStr = if (intentIdx >= 0) cursor.getString(intentIdx) else null
                    val posterStr = if (posterIdx >= 0) cursor.getString(posterIdx) else null

                    val appMatch = allApps.find { it.packageName == pkg }
                    val appName = appMatch?.label ?: pkg.substringAfterLast(".").uppercase()

                    items.add(
                        RecommendationItem(
                            title = title,
                            subtitle = if (!ep.isNullOrBlank()) ep else "Continuar em $appName",
                            appBadge = appName.uppercase(),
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

        // 2. Completa com sugestões inteligentes dos seus apps instalados (Nuvio, Stremio, YouTube, etc.)
        val featuredSuggestions = listOf(
            Triple("nuvio", "Continuar no Nuvio", "Séries, filmes e catálogos dublados"),
            Triple("stremio", "Explorar no Stremio", "Filmes em 4K e lançamentos"),
            Triple("youtube", "Recomendados no YouTube", "Vídeos em alta e canais inscritos"),
            Triple("globo", "Ao Vivo no Globoplay", "Programação, novelas e esportes"),
            Triple("prime", "Destaques Prime Video", "Séries originais e cinema"),
            Triple("netflix", "Em Alta na Netflix", "Top 10 filmes e séries hoje")
        )

        for ((keyword, sugTitle, sugSub) in featuredSuggestions) {
            val app = allApps.find { (it.label + it.packageName).lowercase().contains(keyword) }
            if (app != null && items.none { it.packageName == app.packageName && it.title == sugTitle }) {
                items.add(
                    RecommendationItem(
                        title = sugTitle,
                        subtitle = sugSub,
                        appBadge = app.label.uppercase(),
                        packageName = app.packageName,
                        deepLinkUri = null,
                        posterUri = null,
                        fallbackIcon = app.icon
                    )
                )
            }
        }

        recSectionTitle.text = if (items.any { it.deepLinkUri != null || it.posterUri != null }) {
            "Continuar assistindo & Sugestões"
        } else {
            "Sugestões para você"
        }

        recyclerRecommendations.adapter = RecommendationAdapter(
            items = items,
            onItemClick = { item ->
                try {
                    if (item.deepLinkUri != null) {
                        val intent = Intent.parseUri(item.deepLinkUri.toString(), Intent.URI_INTENT_SCHEME)
                        startActivity(intent)
                        return@RecommendationAdapter
                    }
                } catch (_: Exception) {
                }
                val launch = packageManager.getLeanbackLaunchIntentForPackage(item.packageName)
                    ?: packageManager.getLaunchIntentForPackage(item.packageName)
                launch?.let { startActivity(it) }
            },
            onItemFocused = { item ->
                heroBadge.text = "SUGESTÃO • ${item.appBadge}"
                heroTitle.text = item.title
                heroSubtitle.text = item.subtitle
            }
        )
    }

    private fun optimizeRam() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memBefore = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memBefore)

        am.runningAppProcesses?.forEach { proc ->
            proc.pkgList.forEach { pkg -> if (pkg != packageName) am.killBackgroundProcesses(pkg) }
        }
        allApps.forEach { if (it.packageName != packageName) am.killBackgroundProcesses(it.packageName) }

        val memAfter = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memAfter)

        val freedMb = (memAfter.availMem - memBefore.availMem).coerceAtLeast(0L) / (1024 * 1024)
        val availMb = memAfter.availMem / (1024 * 1024)

        heroAmbientBg.setBackgroundColor(Color.parseColor("#0D3B4C"))
        heroBadge.text = "OTIMIZAÇÃO CONCLUÍDA • RAM LIVRE: ${availMb} MB"
        heroTitle.text = "Memória RAM Otimizada!"
        heroSubtitle.text = if (freedMb > 0) "${freedMb} MB liberados com sucesso." else "Processos encerrados. ${availMb} MB livres."
        Toast.makeText(this, "RAM otimizada! Livre: ${availMb} MB", Toast.LENGTH_SHORT).show()
    }

    private fun updateGrid(list: List<AppInfo>) {
        recyclerApps.adapter = AppAdapter(
            apps = list,
            onAppClick = { app ->
                val intent = packageManager.getLeanbackLaunchIntentForPackage(app.packageName)
                    ?: packageManager.getLaunchIntentForPackage(app.packageName)
                intent?.let { startActivity(it) }
            },
            onAppFocused = { app ->
                heroBadge.text = "APLICATIVO • SAIBAPLUS TV"
                heroTitle.text = app.label
                heroSubtitle.text = "Pressione OK no controle remoto para abrir ${app.label}."
            }
        )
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

            val launchIntent = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
            if (launchIntent == null) continue

            val label = pm.getApplicationLabel(appInfo).toString()
            val icon = pm.getApplicationIcon(appInfo)

            @Suppress("DEPRECATION")
            val flagGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            val catGame = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo.category == ApplicationInfo.CATEGORY_GAME
            val lowerName = (label + pkg).lowercase()

            appMap[pkg] = AppInfo(
                label = label,
                packageName = pkg,
                icon = icon,
                isGame = flagGame || catGame || gameKeywords.any { lowerName.contains(it) },
                isFootballOrMedia = sportsKeywords.any { lowerName.contains(it) }
            )
        }

        return appMap.values.sortedBy { it.label.lowercase() }
    }

    class RecommendationAdapter(
        private val items: List<RecommendationItem>,
        private val onItemClick: (RecommendationItem) -> Unit,
        private val onItemFocused: (RecommendationItem) -> Unit
    ) : RecyclerView.Adapter<RecommendationAdapter.ViewHolder>() {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val poster: ImageView = view.findViewById(R.id.recPoster)
            val badge: TextView = view.findViewById(R.id.recBadge)
            val title: TextView = view.findViewById(R.id.recTitle)
            val subtitle: TextView = view.findViewById(R.id.recSubtitle)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_recommendation, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.badge.text = item.appBadge
            holder.title.text = item.title
            holder.subtitle.text = item.subtitle

            if (item.posterUri != null) {
                try {
                    holder.poster.scaleType = ImageView.ScaleType.CENTER_CROP
                    holder.poster.setImageURI(item.posterUri)
                } catch (_: Exception) {
                    holder.poster.scaleType = ImageView.ScaleType.FIT_CENTER
                    holder.poster.setImageDrawable(item.fallbackIcon)
                }
            } else {
                holder.poster.scaleType = ImageView.ScaleType.FIT_CENTER
                holder.poster.setPadding(28, 28, 28, 28)
                holder.poster.setImageDrawable(item.fallbackIcon)
            }

            holder.itemView.setOnClickListener { onItemClick(item) }
            holder.itemView.setOnFocusChangeListener { v, hasFocus ->
                val scale = if (hasFocus) 1.07f else 1.0f
                v.animate().scaleX(scale).scaleY(scale).setDuration(140).start()
                if (hasFocus) onItemFocused(item)
            }
        }

        override fun getItemCount() = items.size
    }

    class AppAdapter(
        private val apps: List<AppInfo>,
        private val onAppClick: (AppInfo) -> Unit,
        private val onAppFocused: (AppInfo) -> Unit
    ) : RecyclerView.Adapter<AppAdapter.ViewHolder>() {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val banner: ImageView = view.findViewById(R.id.appBanner)
            val icon: ImageView = view.findViewById(R.id.appIcon)
            val name: TextView = view.findViewById(R.id.appName)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val app = apps[position]
            holder.name.text = app.label
            holder.banner.visibility = View.GONE
            holder.icon.visibility = View.VISIBLE
            holder.icon.setImageDrawable(app.icon)

            holder.itemView.setOnClickListener { onAppClick(app) }
            holder.itemView.setOnFocusChangeListener { v, hasFocus ->
                val scale = if (hasFocus) 1.12f else 1.0f
                v.animate().scaleX(scale).scaleY(scale).setDuration(140).start()
                if (hasFocus) onAppFocused(app)
            }
        }

        override fun getItemCount() = apps.size
    }
}

    

package com.saibaplus.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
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

data class AppInfo(
    val label: String,
    val packageName: String,
    val icon: Drawable,
    val banner: Drawable?,
    val isGame: Boolean,
    val isFootballOrMedia: Boolean
)

class MainActivity : AppCompatActivity() {

    private lateinit var recyclerApps: RecyclerView
    private lateinit var heroAmbientBg: View
    private lateinit var heroBadge: TextView
    private lateinit var heroTitle: TextView
    private lateinit var heroSubtitle: TextView
    private lateinit var sectionTitle: TextView

    private lateinit var tabHome: TextView
    private lateinit var tabFootball: TextView
    private lateinit var tabGames: TextView
    private lateinit var tabApps: TextView

    private var allApps: List<AppInfo> = emptyList()
    private var currentTab = "HOME"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        recyclerApps = findViewById(R.id.recyclerApps)
        heroAmbientBg = findViewById(R.id.heroAmbientBg)
        heroBadge = findViewById(R.id.heroBadge)
        heroTitle = findViewById(R.id.heroTitle)
        heroSubtitle = findViewById(R.id.heroSubtitle)
        sectionTitle = findViewById(R.id.sectionTitle)

        tabHome = findViewById(R.id.tabHome)
        tabFootball = findViewById(R.id.tabFootball)
        tabGames = findViewById(R.id.tabGames)
        tabApps = findViewById(R.id.tabApps)

        val btnCleanRam = findViewById<TextView>(R.id.btnCleanRam)
        setupTabFocusColors(btnCleanRam)
        btnCleanRam.setOnClickListener {
            optimizeRam()
        }

        val btnSettings = findViewById<TextView>(R.id.btnSettings)
        btnSettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
        setupTabFocusColors(btnSettings)

        recyclerApps.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)

        allApps = loadInstalledApps()
        setupTabs()
        selectTab("HOME")
        tabHome.requestFocus()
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
                if (hasFocus) {
                    selectTab(tabKey)
                }
            }
        }
    }

    private fun setupTabFocusColors(view: TextView) {
        view.setOnFocusChangeListener { _, hasFocus ->
            view.setTextColor(if (hasFocus) Color.BLACK else Color.WHITE)
        }
    }

    private fun selectTab(tab: String) {
        currentTab = tab
        tabHome.isSelected = (tab == "HOME")
        tabFootball.isSelected = (tab == "FOOTBALL")
        tabGames.isSelected = (tab == "GAMES")
        tabApps.isSelected = (tab == "APPS")

        when (tab) {
            "HOME" -> {
                heroAmbientBg.setBackgroundColor(Color.parseColor("#1A264C"))
                heroBadge.text = "INÍCIO • SAIBAPLUS TV"
                heroTitle.text = "Entretenimento & Streaming"
                heroSubtitle.text = "Acesso rápido e leve aos seus principais aplicativos na TV."
                sectionTitle.text = "Seus Aplicativos"

                val systemJunkKeywords = listOf(
                    "quick panel", "t-exhibition", "t-solo", "passive",
                    "user center", "tcl channel", "demo", "manual"
                )
                val priorityOrder = listOf(
                    "nuvio", "stremio", "youtube", "globoplay", "premiere",
                    "prime", "netflix", "disney", "max", "star", "spotify"
                )

                val cleanHomeApps = allApps
                    .filterNot { app ->
                        val name = (app.label + app.packageName).lowercase()
                        systemJunkKeywords.any { name.contains(it) }
                    }
                    .sortedBy { app ->
                        val name = (app.label + app.packageName).lowercase()
                        val index = priorityOrder.indexOfFirst { name.contains(it) }
                        if (index != -1) index else 999
                    }

                updateGrid(if (cleanHomeApps.isNotEmpty()) cleanHomeApps else allApps)
            }
            "FOOTBALL" -> {
                heroAmbientBg.setBackgroundColor(Color.parseColor("#0F3D24"))
                heroBadge.text = "ARENA FUTEBOL • AO VIVO"
                heroTitle.text = "Transmissões & Esportes"
                heroSubtitle.text = "Abra rapidamente YouTube, Globoplay, Premiere, Star+, Stremio, Nuvio e apps de esportes."
                sectionTitle.text = "Apps de Futebol & Transmissão"
                val sportsApps = allApps.filter { it.isFootballOrMedia }
                updateGrid(if (sportsApps.isNotEmpty()) sportsApps else allApps)
            }
            "GAMES" -> {
                heroAmbientBg.setBackgroundColor(Color.parseColor("#2B194D"))
                heroBadge.text = "MODO JOGO • ANDROID TV"
                heroTitle.text = "Central de Jogos"
                heroSubtitle.text = "Todos os seus jogos e emuladores instalados reunidos em um só lugar."
                sectionTitle.text = "Jogos Instalados"
                val gameApps = allApps.filter { it.isGame }
                updateGrid(if (gameApps.isNotEmpty()) gameApps else allApps)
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

        private fun optimizeRam() {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memBefore = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memBefore)

        val runningApps = activityManager.runningAppProcesses
        if (runningApps != null) {
            for (processInfo in runningApps) {
                for (pkg in processInfo.pkgList) {
                    if (pkg != packageName) {
                        activityManager.killBackgroundProcesses(pkg)
                    }
                }
            }
        }

        for (app in allApps) {
            if (app.packageName != packageName) {
                activityManager.killBackgroundProcesses(app.packageName)
            }
        }

        val memAfter = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memAfter)

        val freedBytes = (memAfter.availMem - memBefore.availMem).coerceAtLeast(0L)
        val freedMb = freedBytes / (1024 * 1024)
        val availMb = memAfter.availMem / (1024 * 1024)

        heroAmbientBg.setBackgroundColor(Color.parseColor("#0D3B4C"))
        heroBadge.text = "OTIMIZAÇÃO CONCLUÍDA • RAM LIVRE: ${availMb} MB"
        heroTitle.text = "Memória RAM Otimizada!"
        heroSubtitle.text = if (freedMb > 0) {
            "${freedMb} MB liberados com sucesso. Sistema mais rápido para streaming e jogos."
        } else {
            "Processos em segundo plano encerrados. ${availMb} MB disponíveis agora."
        }

        Toast.makeText(this, "RAM otimizada! Livre: ${availMb} MB", Toast.LENGTH_SHORT).show()
    }

    private fun updateGrid(list: List<AppInfo>) {
        recyclerApps.adapter = AppAdapter(
            apps = list,
            onAppClick = { app ->
                val launchIntent = packageManager.getLeanbackLaunchIntentForPackage(app.packageName)
                    ?: packageManager.getLaunchIntentForPackage(app.packageName)
                if (launchIntent != null) {
                    startActivity(launchIntent)
                }
            },
            onAppFocused = { app ->
                heroTitle.text = app.label
                heroSubtitle.text = "Pressione OK no controle remoto para abrir ${app.label}."
            }
        )
    }

    private fun loadInstalledApps(): List<AppInfo> {
        val pm = packageManager
        val appMap = linkedMapOf<String, AppInfo>()

        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )

        val sportsKeywords = listOf(
            "youtube", "globo", "premiere", "star", "espn", "disney", "paramount",
            "max", "hbo", "prime", "netflix", "stremio", "nuvio", "iptv", "pluto",
            "tnt", "caze", "sport", "futebol", "dazn", "onefootball"
        )

        val gameKeywords = listOf(
            "game", "jogo", "efootball", "pes", "fifa", "retroarch", "ppsspp",
            "dolphin", "xbox", "geforce", "steam", "asphalt", "beach", "mario"
        )

        for (intent in intents) {
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }

            for (ri in resolveInfos) {
                val pkg = ri.activityInfo.packageName
                if (pkg == packageName || appMap.containsKey(pkg)) continue

                val label = ri.loadLabel(pm).toString()
                val icon = ri.loadIcon(pm)
                val banner = try {
                    ri.activityInfo.loadBanner(pm) ?: pm.getApplicationBanner(pkg)
                } catch (e: Exception) {
                    null
                }

                val appInfo = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getApplicationInfo(pkg, 0)
                    }
                } catch (e: Exception) {
                    null
                }

                val isSystemGame = if (appInfo != null) {
                    @Suppress("DEPRECATION")
                    val flagGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                    val catGame = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                            appInfo.category == ApplicationInfo.CATEGORY_GAME
                    flagGame || catGame
                } else {
                    false
                }

                val lowerName = (label + pkg).lowercase()
                val isGame = isSystemGame || gameKeywords.any { lowerName.contains(it) }
                val isSports = sportsKeywords.any { lowerName.contains(it) }

                appMap[pkg] = AppInfo(
                    label = label,
                    packageName = pkg,
                    icon = icon,
                    banner = banner,
                    isGame = isGame,
                    isFootballOrMedia = isSports
                )
            }
        }

        return appMap.values.sortedBy { it.label.lowercase() }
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
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_app, parent, false)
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
                if (hasFocus) {
                    onAppFocused(app)
                }
            }
        }

            private fun optimizeRam() {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memBefore = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memBefore)

        val runningApps = activityManager.runningAppProcesses
        if (runningApps != null) {
            for (processInfo in runningApps) {
                for (pkg in processInfo.pkgList) {
                    if (pkg != packageName) {
                        activityManager.killBackgroundProcesses(pkg)
                    }
                }
            }
        }

        for (app in allApps) {
            if (app.packageName != packageName) {
                activityManager.killBackgroundProcesses(app.packageName)
            }
        }

        val memAfter = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memAfter)

        val freedBytes = (memAfter.availMem - memBefore.availMem).coerceAtLeast(0L)
        val freedMb = freedBytes / (1024 * 1024)
        val availMb = memAfter.availMem / (1024 * 1024)

        heroAmbientBg.setBackgroundColor(Color.parseColor("#0D3B4C"))
        heroBadge.text = "OTIMIZAÇÃO CONCLUÍDA • RAM LIVRE: ${availMb} MB"
        heroTitle.text = "Memória RAM Otimizada!"
        heroSubtitle.text = if (freedMb > 0) {
            "${freedMb} MB liberados com sucesso. Sistema mais rápido para streaming e jogos."
        } else {
            "Processos em segundo plano encerrados. ${availMb} MB disponíveis agora."
        }

        Toast.makeText(this, "RAM otimizada! Livre: ${availMb} MB", Toast.LENGTH_SHORT).show()
    }

    private fun updateGrid(list: List<AppInfo>) {
        recyclerApps.adapter = AppAdapter(
            apps = list,
            onAppClick = { app ->
                val launchIntent = packageManager.getLeanbackLaunchIntentForPackage(app.packageName)
                    ?: packageManager.getLaunchIntentForPackage(app.packageName)
                if (launchIntent != null) {
                    startActivity(launchIntent)
                }
            },
            onAppFocused = { app ->
                heroTitle.text = app.label
                heroSubtitle.text = "Pressione OK no controle remoto para abrir ${app.label}."
            }
        )
    }

    private fun loadInstalledApps(): List<AppInfo> {
        val pm = packageManager
        val appMap = linkedMapOf<String, AppInfo>()

        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )

        val sportsKeywords = listOf(
            "youtube", "globo", "premiere", "star", "espn", "disney", "paramount",
            "max", "hbo", "prime", "netflix", "stremio", "nuvio", "iptv", "pluto",
            "tnt", "caze", "sport", "futebol", "dazn", "onefootball"
        )

        val gameKeywords = listOf(
            "game", "jogo", "efootball", "pes", "fifa", "retroarch", "ppsspp",
            "dolphin", "xbox", "geforce", "steam", "asphalt", "beach", "mario"
        )

        for (intent in intents) {
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }

            for (ri in resolveInfos) {
                val pkg = ri.activityInfo.packageName
                if (pkg == packageName || appMap.containsKey(pkg)) continue

                val label = ri.loadLabel(pm).toString()
                val icon = ri.loadIcon(pm)
                val banner = try {
                    ri.activityInfo.loadBanner(pm) ?: pm.getApplicationBanner(pkg)
                } catch (e: Exception) {
                    null
                }

                val appInfo = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getApplicationInfo(pkg, 0)
                    }
                } catch (e: Exception) {
                    null
                }

                val isSystemGame = if (appInfo != null) {
                    @Suppress("DEPRECATION")
                    val flagGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                    val catGame = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                            appInfo.category == ApplicationInfo.CATEGORY_GAME
                    flagGame || catGame
                } else {
                    false
                }

                val lowerName = (label + pkg).lowercase()
                val isGame = isSystemGame || gameKeywords.any { lowerName.contains(it) }
                val isSports = sportsKeywords.any { lowerName.contains(it) }

                appMap[pkg] = AppInfo(
                    label = label,
                    packageName = pkg,
                    icon = icon,
                    banner = banner,
                    isGame = isGame,
                    isFootballOrMedia = isSports
                )
            }
        }

        return appMap.values.sortedBy { it.label.lowercase() }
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
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_app, parent, false)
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
                if (hasFocus) {
                    onAppFocused(app)
                }
            }
        }

        override fun getItemCount() = apps.size
    }    private fun optimizeRam() {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memBefore = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memBefore)

        val runningApps = activityManager.runningAppProcesses
        if (runningApps != null) {
            for (processInfo in runningApps) {
                for (pkg in processInfo.pkgList) {
                    if (pkg != packageName) {
                        activityManager.killBackgroundProcesses(pkg)
                    }
                }
            }
        }

        for (app in allApps) {
            if (app.packageName != packageName) {
                activityManager.killBackgroundProcesses(app.packageName)
            }
        }

        val memAfter = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memAfter)

        val freedBytes = (memAfter.availMem - memBefore.availMem).coerceAtLeast(0L)
        val freedMb = freedBytes / (1024 * 1024)
        val availMb = memAfter.availMem / (1024 * 1024)

        heroAmbientBg.setBackgroundColor(Color.parseColor("#0D3B4C"))
        heroBadge.text = "OTIMIZAÇÃO CONCLUÍDA • RAM LIVRE: ${availMb} MB"
        heroTitle.text = "Memória RAM Otimizada!"
        heroSubtitle.text = if (freedMb > 0) {
            "${freedMb} MB liberados com sucesso. Sistema mais rápido para streaming e jogos."
        } else {
            "Processos em segundo plano encerrados. ${availMb} MB disponíveis agora."
        }

        Toast.makeText(this, "RAM otimizada! Livre: ${availMb} MB", Toast.LENGTH_SHORT).show()
    }

    private fun updateGrid(list: List<AppInfo>) {
        recyclerApps.adapter = AppAdapter(
            apps = list,
            onAppClick = { app ->
                val launchIntent = packageManager.getLeanbackLaunchIntentForPackage(app.packageName)
                    ?: packageManager.getLaunchIntentForPackage(app.packageName)
                if (launchIntent != null) {
                    startActivity(launchIntent)
                }
            },
            onAppFocused = { app ->
                heroTitle.text = app.label
                heroSubtitle.text = "Pressione OK no controle remoto para abrir ${app.label}."
            }
        )
    }

    private fun loadInstalledApps(): List<AppInfo> {
        val pm = packageManager
        val appMap = linkedMapOf<String, AppInfo>()

        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )

        val sportsKeywords = listOf(
            "youtube", "globo", "premiere", "star", "espn", "disney", "paramount",
            "max", "hbo", "prime", "netflix", "stremio", "nuvio", "iptv", "pluto",
            "tnt", "caze", "sport", "futebol", "dazn", "onefootball"
        )

        val gameKeywords = listOf(
            "game", "jogo", "efootball", "pes", "fifa", "retroarch", "ppsspp",
            "dolphin", "xbox", "geforce", "steam", "asphalt", "beach", "mario"
        )

        for (intent in intents) {
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }

            for (ri in resolveInfos) {
                val pkg = ri.activityInfo.packageName
                if (pkg == packageName || appMap.containsKey(pkg)) continue

                val label = ri.loadLabel(pm).toString()
                val icon = ri.loadIcon(pm)
                val banner = try {
                    ri.activityInfo.loadBanner(pm) ?: pm.getApplicationBanner(pkg)
                } catch (e: Exception) {
                    null
                }

                val appInfo = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getApplicationInfo(pkg, 0)
                    }
                } catch (e: Exception) {
                    null
                }

                val isSystemGame = if (appInfo != null) {
                    @Suppress("DEPRECATION")
                    val flagGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                    val catGame = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                            appInfo.category == ApplicationInfo.CATEGORY_GAME
                    flagGame || catGame
                } else {
                    false
                }

                val lowerName = (label + pkg).lowercase()
                val isGame = isSystemGame || gameKeywords.any { lowerName.contains(it) }
                val isSports = sportsKeywords.any { lowerName.contains(it) }

                appMap[pkg] = AppInfo(
                    label = label,
                    packageName = pkg,
                    icon = icon,
                    banner = banner,
                    isGame = isGame,
                    isFootballOrMedia = isSports
                )
            }
        }

        return appMap.values.sortedBy { it.label.lowercase() }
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
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_app, parent, false)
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
                if (hasFocus) {
                    onAppFocused(app)
                }
            }
        }


            private fun optimizeRam() {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memBefore = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memBefore)

        val runningApps = activityManager.runningAppProcesses
        if (runningApps != null) {
            for (processInfo in runningApps) {
                for (pkg in processInfo.pkgList) {
                    if (pkg != packageName) {
                        activityManager.killBackgroundProcesses(pkg)
                    }
                }
            }
        }

        for (app in allApps) {
            if (app.packageName != packageName) {
                activityManager.killBackgroundProcesses(app.packageName)
            }
        }

        val memAfter = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memAfter)

        val freedBytes = (memAfter.availMem - memBefore.availMem).coerceAtLeast(0L)
        val freedMb = freedBytes / (1024 * 1024)
        val availMb = memAfter.availMem / (1024 * 1024)

        heroAmbientBg.setBackgroundColor(Color.parseColor("#0D3B4C"))
        heroBadge.text = "OTIMIZAÇÃO CONCLUÍDA • RAM LIVRE: ${availMb} MB"
        heroTitle.text = "Memória RAM Otimizada!"
        heroSubtitle.text = if (freedMb > 0) {
            "${freedMb} MB liberados com sucesso. Sistema mais rápido para streaming e jogos."
        } else {
            "Processos em segundo plano encerrados. ${availMb} MB disponíveis agora."
        }

        Toast.makeText(this, "RAM otimizada! Livre: ${availMb} MB", Toast.LENGTH_SHORT).show()
    }

    private fun updateGrid(list: List<AppInfo>) {
        recyclerApps.adapter = AppAdapter(
            apps = list,
            onAppClick = { app ->
                val launchIntent = packageManager.getLeanbackLaunchIntentForPackage(app.packageName)
                    ?: packageManager.getLaunchIntentForPackage(app.packageName)
                if (launchIntent != null) {
                    startActivity(launchIntent)
                }
            },
            onAppFocused = { app ->
                heroTitle.text = app.label
                heroSubtitle.text = "Pressione OK no controle remoto para abrir ${app.label}."
            }
        )
    }

    private fun loadInstalledApps(): List<AppInfo> {
        val pm = packageManager
        val appMap = linkedMapOf<String, AppInfo>()

        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )

        val sportsKeywords = listOf(
            "youtube", "globo", "premiere", "star", "espn", "disney", "paramount",
            "max", "hbo", "prime", "netflix", "stremio", "nuvio", "iptv", "pluto",
            "tnt", "caze", "sport", "futebol", "dazn", "onefootball"
        )

        val gameKeywords = listOf(
            "game", "jogo", "efootball", "pes", "fifa", "retroarch", "ppsspp",
            "dolphin", "xbox", "geforce", "steam", "asphalt", "beach", "mario"
        )

        for (intent in intents) {
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }

            for (ri in resolveInfos) {
                val pkg = ri.activityInfo.packageName
                if (pkg == packageName || appMap.containsKey(pkg)) continue

                val label = ri.loadLabel(pm).toString()
                val icon = ri.loadIcon(pm)
                val banner = try {
                    ri.activityInfo.loadBanner(pm) ?: pm.getApplicationBanner(pkg)
                } catch (e: Exception) {
                    null
                }

                val appInfo = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getApplicationInfo(pkg, 0)
                    }
                } catch (e: Exception) {
                    null
                }

                val isSystemGame = if (appInfo != null) {
                    @Suppress("DEPRECATION")
                    val flagGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                    val catGame = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                            appInfo.category == ApplicationInfo.CATEGORY_GAME
                    flagGame || catGame
                } else {
                    false
                }

                val lowerName = (label + pkg).lowercase()
                val isGame = isSystemGame || gameKeywords.any { lowerName.contains(it) }
                val isSports = sportsKeywords.any { lowerName.contains(it) }

                appMap[pkg] = AppInfo(
                    label = label,
                    packageName = pkg,
                    icon = icon,
                    banner = banner,
                    isGame = isGame,
                    isFootballOrMedia = isSports
                )
            }
        }

        return appMap.values.sortedBy { it.label.lowercase() }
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
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_app, parent, false)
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
                if (hasFocus) {
                    onAppFocused(app)
                }
            }
        }

        override fun getItemCount() = apps.size
    }
}

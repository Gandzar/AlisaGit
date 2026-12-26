package dev.bagja.alisagit.util

data class SettingsSearchableItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: List<String> = emptyList()
)

data class MasterSettingsCategoryDef(
    val id: String,
    val title: String,
    val shortLabel: String = title,
    val subtitle: String,
    val subItems: List<SettingsSearchableItem>
) {
    val optionCount: Int get() = subItems.size
}

object SettingsMasterCatalog {
    val categories: List<MasterSettingsCategoryDef> = listOf(
        MasterSettingsCategoryDef(
            id = "account_session",
            title = "Akun, Kredensial & Sesi",
            shortLabel = "Akun",
            subtitle = "SESSION_PASSWORD, OAuth Client ID/Secret, API Base URL, Default Branch & Auto-Ping Sesi",
            subItems = listOf(
                SettingsSearchableItem("cred", "Kustomisasi Kredensial & Sesi", "SESSION_PASSWORD, Client ID/Secret, API URL, Branch", listOf("oauth", "token", "password", "branch", "github")),
                SettingsSearchableItem("autoping", "Auto-Ping Sesi GitHub", "Silent HTTP 200 / alert HTTP 401 non-blocking", listOf("ping", "401", "rate_limit", "sesi")),
                SettingsSearchableItem("accounts", "Kelola Multi-Akun & Logout", "Ganti akun GitHub atau keluar aman", listOf("login", "logout", "akun"))
            )
        ),
        MasterSettingsCategoryDef(
            id = "appearance_layout",
            title = "Tampilan, Tema & Tata Letak (UI/UX)",
            shortLabel = "Tampilan",
            subtitle = "Tema GLASS_DARK/Nexora, Mode Tab/Daftar Pengaturan, kerapatan, branding/ikon & Poni Samping",
            subItems = listOf(
                SettingsSearchableItem("settings_tabs", "Tata Letak & Kustomisasi Tab Pengaturan", "Mode Tab (default) vs Daftar Awal, posisi atas/bawah, ikon, badge, label & swipe", listOf("tab", "accordion", "daftar", "swipe", "geser", "atas", "bawah", "ikon", "badge", "ringkas", "penuh", "pengaturan")),
                SettingsSearchableItem("theme", "Tema & Tampilan UI", "GLASS_DARK, M3 Tonal Dark, Nexora, ukuran teks & Hex", listOf("tema", "dark", "glass", "nexora", "warna", "hex", "portrait", "landscape", "fullscreen")),
                SettingsSearchableItem("panel_mode", "Panel Kontrol Adaptif (5 Tab)", "Poni Samping (Edge Notch), Floating Pill, Auto-Hide & Auto-Close", listOf("poni", "edge", "notch", "floating", "pill", "melayang", "auto-hide", "scroll", "kiri", "kanan")),
                SettingsSearchableItem("density_brand", "Kerapatan, Nama, 6 Ikon & Splash", "Compact/Biasa/Ramai/Grid, branding dinamis & splash screen", listOf("compact", "grid", "ramai", "biasa", "ikon", "logo", "nama", "splash", "alya")),
                SettingsSearchableItem("main_menu", "Tampilan & Gaya Menu Utama", "List, Grid Rounded, Grid Pill & Geser Drag-Drop", listOf("menu", "drag", "drop", "reorder", "reset"))
            )
        ),
        MasterSettingsCategoryDef(
            id = "notif_anim_perf",
            title = "Notifikasi, Animasi & Performa",
            shortLabel = "Performa",
            subtitle = "Toast Dynamic Island, animasi 0.1–2.0x, FPS 10–120, Download Turbo, Limit 10kbps–Unlimited & Debug RAM",
            subItems = listOf(
                SettingsSearchableItem("notif", "Notifikasi & Toast Engine", "Dynamic Island, Liquid, Classic, Native & Haptic 10ms", listOf("toast", "notifikasi", "island", "liquid", "haptic", "401")),
                SettingsSearchableItem("anim_fps", "Animasi, FPS (10–120) & Hemat Daya", "Seekbar 0.1–2.0x, FPS 10 langkah, Auto Power Save & Kurangi Blur", listOf("animasi", "fps", "hz", "baterai", "hemat", "blur", "preset")),
                SettingsSearchableItem("turbo", "Mode Download Turbo & Streaming", "Multi-koneksi paralel 2x–8x & buffer disk 64–512 KB (anti-batas RAM)", listOf("turbo", "download", "streaming", "ram", "range", "paralel", "koneksi", "buffer", "2x", "3x", "4x", "5x", "6x", "7x", "8x", "64", "128", "256", "512", "kb")),
                SettingsSearchableItem("bandwidth_limit", "Pembatas Koneksi (Upload & Download Terpisah)", "Seekbar custom 10 kbps sampai Unlimited untuk upload dan download terpisah", listOf("limit", "pembatas", "koneksi", "bandwidth", "throttle", "speed", "kecepatan", "kbps", "mbps", "unlimited", "upload", "download")),
                SettingsSearchableItem("debug_ram", "Debug RAM Melayang", "Overlay melayang real-time JVM Heap, Native Heap, RAM sistem & tombol GC", listOf("ram", "debug", "memori", "heap", "native", "melayang", "overlay", "floating", "gc")),
                SettingsSearchableItem("accel", "Percepatan Data (1–100%) & Log Virtual", "Cache Cerdas/ETag 304, seekbar 1–100%, virtualisasi log & ringkasan error", listOf("refresh", "etag", "304", "persen", "100%", "delta", "virtual", "log", "lag", "percepatan"))
            )
        ),
        MasterSettingsCategoryDef(
            id = "storage_cache_db",
            title = "Penyimpanan, Cache & Database Lokal",
            shortLabel = "Simpan",
            subtitle = "SQLite Backup/Restore, Mode Pilih Penyimpanan (Lokal/SD/OTG), Smart Cache & Gudang Proyek",
            subItems = listOf(
                SettingsSearchableItem("sqlite", "Database SQLite Backend", "Status tabel, backup/restore .json & riwayat commit", listOf("sqlite", "database", "backup", "restore", "commit", "reset")),
                SettingsSearchableItem("dl_storage", "Mode Pilih Penyimpanan Universal", "Lokal, SD Card, USB OTG & Provider eksternal (SAF)", listOf("sd", "otg", "usb", "folder", "penyimpanan", "download", "saf")),
                SettingsSearchableItem("smart_cache", "Cache Preview & Gudang Proyek", "Batas ukuran cache (default 100 MB) & pemulihan draf", listOf("cache", "preview", "gudang", "draf", "warehouse", "bersihkan"))
            )
        ),
        MasterSettingsCategoryDef(
            id = "network_logs_diag",
            title = "Jaringan, Log & Diagnostik API",
            shortLabel = "Jaringan",
            subtitle = "Inspeksi request/response GitHub API, status Error 401/403 & Info Sistem/Versi",
            subItems = listOf(
                SettingsSearchableItem("net_logs", "Log Jaringan & API", "Inspeksi real-time, filter status, advisor & tombol Ping", listOf("log", "jaringan", "api", "http", "401", "403", "error", "ping")),
                SettingsSearchableItem("sys_info", "Info Sistem & Versi", "Detail perangkat, versi build & salin laporan diagnostik", listOf("sistem", "versi", "build", "diagnostik", "perangkat"))
            )
        ),
        MasterSettingsCategoryDef(
            id = "about_app",
            title = "Tentang Aplikasi",
            shortLabel = "Tentang",
            subtitle = "Profil pengembang Gandzar (AlisaGit), kredit Base XIYU-GITHUB-UPLOADER & tautan repositori",
            subItems = listOf(
                SettingsSearchableItem("about", "Halaman Tentang Aplikasi", "Profil developer, kredit & tautan repositori", listOf("tentang", "gandzar", "kruzenlab", "xiyu", "kredit")),
                SettingsSearchableItem("about_toggles", "Toggle Pintasan & Kartu Inspirasi", "Atur pintasan menu & kartu atribusi", listOf("pintasan", "inspirasi", "base"))
            )
        ),
        MasterSettingsCategoryDef(
            id = "extra_experimental",
            title = "Fitur Tambahan & Eksperimental",
            shortLabel = "Ekstra",
            subtitle = "Sinkronisasi repo & cooldown, Upload/ZIP, Log .txt otomatis, 10 Safety Toggles & Vercel Hooks",
            subItems = listOf(
                SettingsSearchableItem("sync", "Sinkronisasi & Auto-Refresh Repositori", "Sync lintas tab, ingat repo terakhir, uploader existing & jeda cooldown API", listOf("sync", "sinkron", "refresh", "cooldown", "repo", "tab", "ingat")),
                SettingsSearchableItem("upload_zip", "Upload, ZIP & Manajemen File Inline", "Konfirmasi ZIP, ekstrak otomatis, bungkus root, nama file commit & file manager", listOf("upload", "zip", "ekstrak", "bungkus", "root", "commit", "inline")),
                SettingsSearchableItem("log_txt", "Unduh Log Error (.txt) & Nama Otomatis", "Ekspor error saja / full log, konfirmasi 2 bagian, nama repo/build otomatis", listOf("txt", "log", "ekspor", "unduh", "error", "two", "part")),
                SettingsSearchableItem("safety_toggles", "Panel Kontrol Fitur (10 Safety Toggles)", "High-Speed Editor, Word Wrap, ZIP Deep, Notif Sistem, Advisor, Branch Compare, APK, .gitignore, Pacer, Global Search", listOf("safety", "editor", "wrap", "apk", "gitignore", "pacer", "branch", "compare", "search", "notifikasi")),
                SettingsSearchableItem("vercel_hooks", "Vercel Webhook Deploy Hooks", "Simpan dan picu Deploy Hook Vercel 1-klik per repositori", listOf("vercel", "webhook", "deploy", "hook"))
            )
        )
    )

    fun filterCategories(query: String): List<MasterSettingsCategoryDef> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return categories
        return categories.mapNotNull { cat ->
            val catMatches = cat.title.lowercase().contains(q) || cat.subtitle.lowercase().contains(q)
            val matchedItems = cat.subItems.filter { item ->
                item.title.lowercase().contains(q) ||
                    item.subtitle.lowercase().contains(q) ||
                    item.keywords.any { kw -> kw.lowercase().contains(q) }
            }
            when {
                catMatches -> cat
                matchedItems.isNotEmpty() -> cat.copy(subItems = matchedItems)
                else -> null
            }
        }
    }
}

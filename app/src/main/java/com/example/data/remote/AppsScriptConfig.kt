package com.example.data.remote

data class InfrastructureBanner(
    val title: String,
    val subtitle: String,
    val tag: String,
    val imageUrl: String
)

object AppsScriptConfig {
    const val WEB_APP_URL: String =
        "https://script.google.com/macros/s/AKfycbwpQTwZ4dRkGM5yCdQMzs4oM9hI_sqZnhpMaAcGpVM4DyCRfIb6XHhdEa6Js3F-ssECaw/exec"

    val UNSPLASH_BANNERS: List<InfrastructureBanner> = listOf(
        InfrastructureBanner(
            title = "Pengaspalan & Perbaikan Jalan",
            subtitle = "Penanganan cepat jalan berlubang dan aspal terkelupas",
            tag = "JALAN RUSAK",
            imageUrl = "https://images.unsplash.com/photo-1763328044351-98341e9963da?auto=format&fit=crop&w=1000&q=80"
        ),
        InfrastructureBanner(
            title = "Pemeliharaan Jembatan",
            subtitle = "Inspeksi struktur, lantai, dan oprit jembatan daerah",
            tag = "JEMBATAN",
            imageUrl = "https://images.unsplash.com/photo-1608237963573-ba0790bc6404?auto=format&fit=crop&w=1000&q=80"
        ),
        InfrastructureBanner(
            title = "Siaga Bencana Longsor",
            subtitle = "Pengerahan alat berat untuk pembersihan material longsor",
            tag = "TANAH LONGSOR",
            imageUrl = "https://images.unsplash.com/photo-1768406938495-b72600c52cbe?auto=format&fit=crop&w=1000&q=80"
        ),
        InfrastructureBanner(
            title = "Normalisasi Drainase",
            subtitle = "Perbaikan saluran air dan gorong-gorong rawan genangan",
            tag = "DRAINASE",
            imageUrl = "https://images.unsplash.com/photo-1523848309072-c199db53f137?auto=format&fit=crop&w=1000&q=80"
        ),
        InfrastructureBanner(
            title = "Kualitas Ruas Jalan Nasional",
            subtitle = "Pastikan kenyamanan dan keselamatan pengguna jalan",
            tag = "INFRASTRUKTUR",
            imageUrl = "https://images.unsplash.com/photo-1553522094-dd56a9d647e0?auto=format&fit=crop&w=1000&q=80"
        ),
        InfrastructureBanner(
            title = "Pemantauan Jaringan Jalan",
            subtitle = "Koordinat GPS presisi untuk tindak lanjut tim lapangan PUPR",
            tag = "SIGAP PUPR",
            imageUrl = "https://images.unsplash.com/photo-1515674744565-0d7112cd179a?auto=format&fit=crop&w=1000&q=80"
        )
    )
}

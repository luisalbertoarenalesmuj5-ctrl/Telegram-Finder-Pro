package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CurrencyBitcoin
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.ui.graphics.vector.ImageVector

data class DirectoryCategory(
    val id: String,
    val label: String,
    val shortLabel: String,
    val icon: ImageVector,
)

data class CountryOption(
    val code: String,
    val name: String,
    val badge: String,
)

data class LanguageOption(
    val code: String,
    val name: String,
)

data class OfficialChannelTemplate(
    val name: String,
    val description: String,
    val telegramLink: String,
    val username: String,
    val category: String,
    val country: String,
    val language: String,
    val entityType: EntityType,
    val keywords: List<String>,
)

object DirectoryCatalog {
    const val ALL = "ALL"

    val categories: List<DirectoryCategory> = listOf(
        DirectoryCategory("tech_ai", "Tecnología e Inteligencia Artificial", "Tech & IA", Icons.Rounded.AutoAwesome),
        DirectoryCategory("programming", "Programación y Desarrollo", "Código", Icons.Rounded.Code),
        DirectoryCategory("sports", "Deportes y Fútbol", "Deportes", Icons.Rounded.SportsSoccer),
        DirectoryCategory("entertainment", "Entretenimiento y Películas", "Cine", Icons.Rounded.Movie),
        DirectoryCategory("gaming", "Videojuegos", "Gaming", Icons.Rounded.SportsEsports),
        DirectoryCategory("education", "Educación", "Educación", Icons.Rounded.School),
        DirectoryCategory("business", "Negocios y Emprendimiento", "Negocios", Icons.Rounded.BusinessCenter),
        DirectoryCategory("news", "Noticias", "Noticias", Icons.Rounded.Newspaper),
        DirectoryCategory("social", "Comunidades Sociales", "Social", Icons.Rounded.Forum),
        DirectoryCategory("crypto", "Cripto y Finanzas", "Finanzas", Icons.Rounded.CurrencyBitcoin),
        DirectoryCategory("music", "Música", "Música", Icons.Rounded.MusicNote),
        DirectoryCategory("travel", "Viajes y Cultura", "Viajes", Icons.Rounded.Flight),
        DirectoryCategory("health", "Salud y Bienestar", "Bienestar", Icons.Rounded.SelfImprovement),
        DirectoryCategory("other", "Otras Comunidades", "Otros", Icons.Rounded.GridView),
    )

    val countries: List<CountryOption> = listOf(
        CountryOption("GLOBAL", "Internacional", "GL"),
        CountryOption("GT", "Guatemala", "GT"),
        CountryOption("SV", "El Salvador", "SV"),
        CountryOption("HN", "Honduras", "HN"),
        CountryOption("MX", "México", "MX"),
        CountryOption("CR", "Costa Rica", "CR"),
        CountryOption("PA", "Panamá", "PA"),
        CountryOption("NI", "Nicaragua", "NI"),
        CountryOption("ES", "España", "ES"),
        CountryOption("AR", "Argentina", "AR"),
        CountryOption("CO", "Colombia", "CO"),
        CountryOption("CL", "Chile", "CL"),
        CountryOption("PE", "Perú", "PE"),
        CountryOption("EC", "Ecuador", "EC"),
        CountryOption("VE", "Venezuela", "VE"),
        CountryOption("UY", "Uruguay", "UY"),
        CountryOption("PY", "Paraguay", "PY"),
        CountryOption("BO", "Bolivia", "BO"),
        CountryOption("DO", "Rep. Dominicana", "DO"),
        CountryOption("US", "Estados Unidos", "US"),
        CountryOption("BR", "Brasil", "BR"),
        CountryOption("CA", "Canadá", "CA"),
        CountryOption("GB", "Reino Unido", "GB"),
        CountryOption("FR", "Francia", "FR"),
        CountryOption("DE", "Alemania", "DE"),
        CountryOption("IT", "Italia", "IT"),
        CountryOption("JP", "Japón", "JP"),
    )

    val languages: List<LanguageOption> = listOf(
        LanguageOption("es", "Español"),
        LanguageOption("en", "Inglés"),
        LanguageOption("pt", "Portugués"),
        LanguageOption("fr", "Francés"),
        LanguageOption("de", "Alemán"),
        LanguageOption("it", "Italiano"),
        LanguageOption("ja", "Japonés"),
        LanguageOption("multi", "Multilingüe"),
        LanguageOption("other", "Otro"),
    )

    // Real verified official Telegram channels that an admin can explicitly register
    val officialTelegramSeedTemplates: List<OfficialChannelTemplate> = listOf(
        OfficialChannelTemplate(
            name = "Telegram News",
            description = "Canal oficial de novedades, actualizaciones y funciones de Telegram.",
            telegramLink = "https://t.me/telegram",
            username = "telegram",
            category = "tech_ai",
            country = "GLOBAL",
            language = "en",
            entityType = EntityType.CHANNEL,
            keywords = listOf("telegram", "oficial", "actualizaciones", "noticias", "app"),
        ),
        OfficialChannelTemplate(
            name = "Telegram Tips",
            description = "Consejos y trucos oficiales para aprovechar al máximo Telegram.",
            telegramLink = "https://t.me/TelegramTips",
            username = "TelegramTips",
            category = "education",
            country = "GLOBAL",
            language = "en",
            entityType = EntityType.CHANNEL,
            keywords = listOf("telegram", "tips", "guias", "tutoriales", "productividad"),
        ),
        OfficialChannelTemplate(
            name = "Telegram Español",
            description = "Canal oficial de noticias y novedades de Telegram en idioma español.",
            telegramLink = "https://t.me/TelegramES",
            username = "TelegramES",
            category = "tech_ai",
            country = "GLOBAL",
            language = "es",
            entityType = EntityType.CHANNEL,
            keywords = listOf("telegram", "espanol", "oficial", "novedades", "tecnologia"),
        ),
        OfficialChannelTemplate(
            name = "Bot News",
            description = "Actualizaciones oficiales sobre la API de bots y Mini Apps de Telegram.",
            telegramLink = "https://t.me/BotNews",
            username = "BotNews",
            category = "programming",
            country = "GLOBAL",
            language = "en",
            entityType = EntityType.CHANNEL,
            keywords = listOf("bots", "api", "desarrollo", "programacion", "telegram"),
        ),
    )

    fun categoryById(id: String): DirectoryCategory =
        categories.firstOrNull { it.id == id } ?: categories.last()

    fun countryByCode(code: String): CountryOption =
        countries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: countries.first()

    fun languageByCode(code: String): LanguageOption =
        languages.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: languages.last()
}

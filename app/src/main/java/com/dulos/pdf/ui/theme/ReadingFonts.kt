package com.dulos.pdf.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.dulos.pdf.R

data class ReadingFontOption(
    val id: String,
    val displayName: String,
    val category: String,
    val description: String,
    val fontFamily: FontFamily
)

/**
 * 9 curated offline reading fonts bundled directly inside the APK (zero network needed).
 */
object ReadingFonts {

    private val loraFamily = FontFamily(
        Font(R.font.lora_regular, FontWeight.Normal),
        Font(R.font.lora_bold, FontWeight.Bold)
    )

    private val merriweatherFamily = FontFamily(
        Font(R.font.merriweather_regular, FontWeight.Normal),
        Font(R.font.merriweather_bold, FontWeight.Bold)
    )

    private val literataFamily = FontFamily(
        Font(R.font.literata_regular, FontWeight.Normal),
        Font(R.font.literata_bold, FontWeight.Bold)
    )

    private val sourceSerifFamily = FontFamily(
        Font(R.font.source_serif_regular, FontWeight.Normal),
        Font(R.font.source_serif_bold, FontWeight.Bold)
    )

    private val interFamily = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_bold, FontWeight.Bold)
    )

    private val atkinsonFamily = FontFamily(
        Font(R.font.atkinson_regular, FontWeight.Normal),
        Font(R.font.atkinson_bold, FontWeight.Bold)
    )

    private val openDyslexicFamily = FontFamily(
        Font(R.font.opendyslexic_regular, FontWeight.Normal),
        Font(R.font.opendyslexic_bold, FontWeight.Bold)
    )

    private val jetBrainsMonoFamily = FontFamily(
        Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
        Font(R.font.jetbrains_mono_bold, FontWeight.Bold)
    )

    val all: List<ReadingFontOption> = listOf(
        ReadingFontOption(
            id = "lora",
            displayName = "Lora",
            category = "Serif clásica",
            description = "Elegante y equilibrada para libros y textos largos",
            fontFamily = loraFamily
        ),
        ReadingFontOption(
            id = "merriweather",
            displayName = "Merriweather",
            category = "Serif pantalla",
            description = "Alta legibilidad diseñada específicamente para pantallas",
            fontFamily = merriweatherFamily
        ),
        ReadingFontOption(
            id = "literata",
            displayName = "Literata",
            category = "Serif e-reader",
            description = "Tipografía de lectura continua estilo libro digital",
            fontFamily = literataFamily
        ),
        ReadingFontOption(
            id = "source_serif",
            displayName = "Source Serif",
            category = "Serif editorial",
            description = "Estilo clásico tipo Georgia para ensayos y artículos",
            fontFamily = sourceSerifFamily
        ),
        ReadingFontOption(
            id = "inter",
            displayName = "Inter",
            category = "Sans-Serif",
            description = "Moderna, limpia y muy nítida en tamaños pequeños",
            fontFamily = interFamily
        ),
        ReadingFontOption(
            id = "roboto",
            displayName = "Roboto",
            category = "Sans-Serif sistema",
            description = "Fluida, familiar y ultra liviana nativa de Android",
            fontFamily = FontFamily.SansSerif
        ),
        ReadingFontOption(
            id = "atkinson",
            displayName = "Atkinson",
            category = "Alta legibilidad",
            description = "Caracteres muy diferenciados para reducir fatiga visual",
            fontFamily = atkinsonFamily
        ),
        ReadingFontOption(
            id = "opendyslexic",
            displayName = "OpenDyslexic",
            category = "Accesibilidad",
            description = "Base reforzada diseñada para facilitar la lectura con dislexia",
            fontFamily = openDyslexicFamily
        ),
        ReadingFontOption(
            id = "jetbrains_mono",
            displayName = "JetBrains Mono",
            category = "Monospace",
            description = "Ancho fijo ideal para código, tablas y manuales técnicos",
            fontFamily = jetBrainsMonoFamily
        )
    )

    fun findById(id: String?): ReadingFontOption =
        all.firstOrNull { it.id == id } ?: all.first()
}

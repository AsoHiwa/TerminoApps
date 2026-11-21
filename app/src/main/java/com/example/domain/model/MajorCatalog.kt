package com.example.domain.model

data class MajorOption(
    val id: String,
    val displayTitle: String,
    val majorName: String,
    val degreeLevel: String,
    val majorCode: String,
    val isAvailable: Boolean,
    val badgeText: String? = null
)

/**
 * Extensible catalog of supported academic majors.
 * Adding a new major in the future only requires appending a MajorOption entry
 * and linking its curriculum template.
 */
object MajorCatalog {

    val options: List<MajorOption> = listOf(
        MajorOption(
            id = "discontinuous_bachelor_software_eng",
            displayTitle = "کارشناسی ناپیوسته مهندسی حرفه‌ای نرم‌افزار",
            majorName = "کارشناسی ناپیوسته مهندسی حرفه‌ای نرم‌افزار",
            degreeLevel = "کارشناسی ناپیوسته",
            majorCode = "773",
            isAvailable = true
        ),
        MajorOption(
            id = "discontinuous_bachelor_network_eng",
            displayTitle = "کارشناسی ناپیوسته مهندسی حرفه‌ای شبکه",
            majorName = "کارشناسی ناپیوسته مهندسی حرفه‌ای شبکه",
            degreeLevel = "کارشناسی ناپیوسته",
            majorCode = "774",
            isAvailable = false,
            badgeText = "به‌زودی • Coming Soon"
        ),
        MajorOption(
            id = "discontinuous_bachelor_power_electrical_eng",
            displayTitle = "کارشناسی ناپیوسته مهندسی برق قدرت",
            majorName = "کارشناسی ناپیوسته مهندسی برق قدرت",
            degreeLevel = "کارشناسی ناپیوسته",
            majorCode = "712",
            isAvailable = false,
            badgeText = "به‌زودی • Coming Soon"
        )
    )

    val defaultOption: MajorOption
        get() = options.first { it.isAvailable }

    fun resolveOrDefault(majorText: String): MajorOption {
        val normalized = majorText.trim()
        return options.firstOrNull { opt ->
            opt.isAvailable && (
                opt.displayTitle == normalized ||
                    opt.majorName == normalized ||
                    (opt.id == "discontinuous_bachelor_software_eng" && normalized.contains("نرم‌افزار"))
                )
        } ?: defaultOption
    }
}

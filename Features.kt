package com.khds.tools

data class ToolFeature(
    val name: String,
    val description: String,
    val enabled: Boolean = false
)

object Features {

    val list = listOf(
        ToolFeature(
            "Game Mode",
            "Mode tampilan game"
        ),
        ToolFeature(
            "Device Info",
            "Informasi perangkat Android"
        ),
        ToolFeature(
            "Display Info",
            "Informasi resolusi dan refresh rate"
        ),
        ToolFeature(
            "Performance Monitor",
            "Pemantauan performa perangkat"
        ),
        ToolFeature(
            "Settings",
            "Pengaturan aplikasi KHDS"
        )
    )

    fun getFeatureNames(): List<String> {
        return list.map { it.name }
    }

    fun getFeatureCount(): Int {
        return list.size
    }
}

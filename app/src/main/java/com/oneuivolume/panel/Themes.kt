package com.oneuivolume.panel

class PanelTheme(
    val card: Int,
    val cardStroke: Int,
    val track: Int,
    val fillTop: Int,
    val fillBottom: Int,
    val iconOnTrack: Int,
    val iconOnFill: Int,
    val dots: Int,
    val glass: Boolean
)

object Themes {
    val names = listOf("Dark", "White", "Liquid Glass")

    private val dark = PanelTheme(
        card = 0xF01C1C1E.toInt(), cardStroke = 0x22FFFFFF.toInt(),
        track = 0xFF3A3A3F.toInt(), fillTop = 0xFFF1F1F6.toInt(), fillBottom = 0xFFF1F1F6.toInt(),
        iconOnTrack = 0xFFD6D6DB.toInt(), iconOnFill = 0xFF1B1B1D.toInt(),
        dots = 0xFFE0E0E5.toInt(), glass = false
    )

    private val white = PanelTheme(
        card = 0xF8F4F4F8.toInt(), cardStroke = 0x1F000000.toInt(),
        track = 0xFFDCDCE2.toInt(), fillTop = 0xFF2A2A2E.toInt(), fillBottom = 0xFF2A2A2E.toInt(),
        iconOnTrack = 0xFF5C5C63.toInt(), iconOnFill = 0xFFFFFFFF.toInt(),
        dots = 0xFF3A3A3F.toInt(), glass = false
    )

    private val glass = PanelTheme(
        card = 0x70161A26.toInt(), cardStroke = 0x00000000,
        track = 0x38FFFFFF.toInt(), fillTop = 0xF2FFFFFF.toInt(), fillBottom = 0xB8FFFFFF.toInt(),
        iconOnTrack = 0xEBFFFFFF.toInt(), iconOnFill = 0xFF1B1D24.toInt(),
        dots = 0xF0FFFFFF.toInt(), glass = true
    )

    fun get(index: Int): PanelTheme = when (index) { 1 -> white; 2 -> glass; else -> dark }
}

package com.rainclass.pro.core.designsystem.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Exact hairline stroke icon library ported directly from the confirmed Apple Scheme A
 * HTML blueprint (`docs/style-lab/index.html` `paths` & `ic()`), using 24x24 viewBox,
 * 1.8dp default stroke (2.25dp active nav), round caps, and round joins.
 */
object RainIcons {
    private val STROKE_COLOR = SolidColor(Color.Black)

    private fun strokeIcon(
        name: String,
        pathData: String,
        strokeWidth: Float = 1.8f,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            stroke = STROKE_COLOR,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

    private const val HOME_PATH = "M3 10L12 3l9 7v11h-7v-7h-4v7H3Z"
    private const val BOARD_PATH = "M3 4h18v13H3ZM12 17v4m-4 0h8M7 9h6m-6 4h10"
    private const val FOLDER_PATH = "M2 6a2 2 0 0 1 2-2h6l2 3h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2ZM3 10h18"
    private const val AI_PATH = "M10 4Q9 12 2 13q7 1 8 9 1-8 8-9-7-1-8-9ZM19 2v6m-3-3h6"

    // Navigation icons (regular 1.8f + active 2.25f)
    val Home: ImageVector by lazy { strokeIcon("RainHome", HOME_PATH, 1.8f) }
    val HomeActive: ImageVector by lazy { strokeIcon("RainHomeActive", HOME_PATH, 2.25f) }

    val Board: ImageVector by lazy { strokeIcon("RainBoard", BOARD_PATH, 1.8f) }
    val BoardActive: ImageVector by lazy { strokeIcon("RainBoardActive", BOARD_PATH, 2.25f) }

    val Folder: ImageVector by lazy { strokeIcon("RainFolder", FOLDER_PATH, 1.8f) }
    val FolderActive: ImageVector by lazy { strokeIcon("RainFolderActive", FOLDER_PATH, 2.25f) }

    val Ai: ImageVector by lazy { strokeIcon("RainAi", AI_PATH, 1.8f) }
    val AiActive: ImageVector by lazy { strokeIcon("RainAiActive", AI_PATH, 2.25f) }

    // UI action icons
    val Copy: ImageVector by lazy { strokeIcon("RainCopy", "M8 8h13v13H8ZM16 5V3H3v13h2") }
    val Send: ImageVector by lazy { strokeIcon("RainSend", "M12 20V4M5 11l7-7 7 7") }
    val More: ImageVector by lazy { strokeIcon("RainMore", "M4 12h1m6 0h1m6 0h1") }
    val Down: ImageVector by lazy { strokeIcon("RainDown", "M6 9l6 6 6-6") }
    val Right: ImageVector by lazy { strokeIcon("RainRight", "M9 6l6 6-6 6") }
    val Back: ImageVector by lazy { strokeIcon("RainBack", "M14 5l-7 7 7 7") }
    val Check: ImageVector by lazy { strokeIcon("RainCheck", "M4 12l5 5L20 6") }
    val Full: ImageVector by lazy { strokeIcon("RainFull", "M3 9V3h6m6 0h6v6m0 6v6h-6m-6 0H3v-6") }
    val Close: ImageVector by lazy { strokeIcon("RainClose", "M5 5l14 14M5 19L19 5") }
    val Moon: ImageVector by lazy { strokeIcon("RainMoon", "M20 15A9 9 0 0 1 9 3a9 9 0 1 0 11 12Z") }
    val Sun: ImageVector by lazy { strokeIcon("RainSun", "M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1 1m12 12l1 1M5 19l1-1M18 6l1-1M17 12a5 5 0 1 0-10 0a5 5 0 1 0 10 0") }
    val Search: ImageVector by lazy { strokeIcon("RainSearch", "M17 10a7 7 0 1 0-14 0a7 7 0 1 0 14 0Zm-2 5l6 6") }
    val Download: ImageVector by lazy { strokeIcon("RainDownload", "M12 3v12m-5-5l5 5 5-5M3 16v4h18v-4") }
    val Key: ImageVector by lazy { strokeIcon("RainKey", "M11 12a4.5 4.5 0 1 0-9 0a4.5 4.5 0 1 0 9 0Zm0 0h11m-3 0v3m-4-3v2") }
    val History: ImageVector by lazy { strokeIcon("RainHistory", "M3 5v5h5M3 10a9 9 0 1 1 1 7m8-10v5l3 2") }
    val Add: ImageVector by lazy { strokeIcon("RainAdd", "M4 4h16v14H8l-4 3ZM8 11h8m-4-4v8") }
    val Settings: ImageVector by lazy { strokeIcon("RainSettings", "M3 6h5m4 0h9M3 12h10m4 0h4M3 18h4m4 0h10M8 4v4h4V4ZM13 10v4h4v-4ZM7 16v4h4v-4Z") }
    val Book: ImageVector by lazy { strokeIcon("RainBook", "M12 6Q7 3 2 5v14q5-2 10 1q5-3 10-1V5q-5-2-10 1v14") }
    val Bell: ImageVector by lazy { strokeIcon("RainBell", "M4 17h16l-2-4V9a6 6 0 0 0-12 0v4Zm6 3q2 3 4 0") }
    val Person: ImageVector by lazy { strokeIcon("RainPerson", "M16 8a4 4 0 1 1-8 0a4 4 0 1 1 8 0ZM4 21a8 7 0 0 1 16 0") }
    val Grid: ImageVector by lazy { strokeIcon("RainGrid", "M3 3h7v7H3Zm11 0h7v7h-7ZM3 14h7v7H3Zm11 0h7v7h-7Z") }
    val Photo: ImageVector by lazy { strokeIcon("RainPhoto", "M3 4h18v16H3Zm0 13l6-6 4 4 3-3 5 5M14 8h1") }
    val Clip: ImageVector by lazy { strokeIcon("RainClip", "M8 13l6-6a3 3 0 0 1 4 4L9 20a5 5 0 0 1-7-7L13 2") }
    val Plus: ImageVector by lazy { strokeIcon("RainPlus", "M12 4v16M4 12h16") }
    val Camera: ImageVector by lazy { strokeIcon("RainCamera", "M4 6h4l2-3h4l2 3h4a2 2 0 0 1 2 2v11H2V8a2 2 0 0 1 2-2ZM16 12a4 4 0 1 0-8 0a4 4 0 1 0 8 0") }
    val CurrentPage: ImageVector by lazy { strokeIcon("RainCurrentPage", "M5 3h10l4 4v14H5ZM14 3v5h5M8 12h8M8 16h8") }
    val Layers: ImageVector by lazy { strokeIcon("RainLayers", "M12 3l10 5-10 5L2 8ZM2 12l10 5 10-5M2 16l10 5 10-5") }
}

package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight 24x24 vector icon set replacing the ~83 MB material-icons-extended artifact.
 * Keeps the APK under 25 MB and reduces DEX loading overhead at startup.
 */
object RiscoIcons {

    private fun outlined(
        name: String,
        autoMirror: Boolean = false,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

    private fun filled(
        name: String,
        autoMirror: Boolean = false,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathBuilder = block
        )
    }.build()

    val AccountBalance: ImageVector by lazy {
        outlined("AccountBalance") {
            moveTo(3f, 9f); lineTo(12f, 3f); lineTo(21f, 9f); close()
            moveTo(5f, 10f); lineTo(5f, 18f)
            moveTo(9.5f, 10f); lineTo(9.5f, 18f)
            moveTo(14.5f, 10f); lineTo(14.5f, 18f)
            moveTo(19f, 10f); lineTo(19f, 18f)
            moveTo(3f, 20f); lineTo(21f, 20f)
        }
    }

    val AlternateEmail: ImageVector by lazy {
        outlined("AlternateEmail") {
            moveTo(16f, 12f)
            curveTo(16f, 14.2f, 14.2f, 16f, 12f, 16f)
            curveTo(9.8f, 16f, 8f, 14.2f, 8f, 12f)
            curveTo(8f, 9.8f, 9.8f, 8f, 12f, 8f)
            curveTo(14.2f, 8f, 16f, 9.8f, 16f, 12f)
            lineTo(16f, 13.2f)
            curveTo(16f, 14.9f, 17.3f, 16f, 18.8f, 16f)
            curveTo(20.2f, 16f, 21f, 14.6f, 21f, 12f)
            curveTo(21f, 7f, 17f, 3f, 12f, 3f)
            curveTo(7f, 3f, 3f, 7f, 3f, 12f)
            curveTo(3f, 17f, 7f, 21f, 12f, 21f)
            curveTo(14.1f, 21f, 16f, 20.3f, 17.5f, 19.1f)
        }
    }

    val Analytics: ImageVector by lazy {
        filled("Analytics") {
            moveTo(5f, 3f); lineTo(19f, 3f); curveTo(20.1f, 3f, 21f, 3.9f, 21f, 5f)
            lineTo(21f, 19f); curveTo(21f, 20.1f, 20.1f, 21f, 19f, 21f)
            lineTo(5f, 21f); curveTo(3.9f, 21f, 3f, 20.1f, 3f, 19f)
            lineTo(3f, 5f); curveTo(3f, 3.9f, 3.9f, 3f, 5f, 3f); close()
            moveTo(7f, 17f); lineTo(9f, 17f); lineTo(9f, 12f); lineTo(7f, 12f); close()
            moveTo(11f, 17f); lineTo(13f, 17f); lineTo(13f, 8f); lineTo(11f, 8f); close()
            moveTo(15f, 17f); lineTo(17f, 17f); lineTo(17f, 10.5f); lineTo(15f, 10.5f); close()
        }
    }

    val AutoAwesome: ImageVector by lazy {
        filled("AutoAwesome") {
            moveTo(11f, 2.5f); lineTo(13.1f, 8.9f); lineTo(19.5f, 11f)
            lineTo(13.1f, 13.1f); lineTo(11f, 19.5f); lineTo(8.9f, 13.1f)
            lineTo(2.5f, 11f); lineTo(8.9f, 8.9f); close()
            moveTo(19f, 2f); lineTo(19.9f, 4.6f); lineTo(22.5f, 5.5f)
            lineTo(19.9f, 6.4f); lineTo(19f, 9f); lineTo(18.1f, 6.4f)
            lineTo(15.5f, 5.5f); lineTo(18.1f, 4.6f); close()
            moveTo(18.5f, 15.5f); lineTo(19.2f, 17.5f); lineTo(21.2f, 18.2f)
            lineTo(19.2f, 18.9f); lineTo(18.5f, 20.9f); lineTo(17.8f, 18.9f)
            lineTo(15.8f, 18.2f); lineTo(17.8f, 17.5f); close()
        }
    }

    val Backspace: ImageVector by lazy {
        outlined("Backspace", autoMirror = true) {
            moveTo(9f, 5f); lineTo(20f, 5f); curveTo(21f, 5f, 21.5f, 5.7f, 21.5f, 6.7f)
            lineTo(21.5f, 17.3f); curveTo(21.5f, 18.3f, 21f, 19f, 20f, 19f)
            lineTo(9f, 19f); lineTo(3f, 12f); close()
            moveTo(12f, 9.5f); lineTo(17f, 14.5f)
            moveTo(17f, 9.5f); lineTo(12f, 14.5f)
        }
    }

    val BookFilled: ImageVector by lazy {
        filled("BookFilled") {
            moveTo(6f, 2f); lineTo(18f, 2f); curveTo(19.1f, 2f, 20f, 2.9f, 20f, 4f)
            lineTo(20f, 20f); curveTo(20f, 21.1f, 19.1f, 22f, 18f, 22f)
            lineTo(6f, 22f); curveTo(4.9f, 22f, 4f, 21.1f, 4f, 20f)
            lineTo(4f, 4f); curveTo(4f, 2.9f, 4.9f, 2f, 6f, 2f); close()
            moveTo(8f, 4f); lineTo(8f, 11.5f); lineTo(10.5f, 9.8f); lineTo(13f, 11.5f); lineTo(13f, 4f); close()
        }
    }

    val BookOutlined: ImageVector by lazy {
        outlined("BookOutlined") {
            moveTo(6.5f, 3f); lineTo(18f, 3f); curveTo(19f, 3f, 19.5f, 3.6f, 19.5f, 4.5f)
            lineTo(19.5f, 19.5f); curveTo(19.5f, 20.4f, 19f, 21f, 18f, 21f)
            lineTo(6.5f, 21f); curveTo(5.4f, 21f, 4.5f, 20.1f, 4.5f, 19f)
            lineTo(4.5f, 5f); curveTo(4.5f, 3.9f, 5.4f, 3f, 6.5f, 3f); close()
            moveTo(8.5f, 3f); lineTo(8.5f, 11f); lineTo(11f, 9.2f); lineTo(13.5f, 11f); lineTo(13.5f, 3f)
        }
    }

    val BugReport: ImageVector by lazy {
        outlined("BugReport") {
            moveTo(9f, 7f); curveTo(9f, 5.3f, 10.3f, 4f, 12f, 4f); curveTo(13.7f, 4f, 15f, 5.3f, 15f, 7f)
            moveTo(7f, 11f); curveTo(7f, 8.8f, 9.2f, 7.5f, 12f, 7.5f); curveTo(14.8f, 7.5f, 17f, 8.8f, 17f, 11f)
            lineTo(17f, 15f); curveTo(17f, 18f, 14.8f, 20f, 12f, 20f); curveTo(9.2f, 20f, 7f, 18f, 7f, 15f); close()
            moveTo(4f, 10f); lineTo(7f, 10.8f)
            moveTo(20f, 10f); lineTo(17f, 10.8f)
            moveTo(3.5f, 14f); lineTo(7f, 14f)
            moveTo(20.5f, 14f); lineTo(17f, 14f)
            moveTo(4.5f, 18.5f); lineTo(7.4f, 17.1f)
            moveTo(19.5f, 18.5f); lineTo(16.6f, 17.1f)
            moveTo(10f, 12.2f); lineTo(14f, 12.2f)
            moveTo(10f, 15.6f); lineTo(14f, 15.6f)
        }
    }

    val CalculateFilled: ImageVector by lazy {
        filled("CalculateFilled") {
            moveTo(5f, 3f); lineTo(19f, 3f); curveTo(20.1f, 3f, 21f, 3.9f, 21f, 5f)
            lineTo(21f, 19f); curveTo(21f, 20.1f, 20.1f, 21f, 19f, 21f)
            lineTo(5f, 21f); curveTo(3.9f, 21f, 3f, 20.1f, 3f, 19f)
            lineTo(3f, 5f); curveTo(3f, 3.9f, 3.9f, 3f, 5f, 3f); close()
            moveTo(6.5f, 6f); lineTo(6.5f, 9f); lineTo(17.5f, 9f); lineTo(17.5f, 6f); close()
            moveTo(7f, 12f); lineTo(7f, 14f); lineTo(9f, 14f); lineTo(9f, 12f); close()
            moveTo(11f, 12f); lineTo(11f, 14f); lineTo(13f, 14f); lineTo(13f, 12f); close()
            moveTo(15f, 12f); lineTo(15f, 18f); lineTo(17f, 18f); lineTo(17f, 12f); close()
            moveTo(7f, 16f); lineTo(7f, 18f); lineTo(9f, 18f); lineTo(9f, 16f); close()
            moveTo(11f, 16f); lineTo(11f, 18f); lineTo(13f, 18f); lineTo(13f, 16f); close()
        }
    }

    val CalculateOutlined: ImageVector by lazy {
        outlined("CalculateOutlined") {
            moveTo(5f, 3f); lineTo(19f, 3f); curveTo(20f, 3f, 21f, 4f, 21f, 5f)
            lineTo(21f, 19f); curveTo(21f, 20f, 20f, 21f, 19f, 21f)
            lineTo(5f, 21f); curveTo(4f, 21f, 3f, 20f, 3f, 19f)
            lineTo(3f, 5f); curveTo(3f, 4f, 4f, 3f, 5f, 3f); close()
            moveTo(7f, 7f); lineTo(17f, 7f)
            moveTo(8f, 12f); lineTo(8.5f, 12f)
            moveTo(12f, 12f); lineTo(12.5f, 12f)
            moveTo(16f, 12f); lineTo(16f, 17f)
            moveTo(8f, 16.5f); lineTo(8.5f, 16.5f)
            moveTo(12f, 16.5f); lineTo(12.5f, 16.5f)
        }
    }

    val CloudDone: ImageVector by lazy {
        outlined("CloudDone") {
            moveTo(7f, 18f); lineTo(17.5f, 18f)
            curveTo(19.7f, 18f, 21.5f, 16.3f, 21.5f, 14.1f)
            curveTo(21.5f, 12.1f, 20f, 10.4f, 18.1f, 10.2f)
            curveTo(17.4f, 7.2f, 14.7f, 5f, 11.5f, 5f)
            curveTo(7.9f, 5f, 5f, 7.9f, 4.9f, 11.5f)
            curveTo(3.5f, 12f, 2.5f, 13.4f, 2.5f, 15f)
            curveTo(2.5f, 16.7f, 3.8f, 18f, 5.5f, 18f); close()
            moveTo(9f, 13.2f); lineTo(11.1f, 15.3f); lineTo(15.2f, 11.2f)
        }
    }

    val CloudSync: ImageVector by lazy {
        outlined("CloudSync") {
            moveTo(7f, 17.5f); lineTo(17.5f, 17.5f)
            curveTo(19.7f, 17.5f, 21.5f, 15.8f, 21.5f, 13.6f)
            curveTo(21.5f, 11.6f, 20f, 9.9f, 18.1f, 9.7f)
            curveTo(17.4f, 6.7f, 14.7f, 4.5f, 11.5f, 4.5f)
            curveTo(7.9f, 4.5f, 5f, 7.4f, 4.9f, 11f)
            curveTo(3.5f, 11.5f, 2.5f, 12.9f, 2.5f, 14.5f)
            curveTo(2.5f, 16.2f, 3.8f, 17.5f, 5.5f, 17.5f); close()
            moveTo(10f, 12.8f); curveTo(10.5f, 11.4f, 12.1f, 10.7f, 13.6f, 11.3f); lineTo(14.5f, 11.9f)
            moveTo(14f, 14.4f); curveTo(13.4f, 15.4f, 11.9f, 15.8f, 10.6f, 15.2f)
        }
    }

    val ConstructionFilled: ImageVector by lazy {
        filled("ConstructionFilled") {
            moveTo(14.7f, 6.3f); lineTo(17.7f, 9.3f); lineTo(8.4f, 18.6f); lineTo(5.4f, 15.6f); close()
            moveTo(16.1f, 4.9f); lineTo(17.5f, 3.5f)
            curveTo(18.3f, 2.7f, 19.6f, 2.7f, 20.4f, 3.5f)
            curveTo(21.2f, 4.3f, 21.2f, 5.6f, 20.4f, 6.4f)
            lineTo(19f, 7.8f); close()
            moveTo(4f, 17f); lineTo(7f, 20f); lineTo(3f, 21f); close()
        }
    }

    val ConstructionOutlined: ImageVector by lazy {
        outlined("ConstructionOutlined") {
            moveTo(14.5f, 6.5f); lineTo(17.5f, 9.5f)
            moveTo(4f, 20f); lineTo(8f, 19f); lineTo(19f, 8f)
            curveTo(20f, 7f, 20f, 5.5f, 19f, 4.5f)
            curveTo(18f, 3.5f, 16.5f, 3.5f, 15.5f, 4.5f)
            lineTo(4.5f, 15.5f); close()
        }
    }

    val ContentCopy: ImageVector by lazy {
        outlined("ContentCopy") {
            moveTo(9f, 9f); lineTo(18f, 9f); curveTo(19.1f, 9f, 20f, 9.9f, 20f, 11f)
            lineTo(20f, 20f); curveTo(20f, 21.1f, 19.1f, 22f, 18f, 22f)
            lineTo(9f, 22f); curveTo(7.9f, 22f, 7f, 21.1f, 7f, 20f)
            lineTo(7f, 11f); curveTo(7f, 9.9f, 7.9f, 9f, 9f, 9f); close()
            moveTo(15f, 9f); lineTo(15f, 5f); curveTo(15f, 3.9f, 14.1f, 3f, 13f, 3f)
            lineTo(5f, 3f); curveTo(3.9f, 3f, 3f, 3.9f, 3f, 5f)
            lineTo(3f, 14f); curveTo(3f, 15.1f, 3.9f, 16f, 5f, 16f); lineTo(7f, 16f)
        }
    }

    val DeleteForever: ImageVector by lazy {
        outlined("DeleteForever") {
            moveTo(4f, 6.5f); lineTo(20f, 6.5f)
            moveTo(9f, 6.5f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 6.5f)
            moveTo(6.5f, 6.5f); lineTo(7.5f, 20f); lineTo(16.5f, 20f); lineTo(17.5f, 6.5f)
            moveTo(9.8f, 11f); lineTo(14.2f, 15.4f)
            moveTo(14.2f, 11f); lineTo(9.8f, 15.4f)
        }
    }

    val DeleteOutline: ImageVector by lazy {
        outlined("DeleteOutline") {
            moveTo(4f, 6.5f); lineTo(20f, 6.5f)
            moveTo(9f, 6.5f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 6.5f)
            moveTo(6.5f, 6.5f); lineTo(7.5f, 20f); lineTo(16.5f, 20f); lineTo(17.5f, 6.5f)
            moveTo(10f, 11f); lineTo(10f, 16.5f)
            moveTo(14f, 11f); lineTo(14f, 16.5f)
        }
    }

    val DeleteSweep: ImageVector by lazy {
        outlined("DeleteSweep") {
            moveTo(4f, 7f); lineTo(13.5f, 7f)
            moveTo(6.5f, 7f); lineTo(6.5f, 4.5f); lineTo(11f, 4.5f); lineTo(11f, 7f)
            moveTo(5.2f, 7f); lineTo(6f, 19f); lineTo(11.5f, 19f); lineTo(12.3f, 7f)
            moveTo(15.5f, 9f); lineTo(21f, 9f)
            moveTo(15.5f, 13f); lineTo(20f, 13f)
            moveTo(15.5f, 17f); lineTo(18.5f, 17f)
        }
    }

    val ErrorOutline: ImageVector by lazy {
        outlined("ErrorOutline") {
            moveTo(12f, 3f)
            curveTo(17f, 3f, 21f, 7f, 21f, 12f)
            curveTo(21f, 17f, 17f, 21f, 12f, 21f)
            curveTo(7f, 21f, 3f, 17f, 3f, 12f)
            curveTo(3f, 7f, 7f, 3f, 12f, 3f); close()
            moveTo(12f, 7.5f); lineTo(12f, 13f)
            moveTo(12f, 16.2f); lineTo(12f, 16.7f)
        }
    }

    val ExpandLess: ImageVector by lazy {
        outlined("ExpandLess") {
            moveTo(6f, 15f); lineTo(12f, 9f); lineTo(18f, 15f)
        }
    }

    val ExpandMore: ImageVector by lazy {
        outlined("ExpandMore") {
            moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
        }
    }

    val Fingerprint: ImageVector by lazy {
        outlined("Fingerprint") {
            moveTo(6f, 7.2f); curveTo(7.5f, 4.9f, 9.6f, 3.8f, 12f, 3.8f); curveTo(14.4f, 3.8f, 16.5f, 4.9f, 18f, 7.2f)
            moveTo(4.8f, 12f); curveTo(4.8f, 8.2f, 8f, 6.2f, 12f, 6.2f); curveTo(16f, 6.2f, 19.2f, 8.2f, 19.2f, 12f); lineTo(19.2f, 14f)
            moveTo(7.5f, 14.5f); lineTo(7.5f, 11.8f); curveTo(7.5f, 9.5f, 9.5f, 8.6f, 12f, 8.6f); curveTo(14.5f, 8.6f, 16.5f, 9.8f, 16.5f, 12.2f); lineTo(16.5f, 16f)
            moveTo(10f, 18.8f); curveTo(10f, 16f, 10f, 13.5f, 10f, 12.1f); curveTo(10f, 11f, 10.9f, 10.6f, 12f, 10.6f); curveTo(13.1f, 10.6f, 14f, 11.2f, 14f, 12.5f); lineTo(14f, 18.6f)
            moveTo(12f, 13f); lineTo(12f, 20.2f)
        }
    }

    val HealthAndSafetyFilled: ImageVector by lazy {
        filled("HealthAndSafetyFilled") {
            moveTo(12f, 2f); lineTo(4f, 5.5f); lineTo(4f, 11.2f)
            curveTo(4f, 16.5f, 7.4f, 20.9f, 12f, 22.3f)
            curveTo(16.6f, 20.9f, 20f, 16.5f, 20f, 11.2f)
            lineTo(20f, 5.5f); close()
            moveTo(10.7f, 7.8f); lineTo(13.3f, 7.8f); lineTo(13.3f, 10.7f)
            lineTo(16.2f, 10.7f); lineTo(16.2f, 13.3f); lineTo(13.3f, 13.3f)
            lineTo(13.3f, 16.2f); lineTo(10.7f, 16.2f); lineTo(10.7f, 13.3f)
            lineTo(7.8f, 13.3f); lineTo(7.8f, 10.7f); lineTo(10.7f, 10.7f); close()
        }
    }

    val HealthAndSafetyOutlined: ImageVector by lazy {
        outlined("HealthAndSafetyOutlined") {
            moveTo(12f, 3f); lineTo(5f, 6f); lineTo(5f, 11.2f)
            curveTo(5f, 15.8f, 8f, 19.6f, 12f, 21f)
            curveTo(16f, 19.6f, 19f, 15.8f, 19f, 11.2f)
            lineTo(19f, 6f); close()
            moveTo(12f, 8.5f); lineTo(12f, 15.5f)
            moveTo(8.5f, 12f); lineTo(15.5f, 12f)
        }
    }

    val ImageIcon: ImageVector by lazy {
        outlined("ImageIcon") {
            moveTo(4f, 5f); lineTo(20f, 5f); curveTo(20.6f, 5f, 21f, 5.4f, 21f, 6f)
            lineTo(21f, 18f); curveTo(21f, 18.6f, 20.6f, 19f, 20f, 19f)
            lineTo(4f, 19f); curveTo(3.4f, 19f, 3f, 18.6f, 3f, 18f)
            lineTo(3f, 6f); curveTo(3f, 5.4f, 3.4f, 5f, 4f, 5f); close()
            moveTo(5.5f, 16.5f); lineTo(10f, 11.5f); lineTo(13.2f, 14.8f)
            lineTo(15.5f, 12.6f); lineTo(18.5f, 16.5f)
            moveTo(8.5f, 9f); lineTo(8.6f, 9f)
        }
    }

    val Logout: ImageVector by lazy {
        outlined("Logout", autoMirror = true) {
            moveTo(10f, 4f); lineTo(5f, 4f); curveTo(4.2f, 4f, 3.5f, 4.7f, 3.5f, 5.5f)
            lineTo(3.5f, 18.5f); curveTo(3.5f, 19.3f, 4.2f, 20f, 5f, 20f); lineTo(10f, 20f)
            moveTo(15f, 8f); lineTo(20f, 12f); lineTo(15f, 16f)
            moveTo(9.5f, 12f); lineTo(19.5f, 12f)
        }
    }

    val Mic: ImageVector by lazy {
        outlined("Mic") {
            moveTo(9f, 6f); curveTo(9f, 4.3f, 10.3f, 3f, 12f, 3f); curveTo(13.7f, 3f, 15f, 4.3f, 15f, 6f)
            lineTo(15f, 11f); curveTo(15f, 12.7f, 13.7f, 14f, 12f, 14f); curveTo(10.3f, 14f, 9f, 12.7f, 9f, 11f); close()
            moveTo(6f, 11f); curveTo(6f, 14.3f, 8.7f, 17f, 12f, 17f); curveTo(15.3f, 17f, 18f, 14.3f, 18f, 11f)
            moveTo(12f, 17f); lineTo(12f, 21f)
            moveTo(8.5f, 21f); lineTo(15.5f, 21f)
        }
    }

    val Policy: ImageVector by lazy {
        outlined("Policy") {
            moveTo(12f, 3f); lineTo(5f, 6f); lineTo(5f, 11.2f)
            curveTo(5f, 15.8f, 8f, 19.6f, 12f, 21f)
            curveTo(16f, 19.6f, 19f, 15.8f, 19f, 11.2f)
            lineTo(19f, 6f); close()
            moveTo(11.5f, 9f)
            curveTo(13.2f, 9f, 14.5f, 10.3f, 14.5f, 12f)
            curveTo(14.5f, 13.7f, 13.2f, 15f, 11.5f, 15f)
            curveTo(9.8f, 15f, 8.5f, 13.7f, 8.5f, 12f)
            curveTo(8.5f, 10.3f, 9.8f, 9f, 11.5f, 9f); close()
            moveTo(13.8f, 14.3f); lineTo(16.2f, 16.7f)
        }
    }

    val Psychology: ImageVector by lazy {
        outlined("Psychology") {
            moveTo(12f, 4f); curveTo(8.1f, 4f, 5f, 7.1f, 5f, 11f)
            curveTo(5f, 13.4f, 6.2f, 15.5f, 8f, 16.8f); lineTo(8f, 20f); lineTo(15f, 20f); lineTo(15f, 17.5f)
            curveTo(17.4f, 16.4f, 19f, 13.9f, 19f, 11f)
            curveTo(19f, 7.1f, 15.9f, 4f, 12f, 4f); close()
            moveTo(12f, 8.5f); lineTo(12f, 13.5f)
            moveTo(9.5f, 11f); lineTo(14.5f, 11f)
        }
    }

    val Security: ImageVector by lazy {
        outlined("Security") {
            moveTo(12f, 3f); lineTo(5f, 6f); lineTo(5f, 11.2f)
            curveTo(5f, 15.8f, 8f, 19.6f, 12f, 21f)
            curveTo(16f, 19.6f, 19f, 15.8f, 19f, 11.2f)
            lineTo(19f, 6f); close()
            moveTo(12f, 3f); lineTo(12f, 21f)
            moveTo(5f, 11.5f); lineTo(19f, 11.5f)
        }
    }

    val ShieldFilled: ImageVector by lazy {
        filled("ShieldFilled") {
            moveTo(12f, 2f); lineTo(4f, 5.5f); lineTo(4f, 11.2f)
            curveTo(4f, 16.5f, 7.4f, 20.9f, 12f, 22.3f)
            curveTo(16.6f, 20.9f, 20f, 16.5f, 20f, 11.2f)
            lineTo(20f, 5.5f); close()
        }
    }

    val ShieldOutlined: ImageVector by lazy {
        outlined("ShieldOutlined") {
            moveTo(12f, 3f); lineTo(5f, 6f); lineTo(5f, 11.2f)
            curveTo(5f, 15.8f, 8f, 19.6f, 12f, 21f)
            curveTo(16f, 19.6f, 19f, 15.8f, 19f, 11.2f)
            lineTo(19f, 6f); close()
        }
    }

    val ShowChart: ImageVector by lazy {
        outlined("ShowChart") {
            moveTo(3f, 16.5f); lineTo(9f, 10.5f); lineTo(13.5f, 15f); lineTo(21f, 7.5f)
        }
    }

    val Timer: ImageVector by lazy {
        outlined("Timer") {
            moveTo(9f, 3f); lineTo(15f, 3f)
            moveTo(12f, 3f); lineTo(12f, 6f)
            moveTo(12f, 6f)
            curveTo(16.1f, 6f, 19.5f, 9.4f, 19.5f, 13.5f)
            curveTo(19.5f, 17.6f, 16.1f, 21f, 12f, 21f)
            curveTo(7.9f, 21f, 4.5f, 17.6f, 4.5f, 13.5f)
            curveTo(4.5f, 9.4f, 7.9f, 6f, 12f, 6f); close()
            moveTo(12f, 9.5f); lineTo(12f, 13.8f); lineTo(15f, 15.5f)
        }
    }

    val TrendingDown: ImageVector by lazy {
        outlined("TrendingDown") {
            moveTo(3f, 7.5f); lineTo(9.5f, 14f); lineTo(13.5f, 10f); lineTo(21f, 17.5f)
            moveTo(16f, 17.5f); lineTo(21f, 17.5f); lineTo(21f, 12.5f)
        }
    }

    val TrendingUp: ImageVector by lazy {
        outlined("TrendingUp") {
            moveTo(3f, 16.5f); lineTo(9.5f, 10f); lineTo(13.5f, 14f); lineTo(21f, 6.5f)
            moveTo(16f, 6.5f); lineTo(21f, 6.5f); lineTo(21f, 11.5f)
        }
    }

    val VerifiedUser: ImageVector by lazy {
        outlined("VerifiedUser") {
            moveTo(12f, 3f); lineTo(5f, 6f); lineTo(5f, 11.2f)
            curveTo(5f, 15.8f, 8f, 19.6f, 12f, 21f)
            curveTo(16f, 19.6f, 19f, 15.8f, 19f, 11.2f)
            lineTo(19f, 6f); close()
            moveTo(8.8f, 12.2f); lineTo(11f, 14.4f); lineTo(15.5f, 9.9f)
        }
    }

    val WarningAmber: ImageVector by lazy {
        outlined("WarningAmber") {
            moveTo(12f, 3.8f); lineTo(21f, 19.5f); lineTo(3f, 19.5f); close()
            moveTo(12f, 10f); lineTo(12f, 14f)
            moveTo(12f, 16.8f); lineTo(12f, 17.2f)
        }
    }

    val WorkspacePremium: ImageVector by lazy {
        outlined("WorkspacePremium") {
            moveTo(12f, 4f)
            curveTo(15.3f, 4f, 18f, 6.7f, 18f, 10f)
            curveTo(18f, 13.3f, 15.3f, 16f, 12f, 16f)
            curveTo(8.7f, 16f, 6f, 13.3f, 6f, 10f)
            curveTo(6f, 6.7f, 8.7f, 4f, 12f, 4f); close()
            moveTo(8.5f, 14.9f); lineTo(7.5f, 21f); lineTo(12f, 18.8f); lineTo(16.5f, 21f); lineTo(15.5f, 14.9f)
            moveTo(12f, 7.3f); lineTo(12.9f, 9.1f); lineTo(14.8f, 9.4f); lineTo(13.4f, 10.7f)
            lineTo(13.7f, 12.6f); lineTo(12f, 11.7f); lineTo(10.3f, 12.6f); lineTo(10.6f, 10.7f)
            lineTo(9.2f, 9.4f); lineTo(11.1f, 9.1f); close()
        }
    }

    val HomeFilled: ImageVector by lazy {
        filled("HomeFilled") {
            moveTo(10.6f, 3.2f)
            curveTo(11.4f, 2.5f, 12.6f, 2.5f, 13.4f, 3.2f)
            lineTo(20f, 8.7f)
            curveTo(20.6f, 9.2f, 21f, 10f, 21f, 10.8f)
            lineTo(21f, 19f)
            curveTo(21f, 20.4f, 19.9f, 21.5f, 18.5f, 21.5f)
            lineTo(5.5f, 21.5f)
            curveTo(4.1f, 21.5f, 3f, 20.4f, 3f, 19f)
            lineTo(3f, 10.8f)
            curveTo(3f, 10f, 3.4f, 9.2f, 4f, 8.7f)
            close()
        }
    }

    val HomeOutlined: ImageVector by lazy {
        outlined("HomeOutlined") {
            moveTo(4f, 10.2f); lineTo(12f, 3.5f); lineTo(20f, 10.2f)
            lineTo(20f, 19f); curveTo(20f, 19.8f, 19.3f, 20.5f, 18.5f, 20.5f)
            lineTo(5.5f, 20.5f); curveTo(4.7f, 20.5f, 4f, 19.8f, 4f, 19f); close()
            moveTo(12f, 14f); lineTo(12f, 17f)
        }
    }

    val BarChart: ImageVector by lazy {
        outlined("BarChart") {
            moveTo(5f, 20f); lineTo(5f, 12f); lineTo(8.5f, 12f); lineTo(8.5f, 20f); close()
            moveTo(10.3f, 20f); lineTo(10.3f, 5f); lineTo(13.8f, 5f); lineTo(13.8f, 20f); close()
            moveTo(15.6f, 20f); lineTo(15.6f, 9f); lineTo(19.1f, 9f); lineTo(19.1f, 20f); close()
        }
    }

    val SwapVert: ImageVector by lazy {
        outlined("SwapVert") {
            moveTo(8f, 5f); lineTo(8f, 19f)
            moveTo(4.5f, 8.5f); lineTo(8f, 5f); lineTo(11.5f, 8.5f)
            moveTo(16f, 19f); lineTo(16f, 5f)
            moveTo(12.5f, 15.5f); lineTo(16f, 19f); lineTo(19.5f, 15.5f)
        }
    }

    val Bolt: ImageVector by lazy {
        outlined("Bolt") {
            moveTo(13.5f, 2.5f); lineTo(5f, 13.5f); lineTo(11.5f, 13.5f)
            lineTo(10.5f, 21.5f); lineTo(19f, 10.5f); lineTo(12.5f, 10.5f); close()
        }
    }

    val WalletOutlined: ImageVector by lazy {
        outlined("WalletOutlined") {
            moveTo(4.5f, 7f); lineTo(19.5f, 7f); curveTo(20.6f, 7f, 21f, 7.8f, 21f, 8.8f)
            lineTo(21f, 18.2f); curveTo(21f, 19.3f, 20.2f, 20f, 19.2f, 20f)
            lineTo(4.8f, 20f); curveTo(3.8f, 20f, 3f, 19.2f, 3f, 18.2f)
            lineTo(3f, 6.2f); curveTo(3f, 4.9f, 4f, 4f, 5.2f, 4f); lineTo(17f, 4f)
            moveTo(16.2f, 13.5f); lineTo(21f, 13.5f)
        }
    }

    val HeadsetMic: ImageVector by lazy {
        outlined("HeadsetMic") {
            moveTo(5f, 14f); lineTo(5f, 12f)
            curveTo(5f, 7.8f, 8.1f, 4.5f, 12f, 4.5f)
            curveTo(15.9f, 4.5f, 19f, 7.8f, 19f, 12f); lineTo(19f, 14f)
            moveTo(5f, 12.5f); lineTo(6.5f, 12.5f); curveTo(7.3f, 12.5f, 8f, 13.2f, 8f, 14f)
            lineTo(8f, 16f); curveTo(8f, 16.8f, 7.3f, 17.5f, 6.5f, 17.5f); lineTo(5f, 17.5f); close()
            moveTo(19f, 12.5f); lineTo(17.5f, 12.5f); curveTo(16.7f, 12.5f, 16f, 13.2f, 16f, 14f)
            lineTo(16f, 16f); curveTo(16f, 16.8f, 16.7f, 17.5f, 17.5f, 17.5f); lineTo(19f, 17.5f); close()
            moveTo(18f, 17.5f); curveTo(18f, 19.6f, 16.2f, 20.5f, 13.5f, 20.5f); lineTo(11.5f, 20.5f)
        }
    }

    val PersonCircle: ImageVector by lazy {
        outlined("PersonCircle") {
            moveTo(12f, 3f)
            curveTo(17f, 3f, 21f, 7f, 21f, 12f)
            curveTo(21f, 17f, 17f, 21f, 12f, 21f)
            curveTo(7f, 21f, 3f, 17f, 3f, 12f)
            curveTo(3f, 7f, 7f, 3f, 12f, 3f); close()
            moveTo(12f, 7.8f)
            curveTo(13.6f, 7.8f, 14.8f, 9f, 14.8f, 10.6f)
            curveTo(14.8f, 12.2f, 13.6f, 13.4f, 12f, 13.4f)
            curveTo(10.4f, 13.4f, 9.2f, 12.2f, 9.2f, 10.6f)
            curveTo(9.2f, 9f, 10.4f, 7.8f, 12f, 7.8f); close()
            moveTo(6.8f, 18.6f)
            curveTo(8.1f, 16.4f, 10f, 15.6f, 12f, 15.6f)
            curveTo(14f, 15.6f, 15.9f, 16.4f, 17.2f, 18.6f)
        }
    }

    val Newspaper: ImageVector by lazy {
        outlined("Newspaper") {
            moveTo(4f, 5f); lineTo(19f, 5f); lineTo(19f, 19f)
            curveTo(19f, 20f, 18.2f, 20.5f, 17.2f, 20.5f); lineTo(5.8f, 20.5f)
            curveTo(4.8f, 20.5f, 4f, 19.7f, 4f, 18.7f); close()
            moveTo(7.5f, 9f); lineTo(15.5f, 9f)
            moveTo(7.5f, 13f); lineTo(12.5f, 13f)
            moveTo(7.5f, 16.5f); lineTo(15.5f, 16.5f)
        }
    }

    val KeyIcon: ImageVector by lazy {
        outlined("KeyIcon") {
            moveTo(8f, 15f)
            curveTo(5.2f, 15f, 3f, 12.8f, 3f, 10f)
            curveTo(3f, 7.2f, 5.2f, 5f, 8f, 5f)
            curveTo(10.8f, 5f, 13f, 7.2f, 13f, 10f)
            curveTo(13f, 12.8f, 10.8f, 15f, 8f, 15f); close()
            moveTo(13f, 10f); lineTo(21f, 10f)
            moveTo(18f, 10f); lineTo(18f, 13.5f)
            moveTo(21f, 10f); lineTo(21f, 13f)
        }
    }

    val StarFilled: ImageVector by lazy {
        filled("StarFilled") {
            moveTo(12f, 2.8f)
            lineTo(14.8f, 8.6f)
            lineTo(21.2f, 9.5f)
            lineTo(16.6f, 14f)
            lineTo(17.7f, 20.4f)
            lineTo(12f, 17.4f)
            lineTo(6.3f, 20.4f)
            lineTo(7.4f, 14f)
            lineTo(2.8f, 9.5f)
            lineTo(9.2f, 8.6f)
            close()
        }
    }

    val StarOutlined: ImageVector by lazy {
        outlined("StarOutlined") {
            moveTo(12f, 3.2f)
            lineTo(14.7f, 8.8f)
            lineTo(20.9f, 9.7f)
            lineTo(16.4f, 14.1f)
            lineTo(17.5f, 20.2f)
            lineTo(12f, 17.3f)
            lineTo(6.5f, 20.2f)
            lineTo(7.6f, 14.1f)
            lineTo(3.1f, 9.7f)
            lineTo(9.3f, 8.8f)
            close()
        }
    }

    val Flame: ImageVector by lazy {
        filled("Flame") {
            moveTo(13.2f, 2.4f)
            curveTo(13.5f, 5.2f, 17.8f, 7.6f, 17.8f, 12.6f)
            curveTo(17.8f, 16.5f, 15.2f, 20.2f, 12f, 21f)
            curveTo(8.5f, 20.2f, 6.2f, 16.8f, 6.2f, 13.1f)
            curveTo(6.2f, 10.7f, 7.4f, 8.8f, 8.6f, 7.5f)
            curveTo(8.5f, 9.2f, 9.4f, 10.3f, 10.4f, 10.3f)
            curveTo(10.1f, 7.4f, 11.4f, 4.4f, 13.2f, 2.4f)
            close()
        }
    }

    val Search: ImageVector by lazy {
        outlined("Search") {
            moveTo(10.8f, 3.8f)
            curveTo(14.6f, 3.8f, 17.8f, 6.9f, 17.8f, 10.8f)
            curveTo(17.8f, 14.6f, 14.6f, 17.8f, 10.8f, 17.8f)
            curveTo(6.9f, 17.8f, 3.8f, 14.6f, 3.8f, 10.8f)
            curveTo(3.8f, 6.9f, 6.9f, 3.8f, 10.8f, 3.8f)
            close()
            moveTo(16f, 16f); lineTo(20.6f, 20.6f)
        }
    }
}


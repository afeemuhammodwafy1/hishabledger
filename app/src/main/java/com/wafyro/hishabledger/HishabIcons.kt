package com.wafyro.hishabledger

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Unified custom optical icon language for Hishab Ledger 2.0.
 * Every icon shares balanced 24x24 geometry, 1.75px stroke weight, and rounded caps/joins.
 */
object HishabIcons {

    private fun lineIcon(
        name: String,
        strokeWidth: Float = 1.75f,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

    private fun filledIcon(
        name: String,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            stroke = null,
            pathBuilder = block
        )
    }.build()

    private fun dualIcon(
        name: String,
        fillBlock: PathBuilder.() -> Unit,
        strokeBlock: PathBuilder.() -> Unit,
        strokeWidth: Float = 1.75f
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black), fillAlpha = 0.16f, stroke = null, pathBuilder = fillBlock)
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = strokeBlock
        )
    }.build()

    // --- Navigation ---
    val Dashboard: ImageVector by lazy {
        lineIcon("hl_dashboard") {
            moveTo(4.5f, 10.5f); lineTo(12f, 4f); lineTo(19.5f, 10.5f)
            moveTo(6.5f, 9.5f); lineTo(6.5f, 19f); arcToRelative(1.5f, 1.5f, 0f, false, false, 1.5f, 1.5f)
            lineTo(16f, 20.5f); arcToRelative(1.5f, 1.5f, 0f, false, false, 1.5f, -1.5f); lineTo(17.5f, 9.5f)
            moveTo(10f, 20.5f); lineTo(10f, 15.5f); arcToRelative(2f, 2f, 0f, false, true, 4f, 0f); lineTo(14f, 20.5f)
        }
    }

    val DashboardFilled: ImageVector by lazy {
        dualIcon(
            "hl_dashboard_filled",
            fillBlock = {
                moveTo(12f, 4.2f); lineTo(19f, 10.2f); lineTo(17.5f, 10.2f); lineTo(17.5f, 19f)
                arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, 1.5f); lineTo(8f, 20.5f)
                arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, -1.5f); lineTo(6.5f, 10.2f); lineTo(5f, 10.2f); close()
            },
            strokeBlock = {
                moveTo(4.5f, 10.5f); lineTo(12f, 4f); lineTo(19.5f, 10.5f)
                moveTo(6.5f, 9.5f); lineTo(6.5f, 19f); arcToRelative(1.5f, 1.5f, 0f, false, false, 1.5f, 1.5f)
                lineTo(16f, 20.5f); arcToRelative(1.5f, 1.5f, 0f, false, false, 1.5f, -1.5f); lineTo(17.5f, 9.5f)
                moveTo(10f, 20.5f); lineTo(10f, 15.5f); arcToRelative(2f, 2f, 0f, false, true, 4f, 0f); lineTo(14f, 20.5f)
            },
            strokeWidth = 2f
        )
    }

    val Accounts: ImageVector by lazy {
        lineIcon("hl_accounts") {
            moveTo(9f, 11f); arcToRelative(3.2f, 3.2f, 0f, true, true, 0.01f, 0f)
            moveTo(3.5f, 19.5f); curveTo(3.5f, 16.2f, 6f, 14f, 9f, 14f); curveTo(12f, 14f, 14.5f, 16.2f, 14.5f, 19.5f)
            moveTo(15.2f, 10.2f); arcToRelative(2.6f, 2.6f, 0f, false, false, 0f, -4.6f)
            moveTo(17.2f, 14.3f); curveTo(19f, 14.8f, 20.5f, 16.6f, 20.5f, 19.2f)
        }
    }

    val AccountsFilled: ImageVector by lazy {
        dualIcon(
            "hl_accounts_filled",
            fillBlock = {
                moveTo(9f, 11f); arcToRelative(3.2f, 3.2f, 0f, true, true, 0.01f, 0f)
                moveTo(3.5f, 19.5f); curveTo(3.5f, 16.2f, 6f, 14f, 9f, 14f); curveTo(12f, 14f, 14.5f, 16.2f, 14.5f, 19.5f); close()
            },
            strokeBlock = {
                moveTo(9f, 11f); arcToRelative(3.2f, 3.2f, 0f, true, true, 0.01f, 0f)
                moveTo(3.5f, 19.5f); curveTo(3.5f, 16.2f, 6f, 14f, 9f, 14f); curveTo(12f, 14f, 14.5f, 16.2f, 14.5f, 19.5f)
                moveTo(15.2f, 10.2f); arcToRelative(2.6f, 2.6f, 0f, false, false, 0f, -4.6f)
                moveTo(17.2f, 14.3f); curveTo(19f, 14.8f, 20.5f, 16.6f, 20.5f, 19.2f)
            },
            strokeWidth = 2f
        )
    }

    val Reports: ImageVector by lazy {
        lineIcon("hl_reports") {
            moveTo(4.5f, 19.5f); lineTo(19.5f, 19.5f)
            moveTo(7f, 16.5f); lineTo(7f, 11.5f)
            moveTo(12f, 16.5f); lineTo(12f, 6.5f)
            moveTo(17f, 16.5f); lineTo(17f, 9.5f)
        }
    }

    val ReportsFilled: ImageVector by lazy {
        dualIcon(
            "hl_reports_filled",
            fillBlock = {
                moveTo(5.2f, 11.5f); lineTo(8.8f, 11.5f); lineTo(8.8f, 18.5f); lineTo(5.2f, 18.5f); close()
                moveTo(10.2f, 6.5f); lineTo(13.8f, 6.5f); lineTo(13.8f, 18.5f); lineTo(10.2f, 18.5f); close()
                moveTo(15.2f, 9.5f); lineTo(18.8f, 9.5f); lineTo(18.8f, 18.5f); lineTo(15.2f, 18.5f); close()
            },
            strokeBlock = {
                moveTo(4.5f, 19.5f); lineTo(19.5f, 19.5f)
                moveTo(7f, 16.5f); lineTo(7f, 11.5f)
                moveTo(12f, 16.5f); lineTo(12f, 6.5f)
                moveTo(17f, 16.5f); lineTo(17f, 9.5f)
            },
            strokeWidth = 2.1f
        )
    }

    val Settings: ImageVector by lazy {
        lineIcon("hl_settings") {
            moveTo(12f, 15f); arcToRelative(3f, 3f, 0f, true, true, 0.01f, 0f)
            moveTo(12f, 3.5f); lineTo(13.4f, 5.7f); lineTo(16f, 5.3f); lineTo(17f, 7.7f); lineTo(19.5f, 8.6f)
            lineTo(19.2f, 11.2f); lineTo(20.8f, 13.3f); lineTo(19.1f, 15.3f); lineTo(19.3f, 17.9f)
            lineTo(16.7f, 18.6f); lineTo(15.4f, 20.8f); lineTo(12.9f, 19.9f); lineTo(10.6f, 20.8f)
            lineTo(9.1f, 18.6f); lineTo(6.5f, 17.9f); lineTo(6.6f, 15.3f); lineTo(4.9f, 13.3f)
            lineTo(6.4f, 11.2f); lineTo(6.1f, 8.6f); lineTo(8.5f, 7.7f); lineTo(9.6f, 5.3f); lineTo(12f, 5.7f); close()
        }
    }

    val SettingsFilled: ImageVector by lazy {
        dualIcon(
            "hl_settings_filled",
            fillBlock = {
                moveTo(12f, 3.5f); lineTo(13.4f, 5.7f); lineTo(16f, 5.3f); lineTo(17f, 7.7f); lineTo(19.5f, 8.6f)
                lineTo(19.2f, 11.2f); lineTo(20.8f, 13.3f); lineTo(19.1f, 15.3f); lineTo(19.3f, 17.9f)
                lineTo(16.7f, 18.6f); lineTo(15.4f, 20.8f); lineTo(12.9f, 19.9f); lineTo(10.6f, 20.8f)
                lineTo(9.1f, 18.6f); lineTo(6.5f, 17.9f); lineTo(6.6f, 15.3f); lineTo(4.9f, 13.3f)
                lineTo(6.4f, 11.2f); lineTo(6.1f, 8.6f); lineTo(8.5f, 7.7f); lineTo(9.6f, 5.3f); lineTo(12f, 5.7f); close()
            },
            strokeBlock = {
                moveTo(12f, 15f); arcToRelative(3f, 3f, 0f, true, true, 0.01f, 0f)
                moveTo(12f, 3.5f); lineTo(13.4f, 5.7f); lineTo(16f, 5.3f); lineTo(17f, 7.7f); lineTo(19.5f, 8.6f)
                lineTo(19.2f, 11.2f); lineTo(20.8f, 13.3f); lineTo(19.1f, 15.3f); lineTo(19.3f, 17.9f)
                lineTo(16.7f, 18.6f); lineTo(15.4f, 20.8f); lineTo(12.9f, 19.9f); lineTo(10.6f, 20.8f)
                lineTo(9.1f, 18.6f); lineTo(6.5f, 17.9f); lineTo(6.6f, 15.3f); lineTo(4.9f, 13.3f)
                lineTo(6.4f, 11.2f); lineTo(6.1f, 8.6f); lineTo(8.5f, 7.7f); lineTo(9.6f, 5.3f); lineTo(12f, 5.7f); close()
            },
            strokeWidth = 1.9f
        )
    }

    // --- Entities & Ledger ---
    val Shop: ImageVector by lazy {
        lineIcon("hl_shop") {
            moveTo(4f, 9.5f); lineTo(5.6f, 4.8f); arcToRelative(1f, 1f, 0f, false, true, 0.95f, -0.7f)
            lineTo(17.45f, 4.1f); arcToRelative(1f, 1f, 0f, false, true, 0.95f, 0.7f); lineTo(20f, 9.5f)
            moveTo(4f, 9.5f); arcToRelative(2.67f, 2.67f, 0f, false, false, 5.33f, 0f)
            arcToRelative(2.67f, 2.67f, 0f, false, false, 5.34f, 0f)
            arcToRelative(2.67f, 2.67f, 0f, false, false, 5.33f, 0f)
            moveTo(5.5f, 12.2f); lineTo(5.5f, 19f); arcToRelative(1.5f, 1.5f, 0f, false, false, 1.5f, 1.5f)
            lineTo(17f, 20.5f); arcToRelative(1.5f, 1.5f, 0f, false, false, 1.5f, -1.5f); lineTo(18.5f, 12.2f)
            moveTo(9.8f, 20.5f); lineTo(9.8f, 16f); lineTo(14.2f, 16f); lineTo(14.2f, 20.5f)
        }
    }

    val Person: ImageVector by lazy {
        lineIcon("hl_person") {
            moveTo(12f, 11.2f); arcToRelative(3.6f, 3.6f, 0f, true, true, 0.01f, 0f)
            moveTo(5f, 20f); curveTo(5f, 16.2f, 8.1f, 14f, 12f, 14f); curveTo(15.9f, 14f, 19f, 16.2f, 19f, 20f)
        }
    }

    val Wallet: ImageVector by lazy {
        lineIcon("hl_wallet") {
            moveTo(4.5f, 7.5f); arcToRelative(2f, 2f, 0f, false, true, 2f, -2f); lineTo(17.5f, 5.5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f); lineTo(19.5f, 17f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f); lineTo(6.5f, 19f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f); close()
            moveTo(4.5f, 9f); lineTo(19.5f, 9f)
            moveTo(14.8f, 13.8f); lineTo(19.5f, 13.8f)
            moveTo(16f, 13.8f); arcToRelative(0.4f, 0.4f, 0f, true, true, 0.01f, 0f)
        }
    }

    val LedgerBook: ImageVector by lazy {
        lineIcon("hl_ledger") {
            moveTo(6f, 4f); lineTo(17.5f, 4f); arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            lineTo(19.5f, 18f); arcToRelative(2f, 2f, 0f, false, true, -2f, 2f); lineTo(6f, 20f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, -1.5f); lineTo(4.5f, 5.5f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, -1.5f); close()
            moveTo(8.5f, 4f); lineTo(8.5f, 20f)
            moveTo(11.8f, 9.2f); lineTo(16.2f, 9.2f)
            moveTo(11.8f, 13f); lineTo(16.2f, 13f)
            moveTo(11.8f, 16.5f); lineTo(14.2f, 16.5f)
        }
    }

    // --- Transactions ---
    val DueArrow: ImageVector by lazy {
        lineIcon("hl_due_arrow", strokeWidth = 1.9f) {
            moveTo(7.5f, 16.5f); lineTo(16.5f, 7.5f)
            moveTo(9.5f, 7.5f); lineTo(16.5f, 7.5f); lineTo(16.5f, 14.5f)
        }
    }

    val PaymentArrow: ImageVector by lazy {
        lineIcon("hl_payment_arrow", strokeWidth = 1.9f) {
            moveTo(16.5f, 7.5f); lineTo(7.5f, 16.5f)
            moveTo(14.5f, 16.5f); lineTo(7.5f, 16.5f); lineTo(7.5f, 9.5f)
        }
    }

    val OpeningBalance: ImageVector by lazy {
        lineIcon("hl_opening_balance") {
            moveTo(5f, 12f); arcToRelative(7f, 7f, 0f, true, true, 2f, 5f)
            moveTo(5f, 8.5f); lineTo(5f, 12f); lineTo(8.5f, 12f)
            moveTo(12f, 9f); lineTo(12f, 12.2f); lineTo(14.3f, 13.8f)
        }
    }

    val Receipt: ImageVector by lazy {
        lineIcon("hl_receipt") {
            moveTo(6.5f, 4f); lineTo(17.5f, 4f); lineTo(17.5f, 20f); lineTo(15f, 18.2f)
            lineTo(12f, 20f); lineTo(9f, 18.2f); lineTo(6.5f, 20f); close()
            moveTo(9.5f, 8.8f); lineTo(14.5f, 8.8f)
            moveTo(9.5f, 12.4f); lineTo(14.5f, 12.4f)
            moveTo(9.5f, 15.6f); lineTo(12.2f, 15.6f)
        }
    }

    // --- Actions ---
    val Plus: ImageVector by lazy {
        lineIcon("hl_plus", strokeWidth = 2f) {
            moveTo(12f, 5.5f); lineTo(12f, 18.5f)
            moveTo(5.5f, 12f); lineTo(18.5f, 12f)
        }
    }

    val Search: ImageVector by lazy {
        lineIcon("hl_search") {
            moveTo(10.8f, 17.3f); arcToRelative(6.5f, 6.5f, 0f, true, true, 0.01f, 0f)
            moveTo(15.6f, 15.6f); lineTo(20f, 20f)
        }
    }

    val Filter: ImageVector by lazy {
        lineIcon("hl_filter") {
            moveTo(4f, 6.5f); lineTo(20f, 6.5f)
            moveTo(7f, 12f); lineTo(17f, 12f)
            moveTo(10f, 17.5f); lineTo(14f, 17.5f)
        }
    }

    val Edit: ImageVector by lazy {
        lineIcon("hl_edit") {
            moveTo(14.5f, 5.5f); lineTo(18.5f, 9.5f); lineTo(9f, 19f); lineTo(5f, 19.5f); lineTo(5.5f, 15.5f); close()
            moveTo(12.7f, 7.3f); lineTo(16.7f, 11.3f)
        }
    }

    val Delete: ImageVector by lazy {
        lineIcon("hl_delete") {
            moveTo(4.5f, 7f); lineTo(19.5f, 7f)
            moveTo(9f, 7f); lineTo(9f, 4.8f); arcToRelative(1f, 1f, 0f, false, true, 1f, -1f)
            lineTo(14f, 3.8f); arcToRelative(1f, 1f, 0f, false, true, 1f, 1f); lineTo(15f, 7f)
            moveTo(6.5f, 7f); lineTo(7.4f, 18.7f); arcToRelative(2f, 2f, 0f, false, false, 2f, 1.8f)
            lineTo(14.6f, 20.5f); arcToRelative(2f, 2f, 0f, false, false, 2f, -1.8f); lineTo(17.5f, 7f)
            moveTo(10.2f, 11f); lineTo(10.4f, 16.5f)
            moveTo(13.8f, 11f); lineTo(13.6f, 16.5f)
        }
    }

    val Restore: ImageVector by lazy {
        lineIcon("hl_restore") {
            moveTo(4.5f, 12f); arcToRelative(7.5f, 7.5f, 0f, true, false, 2.2f, -5.3f)
            moveTo(4.5f, 5.5f); lineTo(4.5f, 10f); lineTo(9f, 10f)
        }
    }

    val Share: ImageVector by lazy {
        lineIcon("hl_share") {
            moveTo(12f, 3.8f); lineTo(12f, 14.5f)
            moveTo(8f, 7.8f); lineTo(12f, 3.8f); lineTo(16f, 7.8f)
            moveTo(5f, 13.5f); lineTo(5f, 18.2f); arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            lineTo(17f, 20.2f); arcToRelative(2f, 2f, 0f, false, false, 2f, -2f); lineTo(19f, 13.5f)
        }
    }

    val Download: ImageVector by lazy {
        lineIcon("hl_download") {
            moveTo(12f, 4f); lineTo(12f, 15f)
            moveTo(8f, 11f); lineTo(12f, 15f); lineTo(16f, 11f)
            moveTo(5f, 19.5f); lineTo(19f, 19.5f)
        }
    }

    val Upload: ImageVector by lazy {
        lineIcon("hl_upload") {
            moveTo(12f, 15.5f); lineTo(12f, 4.5f)
            moveTo(8f, 8.5f); lineTo(12f, 4.5f); lineTo(16f, 8.5f)
            moveTo(5f, 19.5f); lineTo(19f, 19.5f)
        }
    }

    val TableCsv: ImageVector by lazy {
        lineIcon("hl_table_csv") {
            moveTo(4.5f, 6f); arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, -1.5f); lineTo(18f, 4.5f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, 1.5f); lineTo(19.5f, 18f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, 1.5f); lineTo(6f, 19.5f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, -1.5f); close()
            moveTo(4.5f, 9.5f); lineTo(19.5f, 9.5f)
            moveTo(4.5f, 14.5f); lineTo(19.5f, 14.5f)
            moveTo(10f, 9.5f); lineTo(10f, 19.5f)
        }
    }

    val DocumentPdf: ImageVector by lazy {
        lineIcon("hl_pdf") {
            moveTo(6.5f, 4f); lineTo(14f, 4f); lineTo(18.5f, 8.5f); lineTo(18.5f, 18.5f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, 1.5f); lineTo(6.5f, 20f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, -1.5f); lineTo(5f, 5.5f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, -1.5f); close()
            moveTo(13.5f, 4f); lineTo(13.5f, 9f); lineTo(18.5f, 9f)
            moveTo(8.5f, 13f); lineTo(15f, 13f)
            moveTo(8.5f, 16.2f); lineTo(12.8f, 16.2f)
        }
    }

    val Phone: ImageVector by lazy {
        lineIcon("hl_phone") {
            moveTo(6.2f, 4.5f); lineTo(9.4f, 4.5f); lineTo(10.8f, 8.5f); lineTo(8.6f, 10.1f)
            curveTo(9.7f, 12.6f, 11.4f, 14.3f, 13.9f, 15.4f); lineTo(15.5f, 13.2f); lineTo(19.5f, 14.6f)
            lineTo(19.5f, 17.8f); arcToRelative(1.8f, 1.8f, 0f, false, true, -2f, 1.8f)
            curveTo(10.4f, 19.2f, 4.8f, 13.6f, 4.4f, 6.5f); arcToRelative(1.8f, 1.8f, 0f, false, true, 1.8f, -2f); close()
        }
    }

    val Location: ImageVector by lazy {
        lineIcon("hl_location") {
            moveTo(12f, 20.5f); curveTo(12f, 20.5f, 5.8f, 15f, 5.8f, 10.2f)
            arcToRelative(6.2f, 6.2f, 0f, true, true, 12.4f, 0f); curveTo(18.2f, 15f, 12f, 20.5f, 12f, 20.5f); close()
            moveTo(12f, 12.4f); arcToRelative(2.2f, 2.2f, 0f, true, true, 0.01f, 0f)
        }
    }

    val ContactCard: ImageVector by lazy {
        lineIcon("hl_contact") {
            moveTo(4f, 6f); arcToRelative(2f, 2f, 0f, false, true, 2f, -2f); lineTo(18f, 4f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f); lineTo(20f, 18f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f); lineTo(6f, 20f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f); close()
            moveTo(12f, 11.5f); arcToRelative(2.3f, 2.3f, 0f, true, true, 0.01f, 0f)
            moveTo(7.5f, 17f); curveTo(8.2f, 14.8f, 9.8f, 13.8f, 12f, 13.8f); curveTo(14.2f, 13.8f, 15.8f, 14.8f, 16.5f, 17f)
        }
    }

    val Calendar: ImageVector by lazy {
        lineIcon("hl_calendar") {
            moveTo(4.5f, 7f); arcToRelative(2f, 2f, 0f, false, true, 2f, -2f); lineTo(17.5f, 5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f); lineTo(19.5f, 18f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f); lineTo(6.5f, 20f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f); close()
            moveTo(4.5f, 9.8f); lineTo(19.5f, 9.8f)
            moveTo(8.5f, 3.2f); lineTo(8.5f, 6.2f)
            moveTo(15.5f, 3.2f); lineTo(15.5f, 6.2f)
        }
    }

    val ArrowBack: ImageVector by lazy {
        lineIcon("hl_arrow_back", strokeWidth = 2f) {
            moveTo(15f, 5.5f); lineTo(8.5f, 12f); lineTo(15f, 18.5f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        lineIcon("hl_chevron_right", strokeWidth = 1.9f) {
            moveTo(9.5f, 6.5f); lineTo(15f, 12f); lineTo(9.5f, 17.5f)
        }
    }

    val Check: ImageVector by lazy {
        lineIcon("hl_check", strokeWidth = 2.1f) {
            moveTo(5.5f, 12.5f); lineTo(10f, 17f); lineTo(18.5f, 7.5f)
        }
    }

    val CheckCircle: ImageVector by lazy {
        lineIcon("hl_check_circle") {
            moveTo(12f, 20.5f); arcToRelative(8.5f, 8.5f, 0f, true, true, 0.01f, 0f)
            moveTo(8.5f, 12.2f); lineTo(11f, 14.7f); lineTo(15.8f, 9.6f)
        }
    }

    val Close: ImageVector by lazy {
        lineIcon("hl_close", strokeWidth = 1.9f) {
            moveTo(6.5f, 6.5f); lineTo(17.5f, 17.5f)
            moveTo(17.5f, 6.5f); lineTo(6.5f, 17.5f)
        }
    }

    val Backspace: ImageVector by lazy {
        lineIcon("hl_backspace") {
            moveTo(9.5f, 6f); lineTo(19f, 6f); arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, 1.5f)
            lineTo(20.5f, 16.5f); arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, 1.5f)
            lineTo(9.5f, 18f); lineTo(4f, 12f); close()
            moveTo(12f, 10f); lineTo(16f, 14f)
            moveTo(16f, 10f); lineTo(12f, 14f)
        }
    }

    // --- System, Security, Backup & Notifications ---
    val Backup: ImageVector by lazy {
        lineIcon("hl_backup") {
            moveTo(6.8f, 18f); lineTo(17.6f, 18f); arcToRelative(3.4f, 3.4f, 0f, false, false, 0.7f, -6.7f)
            arcToRelative(5.3f, 5.3f, 0f, false, false, -10.1f, -1.4f); arcToRelative(3.8f, 3.8f, 0f, false, false, -1.4f, 8.1f); close()
            moveTo(12f, 15.8f); lineTo(12f, 10.6f)
            moveTo(9.6f, 12.8f); lineTo(12f, 10.4f); lineTo(14.4f, 12.8f)
        }
    }

    val FolderBackup: ImageVector by lazy {
        lineIcon("hl_folder_backup") {
            moveTo(4f, 7f); arcToRelative(1.8f, 1.8f, 0f, false, true, 1.8f, -1.8f); lineTo(9.5f, 5.2f)
            lineTo(11.6f, 7.6f); lineTo(18.2f, 7.6f); arcToRelative(1.8f, 1.8f, 0f, false, true, 1.8f, 1.8f)
            lineTo(20f, 17.5f); arcToRelative(1.8f, 1.8f, 0f, false, true, -1.8f, 1.8f); lineTo(5.8f, 19.3f)
            arcToRelative(1.8f, 1.8f, 0f, false, true, -1.8f, -1.8f); close()
            moveTo(12f, 16f); lineTo(12f, 11f)
            moveTo(9.8f, 13.8f); lineTo(12f, 16f); lineTo(14.2f, 13.8f)
        }
    }

    val Shield: ImageVector by lazy {
        lineIcon("hl_shield") {
            moveTo(12f, 3.8f); lineTo(19f, 6.6f); lineTo(19f, 11.7f)
            curveTo(19f, 16f, 16f, 19.1f, 12f, 20.5f)
            curveTo(8f, 19.1f, 5f, 16f, 5f, 11.7f); lineTo(5f, 6.6f); close()
            moveTo(9.2f, 12f); lineTo(11.2f, 14f); lineTo(15f, 9.8f)
        }
    }

    val Lock: ImageVector by lazy {
        lineIcon("hl_lock") {
            moveTo(6.5f, 10.5f); lineTo(17.5f, 10.5f); arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            lineTo(19.5f, 18.2f); arcToRelative(2f, 2f, 0f, false, true, -2f, 2f); lineTo(6.5f, 20.2f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f); lineTo(4.5f, 12.5f); arcToRelative(2f, 2f, 0f, false, true, 2f, -2f); close()
            moveTo(8f, 10.5f); lineTo(8f, 7.6f); arcToRelative(4f, 4f, 0f, false, true, 8f, 0f); lineTo(16f, 10.5f)
            moveTo(12f, 14.2f); lineTo(12f, 16.4f)
        }
    }

    val Fingerprint: ImageVector by lazy {
        lineIcon("hl_fingerprint") {
            moveTo(7.5f, 6.8f); arcToRelative(7f, 7f, 0f, false, true, 9f, 0f)
            moveTo(5.6f, 11.5f); curveTo(5.6f, 7.8f, 8.5f, 5.2f, 12f, 5.2f); curveTo(15.5f, 5.2f, 18.4f, 7.8f, 18.4f, 11.5f)
            curveTo(18.4f, 14.8f, 17.5f, 17.4f, 16f, 19.3f)
            moveTo(8.5f, 18.6f); curveTo(8.2f, 16.5f, 8.1f, 13.8f, 8.1f, 11.8f)
            curveTo(8.1f, 9.6f, 9.8f, 8f, 12f, 8f); curveTo(14.2f, 8f, 15.9f, 9.6f, 15.9f, 11.8f)
            curveTo(15.9f, 13.8f, 15.2f, 16.5f, 13.8f, 19f)
            moveTo(12f, 11.2f); curveTo(12f, 14f, 11.7f, 16.8f, 10.9f, 19.5f)
        }
    }

    val Bell: ImageVector by lazy {
        lineIcon("hl_bell") {
            moveTo(6.5f, 10f); arcToRelative(5.5f, 5.5f, 0f, false, true, 11f, 0f)
            curveTo(17.5f, 14.5f, 19f, 16.5f, 19.5f, 17.2f); lineTo(4.5f, 17.2f)
            curveTo(5f, 16.5f, 6.5f, 14.5f, 6.5f, 10f); close()
            moveTo(9.8f, 19.5f); arcToRelative(2.3f, 2.3f, 0f, false, false, 4.4f, 0f)
        }
    }

    val Globe: ImageVector by lazy {
        lineIcon("hl_globe") {
            moveTo(12f, 20.5f); arcToRelative(8.5f, 8.5f, 0f, true, true, 0.01f, 0f)
            moveTo(3.8f, 12f); lineTo(20.2f, 12f)
            moveTo(12f, 3.6f); curveTo(14.8f, 6.4f, 14.8f, 17.6f, 12f, 20.4f)
            moveTo(12f, 3.6f); curveTo(9.2f, 6.4f, 9.2f, 17.6f, 12f, 20.4f)
        }
    }

    val Moon: ImageVector by lazy {
        lineIcon("hl_moon") {
            moveTo(19.2f, 14.5f); arcToRelative(7.8f, 7.8f, 0f, true, true, -9.7f, -9.7f)
            arcToRelative(6.2f, 6.2f, 0f, false, false, 9.7f, 9.7f); close()
        }
    }

    val Sun: ImageVector by lazy {
        lineIcon("hl_sun") {
            moveTo(12f, 16f); arcToRelative(4f, 4f, 0f, true, true, 0.01f, 0f)
            moveTo(12f, 3.5f); lineTo(12f, 5.2f)
            moveTo(12f, 18.8f); lineTo(12f, 20.5f)
            moveTo(3.5f, 12f); lineTo(5.2f, 12f)
            moveTo(18.8f, 12f); lineTo(20.5f, 12f)
            moveTo(6f, 6f); lineTo(7.2f, 7.2f)
            moveTo(16.8f, 16.8f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(16.8f, 7.2f)
            moveTo(7.2f, 16.8f); lineTo(6f, 18f)
        }
    }

    val Info: ImageVector by lazy {
        lineIcon("hl_info") {
            moveTo(12f, 20.5f); arcToRelative(8.5f, 8.5f, 0f, true, true, 0.01f, 0f)
            moveTo(12f, 11.2f); lineTo(12f, 16f)
            moveTo(12f, 8f); lineTo(12f, 8.2f)
        }
    }

    val Warning: ImageVector by lazy {
        lineIcon("hl_warning") {
            moveTo(12f, 4.2f); lineTo(20.3f, 19f); lineTo(3.7f, 19f); close()
            moveTo(12f, 10f); lineTo(12f, 13.8f)
            moveTo(12f, 16.4f); lineTo(12f, 16.6f)
        }
    }

    val Guide: ImageVector by lazy {
        lineIcon("hl_guide") {
            moveTo(12f, 4f); arcToRelative(6f, 6f, 0f, false, false, -3.7f, 10.7f)
            lineTo(9.2f, 17f); lineTo(14.8f, 17f); lineTo(15.7f, 14.7f)
            arcToRelative(6f, 6f, 0f, false, false, -3.7f, -10.7f); close()
            moveTo(9.8f, 19.8f); lineTo(14.2f, 19.8f)
        }
    }

    val Feedback: ImageVector by lazy {
        lineIcon("hl_feedback") {
            moveTo(4.5f, 6.2f); arcToRelative(2f, 2f, 0f, false, true, 2f, -2f); lineTo(17.5f, 4.2f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f); lineTo(19.5f, 14f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f); lineTo(9.5f, 16f)
            lineTo(5f, 19.6f); lineTo(5f, 16f); arcToRelative(1.2f, 1.2f, 0f, false, true, -0.5f, -1f); close()
            moveTo(8.5f, 8.8f); lineTo(15.5f, 8.8f)
            moveTo(8.5f, 12.2f); lineTo(13f, 12.2f)
        }
    }

    val Clock: ImageVector by lazy {
        lineIcon("hl_clock") {
            moveTo(12f, 20.5f); arcToRelative(8.5f, 8.5f, 0f, true, true, 0.01f, 0f)
            moveTo(12f, 7.2f); lineTo(12f, 12f); lineTo(15.4f, 14f)
        }
    }

    val Copy: ImageVector by lazy {
        lineIcon("hl_copy") {
            moveTo(9f, 9f); arcToRelative(1.6f, 1.6f, 0f, false, true, 1.6f, -1.6f)
            lineTo(18f, 7.4f); arcToRelative(1.6f, 1.6f, 0f, false, true, 1.6f, 1.6f)
            lineTo(19.6f, 18f); arcToRelative(1.6f, 1.6f, 0f, false, true, -1.6f, 1.6f)
            lineTo(10.6f, 19.6f); arcToRelative(1.6f, 1.6f, 0f, false, true, -1.6f, -1.6f); close()
            moveTo(6.4f, 15.6f); lineTo(5.8f, 15.6f); arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, -1.5f)
            lineTo(4.3f, 5.8f); arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, -1.5f)
            lineTo(14.1f, 4.3f); arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, 1.5f); lineTo(15.6f, 6.4f)
        }
    }

    val Offline: ImageVector by lazy {
        lineIcon("hl_offline") {
            moveTo(12f, 3.8f); lineTo(19f, 6.6f); lineTo(19f, 11.7f)
            curveTo(19f, 16f, 16f, 19.1f, 12f, 20.5f)
            curveTo(8f, 19.1f, 5f, 16f, 5f, 11.7f); lineTo(5f, 6.6f); close()
            moveTo(9.5f, 11.5f); lineTo(14.5f, 11.5f)
            moveTo(12f, 9f); lineTo(12f, 14f)
        }
    }
}

/**
 * Renders the owner's exact approved Hishab Ledger application icon with
 * subtle rounded geometry so brand identity remains 100% consistent across all screens.
 */
@Composable
fun HishabBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    @Suppress("UNUSED_PARAMETER") showContainer: Boolean = true
) {
    val c = HishabThemeTokens.colors
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(size * 0.24f)
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(R.drawable.hishab_icon),
        contentDescription = "Hishab Ledger",
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(0.6.dp, c.hairline.copy(alpha = 0.7f), shape)
    )
}

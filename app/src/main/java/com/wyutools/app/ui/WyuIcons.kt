package com.wyutools.app.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.github.neoruaa.glasmio.icons.SfIcon

/** A glyph backed by Glasmio's SF Symbols renderer. */
@Immutable
data class WyuGlyph(
    val systemName: String,
    val mirrored: Boolean = false,
)

typealias ImageVector = WyuGlyph

/**
 * SF Symbols stand-ins for the Material icon references left in screens.
 * Keeping the Material-style names keeps call sites small while every glyph is
 * drawn by Glasmio.
 */
object Icons {
    object Filled {
        val Add = WyuGlyph("plus")
        val Check = WyuGlyph("checkmark")
        val CheckCircle = WyuGlyph("checkmark.circle.fill")
        val ChevronRight = WyuGlyph("chevron.right")
        val Close = WyuGlyph("xmark")
        val Delete = WyuGlyph("trash")
        val Edit = WyuGlyph("pencil")
        val History = WyuGlyph("clock.arrow.circlepath")
        val KeyboardArrowDown = WyuGlyph("chevron.down")
        val MoreVert = WyuGlyph("ellipsis")
        val QrCode = WyuGlyph("qrcode")
        val QrCode2 = WyuGlyph("qrcode")
        val Refresh = WyuGlyph("arrow.clockwise")
        val Save = WyuGlyph("square.and.arrow.down")
        val Schedule = WyuGlyph("clock")
        val UnfoldMore = WyuGlyph("chevron.up.chevron.down")
    }

    object Outlined {
        val Bolt = WyuGlyph("bolt")
        val CalendarMonth = WyuGlyph("calendar")
        val Check = WyuGlyph("checkmark")
        val CloudOff = WyuGlyph("icloud.slash")
        val DashboardCustomize = WyuGlyph("square.grid.2x2")
        val Edit = WyuGlyph("pencil")
        val ErrorOutline = WyuGlyph("exclamationmark.circle")
        val FitnessCenter = WyuGlyph("dumbbell")
        val Lock = WyuGlyph("lock")
        val MenuBook = WyuGlyph("book")
        val Person = WyuGlyph("person")
        val RateReview = WyuGlyph("star.bubble")
        val School = WyuGlyph("graduationcap")
        val Settings = WyuGlyph("gear")
        val SportsBasketball = WyuGlyph("basketball")
        val Swipe = WyuGlyph("hand.draw")
        val Today = WyuGlyph("calendar")
        val VerifiedUser = WyuGlyph("checkmark.shield")
        val Visibility = WyuGlyph("eye")
        val VisibilityOff = WyuGlyph("eye.slash")
        val WaterDrop = WyuGlyph("drop")
        val Wifi = WyuGlyph("wifi")
    }

    object Rounded {
        val Add = WyuGlyph("plus")
        val Check = WyuGlyph("checkmark")
        val CheckCircle = WyuGlyph("checkmark.circle.fill")
        val Close = WyuGlyph("xmark")
        val DragHandle = WyuGlyph("line.3.horizontal")
        val RadioButtonUnchecked = WyuGlyph("circle")
    }

    object AutoMirrored {
        object Filled {
            val ArrowBack = WyuGlyph("chevron.left", mirrored = true)
            val KeyboardArrowRight = WyuGlyph("chevron.right")
            val Logout = WyuGlyph("rectangle.portrait.and.arrow.right")
            val OpenInNew = WyuGlyph("arrow.up.right.square")
        }

        object Outlined {
            val Assignment = WyuGlyph("list.clipboard")
            val DirectionsRun = WyuGlyph("figure.run")
            val ShowChart = WyuGlyph("chart.line.uptrend.xyaxis")
        }

        object Rounded {
            val KeyboardArrowRight = WyuGlyph("chevron.right")
        }
    }
}

@Composable
fun Icon(
    imageVector: WyuGlyph,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    SfIcon(
        systemName = imageVector.systemName,
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
        mirrored = imageVector.mirrored,
    )
}

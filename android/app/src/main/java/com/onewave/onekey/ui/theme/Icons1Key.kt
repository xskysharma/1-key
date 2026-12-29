package com.onewave.onekey.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Peak Apple SF-Symbols-inspired custom geometric vector icon set for 1-Key.
 * Crisp rounded caps, optical balance, zero external icon bloat.
 */
object Icons1Key {

    /** Filled crisp Home icon matching the active tab in the Liquid Glass floating pill navbar. */
    val StudioHome: ImageVector by lazy {
        ImageVector.Builder("StudioHome", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = SolidColor(Color.White),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.4f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.2f)
                lineTo(3.5f, 10.4f)
                verticalLineTo(20.2f)
                curveTo(3.5f, 20.8f, 4.0f, 21.3f, 4.6f, 21.3f)
                horizontalLineTo(9.4f)
                verticalLineTo(15.2f)
                horizontalLineTo(14.6f)
                verticalLineTo(21.3f)
                horizontalLineTo(19.4f)
                curveTo(20.0f, 21.3f, 20.5f, 20.8f, 20.5f, 20.2f)
                verticalLineTo(10.4f)
                close()
            }
        }.build()
    }

    /** Multi-Form-Factor Layout icon (Foldable / Split / Ergonomics). */
    val Layouts: ImageVector by lazy {
        ImageVector.Builder("Layouts", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6.5f)
                curveTo(4f, 5.1f, 5.1f, 4f, 6.5f, 4f)
                horizontalLineTo(17.5f)
                curveTo(18.9f, 4f, 20f, 5.1f, 20f, 6.5f)
                verticalLineTo(17.5f)
                curveTo(20f, 18.9f, 18.9f, 20f, 17.5f, 20f)
                horizontalLineTo(6.5f)
                curveTo(5.1f, 20f, 4f, 18.9f, 4f, 17.5f)
                close()
                moveTo(12f, 4.5f)
                verticalLineTo(19.5f)
                moveTo(4.5f, 13f)
                horizontalLineTo(19.5f)
            }
        }.build()
    }

    /** Writing Assist & Grammar Intelligence icon (layered crisp spark + lines). */
    val Intelligence: ImageVector by lazy {
        ImageVector.Builder("Intelligence", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f)
                lineTo(14.1f, 8.9f)
                lineTo(20f, 11f)
                lineTo(14.1f, 13.1f)
                lineTo(12f, 19f)
                lineTo(9.9f, 13.1f)
                lineTo(4f, 11f)
                lineTo(9.9f, 8.9f)
                close()
                moveTo(18.5f, 16.5f)
                lineTo(19.3f, 18.5f)
                lineTo(21.3f, 19.3f)
                lineTo(19.3f, 20.1f)
                lineTo(18.5f, 22.1f)
                lineTo(17.7f, 20.1f)
                lineTo(15.7f, 19.3f)
                lineTo(17.7f, 18.5f)
                close()
            }
        }.build()
    }

    /** Zero-Tracking Privacy Shield icon. */
    val PrivacyShield: ImageVector by lazy {
        ImageVector.Builder("PrivacyShield", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f)
                lineTo(19.5f, 6.2f)
                verticalLineTo(11.8f)
                curveTo(19.5f, 16.4f, 16.2f, 19.8f, 12f, 21.2f)
                curveTo(7.8f, 19.8f, 4.5f, 16.4f, 4.5f, 11.8f)
                verticalLineTo(6.2f)
                close()
                moveTo(9.2f, 12.2f)
                lineTo(11.1f, 14.1f)
                lineTo(15.2f, 9.8f)
            }
        }.build()
    }

    /** Apple iOS-style Clear Glass droplet icon (matching video). */
    val ClearGlassDrop: ImageVector by lazy {
        ImageVector.Builder("ClearGlassDrop", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.2f)
                curveTo(12f, 3.2f, 6f, 10.2f, 6f, 14.4f)
                curveTo(6f, 17.8f, 8.7f, 20.5f, 12f, 20.5f)
                curveTo(15.3f, 20.5f, 18f, 17.8f, 18f, 14.4f)
                curveTo(18f, 10.2f, 12f, 3.2f, 12f, 3.2f)
                close()
            }
        }.build()
    }

    /** Focus Mode crescent icon (matching video). */
    val FocusMoon: ImageVector by lazy {
        ImageVector.Builder("FocusMoon", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19.5f, 14.8f)
                curveTo(18.2f, 15.5f, 16.7f, 15.8f, 15.1f, 15.6f)
                curveTo(11.2f, 15.1f, 8.3f, 11.7f, 8.5f, 7.8f)
                curveTo(8.6f, 6.2f, 9.1f, 4.7f, 10.0f, 3.5f)
                curveTo(6.3f, 4.3f, 3.6f, 7.7f, 3.8f, 11.7f)
                curveTo(4.0f, 16.4f, 7.9f, 20.2f, 12.6f, 20.2f)
                curveTo(15.8f, 20.2f, 18.5f, 18.2f, 19.5f, 14.8f)
                close()
            }
        }.build()
    }

    /** Crisp Microphone icon (Typeless Voice Mode & iOS Dock). */
    val Microphone: ImageVector by lazy {
        ImageVector.Builder("Microphone", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.5f)
                curveTo(10.3f, 3.5f, 9f, 4.8f, 9f, 6.5f)
                verticalLineTo(12f)
                curveTo(9f, 13.7f, 10.3f, 15f, 12f, 15f)
                curveTo(13.7f, 15f, 15f, 13.7f, 15f, 12f)
                verticalLineTo(6.5f)
                curveTo(15f, 4.8f, 13.7f, 3.5f, 12f, 3.5f)
                close()
                moveTo(5.8f, 11.5f)
                curveTo(5.8f, 15.0f, 8.6f, 17.8f, 12f, 17.8f)
                curveTo(15.4f, 17.8f, 18.2f, 15.0f, 18.2f, 11.5f)
                moveTo(12f, 17.8f)
                verticalLineTo(21f)
                moveTo(8.5f, 21f)
                horizontalLineTo(15.5f)
            }
        }.build()
    }

    /** Clipboard Vault icon. */
    val Clipboard: ImageVector by lazy {
        ImageVector.Builder("Clipboard", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 4f)
                horizontalLineTo(15f)
                curveTo(15.6f, 4f, 16f, 4.4f, 16f, 5f)
                verticalLineTo(6.5f)
                horizontalLineTo(8f)
                verticalLineTo(5f)
                curveTo(8f, 4.4f, 8.4f, 4f, 9f, 4f)
                close()
                moveTo(16f, 5.5f)
                horizontalLineTo(18f)
                curveTo(19.1f, 5.5f, 20f, 6.4f, 20f, 7.5f)
                verticalLineTo(19f)
                curveTo(20f, 20.1f, 19.1f, 21f, 18f, 21f)
                horizontalLineTo(6f)
                curveTo(4.9f, 21f, 4f, 20.1f, 4f, 19f)
                verticalLineTo(7.5f)
                curveTo(4f, 6.4f, 4.9f, 5.5f, 6f, 5.5f)
                horizontalLineTo(8f)
            }
        }.build()
    }

    /** Emoji smiley icon. */
    val Emoji: ImageVector by lazy {
        ImageVector.Builder("Emoji", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f)
                curveTo(17f, 3f, 21f, 7f, 21f, 12f)
                curveTo(21f, 17f, 17f, 21f, 12f, 21f)
                curveTo(7f, 21f, 3f, 17f, 3f, 12f)
                curveTo(3f, 7f, 7f, 3f, 12f, 3f)
                close()
                moveTo(8.5f, 14.5f)
                curveTo(9.4f, 16.0f, 10.6f, 16.7f, 12f, 16.7f)
                curveTo(13.4f, 16.7f, 14.6f, 16.0f, 15.5f, 14.5f)
                moveTo(9f, 10f)
                lineTo(9.01f, 10f)
                moveTo(15f, 10f)
                lineTo(15.01f, 10f)
            }
        }.build()
    }

    /** Text Edit D-Pad / Precision Cursor icon. */
    val CursorDeck: ImageVector by lazy {
        ImageVector.Builder("CursorDeck", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f)
                verticalLineTo(21f)
                moveTo(3f, 12f)
                horizontalLineTo(21f)
                moveTo(9.5f, 5.5f)
                lineTo(12f, 3f)
                lineTo(14.5f, 5.5f)
                moveTo(9.5f, 18.5f)
                lineTo(12f, 21f)
                lineTo(14.5f, 18.5f)
                moveTo(5.5f, 9.5f)
                lineTo(3f, 12f)
                lineTo(5.5f, 14.5f)
                moveTo(18.5f, 9.5f)
                lineTo(21f, 12f)
                lineTo(18.5f, 14.5f)
            }
        }.build()
    }

    /** Globe / Language switch icon. */
    val Globe: ImageVector by lazy {
        ImageVector.Builder("Globe", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f)
                curveTo(17f, 3f, 21f, 7f, 21f, 12f)
                curveTo(21f, 17f, 17f, 21f, 12f, 21f)
                curveTo(7f, 21f, 3f, 17f, 3f, 12f)
                curveTo(3f, 7f, 7f, 3f, 12f, 3f)
                close()
                moveTo(3.5f, 12f)
                horizontalLineTo(20.5f)
                moveTo(12f, 3.2f)
                curveTo(14.8f, 6.0f, 15.8f, 9.0f, 15.8f, 12f)
                curveTo(15.8f, 15.0f, 14.8f, 18.0f, 12f, 20.8f)
                moveTo(12f, 3.2f)
                curveTo(9.2f, 6.0f, 8.2f, 9.0f, 8.2f, 12f)
                curveTo(8.2f, 15.0f, 9.2f, 18.0f, 12f, 20.8f)
            }
        }.build()
    }

    /** Settings Gear icon. */
    val Settings: ImageVector by lazy {
        ImageVector.Builder("Settings", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 8.5f)
                curveTo(13.9f, 8.5f, 15.5f, 10.1f, 15.5f, 12f)
                curveTo(15.5f, 13.9f, 13.9f, 15.5f, 12f, 15.5f)
                curveTo(10.1f, 15.5f, 8.5f, 13.9f, 8.5f, 12f)
                curveTo(8.5f, 10.1f, 10.1f, 8.5f, 12f, 8.5f)
                close()
                moveTo(12f, 3f)
                verticalLineTo(5.2f)
                moveTo(12f, 18.8f)
                verticalLineTo(21f)
                moveTo(3f, 12f)
                horizontalLineTo(5.2f)
                moveTo(18.8f, 12f)
                horizontalLineTo(21f)
                moveTo(5.6f, 5.6f)
                lineTo(7.2f, 7.2f)
                moveTo(16.8f, 16.8f)
                lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f)
                lineTo(16.8f, 7.2f)
                moveTo(7.2f, 16.8f)
                lineTo(5.6f, 18.4f)
            }
        }.build()
    }

    /** Crisp SF-style Shift Outline icon (lowercase layer). */
    val ShiftOutline: ImageVector by lazy {
        ImageVector.Builder("ShiftOutline", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4.2f)
                lineTo(4.2f, 12.6f)
                horizontalLineTo(8.8f)
                verticalLineTo(19.2f)
                curveTo(8.8f, 19.7f, 9.2f, 20.1f, 9.7f, 20.1f)
                horizontalLineTo(14.3f)
                curveTo(14.8f, 20.1f, 15.2f, 19.7f, 15.2f, 19.2f)
                verticalLineTo(12.6f)
                horizontalLineTo(19.8f)
                close()
            }
        }.build()
    }

    /** Crisp SF-style Shift Filled icon (single-shot uppercase active). */
    val ShiftFilled: ImageVector by lazy {
        ImageVector.Builder("ShiftFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = SolidColor(Color.White),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.4f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4.2f)
                lineTo(4.2f, 12.6f)
                horizontalLineTo(8.8f)
                verticalLineTo(19.2f)
                curveTo(8.8f, 19.7f, 9.2f, 20.1f, 9.7f, 20.1f)
                horizontalLineTo(14.3f)
                curveTo(14.8f, 20.1f, 15.2f, 19.7f, 15.2f, 19.2f)
                verticalLineTo(12.6f)
                horizontalLineTo(19.8f)
                close()
            }
        }.build()
    }

    /** Crisp SF-style Caps Lock icon (filled arrow + lock underline bar). */
    val CapsLock: ImageVector by lazy {
        ImageVector.Builder("CapsLock", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = SolidColor(Color.White),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.3f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.6f)
                lineTo(4.6f, 11.4f)
                horizontalLineTo(9.0f)
                verticalLineTo(16.6f)
                horizontalLineTo(15.0f)
                verticalLineTo(11.4f)
                horizontalLineTo(19.4f)
                close()
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(8.6f, 20.1f)
                horizontalLineTo(15.4f)
            }
        }.build()
    }

    /** Crisp Apple iOS-26 Backspace keycap tag with inner X. */
    val Backspace: ImageVector by lazy {
        ImageVector.Builder("Backspace", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8.8f, 5.5f)
                horizontalLineTo(19.2f)
                curveTo(20.4f, 5.5f, 21.3f, 6.4f, 21.3f, 7.6f)
                verticalLineTo(16.4f)
                curveTo(21.3f, 17.6f, 20.4f, 18.5f, 19.2f, 18.5f)
                horizontalLineTo(8.8f)
                lineTo(2.7f, 12f)
                close()
                moveTo(11.6f, 9.4f)
                lineTo(16.8f, 14.6f)
                moveTo(16.8f, 9.4f)
                lineTo(11.6f, 14.6f)
            }
        }.build()
    }

    /** Crisp Apple Return / Enter bent arrow icon. */
    val ReturnKey: ImageVector by lazy {
        ImageVector.Builder("ReturnKey", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19f, 6.5f)
                verticalLineTo(12.2f)
                curveTo(19f, 13.7f, 17.8f, 14.8f, 16.4f, 14.8f)
                horizontalLineTo(5.6f)
                moveTo(9.4f, 10.9f)
                lineTo(5.3f, 14.8f)
                lineTo(9.4f, 18.7f)
            }
        }.build()
    }

    /** Dynamic Search magnifying glass Enter key icon. */
    val SearchKey: ImageVector by lazy {
        ImageVector.Builder("SearchKey", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.8f, 4.5f)
                curveTo(14.3f, 4.5f, 17.1f, 7.3f, 17.1f, 10.8f)
                curveTo(17.1f, 14.3f, 14.3f, 17.1f, 10.8f, 17.1f)
                curveTo(7.3f, 17.1f, 4.5f, 14.3f, 4.5f, 10.8f)
                curveTo(4.5f, 7.3f, 7.3f, 4.5f, 10.8f, 4.5f)
                close()
                moveTo(15.5f, 15.5f)
                lineTo(20f, 20f)
            }
        }.build()
    }

    /** Dynamic Send paper-plane Enter key icon. */
    val SendKey: ImageVector by lazy {
        ImageVector.Builder("SendKey", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(20.5f, 4.0f)
                lineTo(3.5f, 10.8f)
                lineTo(10.6f, 13.4f)
                lineTo(13.2f, 20.5f)
                close()
                moveTo(10.6f, 13.4f)
                lineTo(20.5f, 4.0f)
            }
        }.build()
    }

    /** Dynamic Done checkmark Enter key icon. */
    val DoneCheck: ImageVector by lazy {
        ImageVector.Builder("DoneCheck", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.3f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.0f, 12.6f)
                lineTo(9.8f, 17.4f)
                lineTo(19.2f, 7.4f)
            }
        }.build()
    }

    /** Dynamic Next / Go right arrow Enter key icon. */
    val NextArrow: ImageVector by lazy {
        ImageVector.Builder("NextArrow", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 12f)
                horizontalLineTo(19f)
                moveTo(13.2f, 6.2f)
                lineTo(19f, 12f)
                lineTo(13.2f, 17.8f)
            }
        }.build()
    }

    /** Crisp Undo curved arrow icon. */
    val UndoIcon: ImageVector by lazy {
        ImageVector.Builder("UndoIcon", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.2f, 7.5f)
                lineTo(4.5f, 12f)
                lineTo(9.2f, 16.5f)
                moveTo(5.2f, 12f)
                horizontalLineTo(14.5f)
                curveTo(17.5f, 12f, 19.5f, 14.0f, 19.5f, 16.8f)
            }
        }.build()
    }

    /** Crisp Expand diagonal arrows icon for One-Handed exit. */
    val ExpandIcon: ImageVector by lazy {
        ImageVector.Builder("ExpandIcon", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(14.5f, 4.5f)
                horizontalLineTo(19.5f)
                verticalLineTo(9.5f)
                moveTo(19.5f, 4.5f)
                lineTo(13.5f, 10.5f)
                moveTo(9.5f, 19.5f)
                horizontalLineTo(4.5f)
                verticalLineTo(14.5f)
                moveTo(4.5f, 19.5f)
                lineTo(10.5f, 13.5f)
            }
        }.build()
    }

    /** Crisp Left arrow icon for One-Handed flip and side rails. */
    val ArrowLeft: ImageVector by lazy {
        ImageVector.Builder("ArrowLeft", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19f, 12f)
                horizontalLineTo(5f)
                moveTo(10.8f, 6.2f)
                lineTo(5f, 12f)
                lineTo(10.8f, 17.8f)
            }
        }.build()
    }

    /** Crisp Android Keyboard Dismiss down chevron icon. */
    val HideKeyboard: ImageVector by lazy {
        ImageVector.Builder("HideKeyboard", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.5f, 9.5f)
                lineTo(12f, 15f)
                lineTo(17.5f, 9.5f)
            }
        }.build()
    }

    /** Gboard-style 4-square Tools Grid icon (⊞) for the left accent pill. */
    val ToolsGrid: ImageVector by lazy {
        ImageVector.Builder("ToolsGrid", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = SolidColor(Color.White),
            ) {
                // Top-left rounded square
                moveTo(4.5f, 4.5f); horizontalLineTo(10.5f); verticalLineTo(10.5f); horizontalLineTo(4.5f); close()
                // Top-right rounded square
                moveTo(13.5f, 4.5f); horizontalLineTo(19.5f); verticalLineTo(10.5f); horizontalLineTo(13.5f); close()
                // Bottom-left rounded square
                moveTo(4.5f, 13.5f); horizontalLineTo(10.5f); verticalLineTo(19.5f); horizontalLineTo(4.5f); close()
                // Bottom-right rounded square
                moveTo(13.5f, 13.5f); horizontalLineTo(19.5f); verticalLineTo(19.5f); horizontalLineTo(13.5f); close()
            }
        }.build()
    }

    /** Crisp Left Chevron (<) for collapsing Gboard tools / returning to keys. */
    val ChevronLeft: ImageVector by lazy {
        ImageVector.Builder("ChevronLeft", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.4f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(14.8f, 6.2f)
                lineTo(8.8f, 12f)
                lineTo(14.8f, 17.8f)
            }
        }.build()
    }

    /** Gboard-style Dual-Script Translate icon (文 / A badge). */
    val TranslateGlyph: ImageVector by lazy {
        ImageVector.Builder("TranslateGlyph", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Top-left script glyph
                moveTo(4f, 6.5f); horizontalLineTo(12.5f)
                moveTo(8.2f, 4.2f); verticalLineTo(6.5f)
                moveTo(10.8f, 6.5f); curveTo(10.2f, 10.2f, 7.6f, 13.1f, 4.2f, 14.5f)
                moveTo(6.0f, 8.8f); curveTo(7.4f, 10.8f, 9.2f, 12.6f, 11.4f, 13.8f)
                // Bottom-right Latin 'A'
                moveTo(13.2f, 19.5f); lineTo(16.6f, 10.8f); lineTo(20.0f, 19.5f)
                moveTo(14.4f, 16.6f); horizontalLineTo(18.8f)
            }
        }.build()
    }

    /** One-Handed Ergonomic Frame icon. */
    val OneHanded: ImageVector by lazy {
        ImageVector.Builder("OneHanded", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.5f, 3.5f); horizontalLineTo(18.5f); verticalLineTo(20.5f); horizontalLineTo(5.5f); close()
                moveTo(9.5f, 11.5f); horizontalLineTo(18.5f); verticalLineTo(17.5f); horizontalLineTo(9.5f); close()
                moveTo(11.5f, 7.2f); lineTo(14.5f, 7.2f)
            }
        }.build()
    }

    /** Floating Detached Keyboard icon. */
    val FloatingBoard: ImageVector by lazy {
        ImageVector.Builder("FloatingBoard", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 6.5f)
                curveTo(3.5f, 5.4f, 4.4f, 4.5f, 5.5f, 4.5f)
                horizontalLineTo(18.5f)
                curveTo(19.6f, 4.5f, 20.5f, 5.4f, 20.5f, 6.5f)
                verticalLineTo(14.5f)
                curveTo(20.5f, 15.6f, 19.6f, 16.5f, 18.5f, 16.5f)
                horizontalLineTo(5.5f)
                curveTo(4.4f, 16.5f, 3.5f, 15.6f, 3.5f, 14.5f)
                close()
                moveTo(8.5f, 19.5f); horizontalLineTo(15.5f)
                moveTo(7.2f, 9f); horizontalLineTo(9.2f)
                moveTo(11f, 9f); horizontalLineTo(13f)
                moveTo(14.8f, 9f); horizontalLineTo(16.8f)
                moveTo(8.5f, 12.8f); horizontalLineTo(15.5f)
            }
        }.build()
    }

    /** Foldable Split Keyboard icon. */
    val SplitBoard: ImageVector by lazy {
        ImageVector.Builder("SplitBoard", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 6.5f); horizontalLineTo(10f); verticalLineTo(17.5f); horizontalLineTo(3f); close()
                moveTo(14f, 6.5f); horizontalLineTo(21f); verticalLineTo(17.5f); horizontalLineTo(14f); close()
                moveTo(12f, 4.5f); verticalLineTo(19.5f)
            }
        }.build()
    }

    /** Theme Swatch Palette icon for instant theme cycling. */
    val ThemePalette: ImageVector by lazy {
        ImageVector.Builder("ThemePalette", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.2f)
                curveTo(7.1f, 3.2f, 3.2f, 7.1f, 3.2f, 12f)
                curveTo(3.2f, 16.9f, 7.1f, 20.8f, 12f, 20.8f)
                curveTo(13.4f, 20.8f, 14.5f, 19.7f, 14.5f, 18.3f)
                curveTo(14.5f, 17.6f, 14.2f, 17.0f, 13.8f, 16.5f)
                curveTo(13.4f, 16.0f, 13.8f, 15.2f, 14.5f, 15.2f)
                horizontalLineTo(16.6f)
                curveTo(19.0f, 15.2f, 20.8f, 13.3f, 20.8f, 10.9f)
                curveTo(20.8f, 6.6f, 16.9f, 3.2f, 12f, 3.2f)
                close()
                moveTo(7.5f, 11.2f); lineTo(7.51f, 11.2f)
                moveTo(10.2f, 7.6f); lineTo(10.21f, 7.6f)
                moveTo(14.6f, 7.6f); lineTo(14.61f, 7.6f)
                moveTo(16.8f, 11.0f); lineTo(16.81f, 11.0f)
            }
        }.build()
    }

    /** Crisp Number Row hash/123 icon. */
    val NumberRowIcon: ImageVector by lazy {
        ImageVector.Builder("NumberRowIcon", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.5f, 9f); horizontalLineTo(19.5f)
                moveTo(4.5f, 15f); horizontalLineTo(19.5f)
                moveTo(9.5f, 4.5f); lineTo(7.8f, 19.5f)
                moveTo(16.2f, 4.5f); lineTo(14.5f, 19.5f)
            }
        }.build()
    }
}

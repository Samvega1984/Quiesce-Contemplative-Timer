package com.example.ui.theme

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Lightweight local Material icon vectors replacing the multi-thousand-class
 * `material-icons-extended` dependency so release builds stay fast and compact.
 */
object AppIcons {

    val VolumeUp: ImageVector
        get() {
            if (_volumeUp != null) return _volumeUp!!
            _volumeUp = materialIcon(name = "AutoMirrored.Rounded.VolumeUp", autoMirror = true) {
                materialPath {
                    moveTo(3.0f, 10.0f)
                    verticalLineToRelative(4.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(3.0f)
                    lineToRelative(3.29f, 3.29f)
                    curveToRelative(0.63f, 0.63f, 1.71f, 0.18f, 1.71f, -0.71f)
                    verticalLineTo(6.41f)
                    curveToRelative(0.0f, -0.89f, -1.08f, -1.34f, -1.71f, -0.71f)
                    lineTo(7.0f, 9.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    close()
                    moveTo(16.5f, 12.0f)
                    curveToRelative(0.0f, -1.77f, -1.02f, -3.29f, -2.5f, -4.03f)
                    verticalLineToRelative(8.05f)
                    curveToRelative(1.48f, -0.73f, 2.5f, -2.25f, 2.5f, -4.02f)
                    close()
                    moveTo(14.0f, 4.45f)
                    verticalLineToRelative(0.2f)
                    curveToRelative(0.0f, 0.38f, 0.25f, 0.71f, 0.6f, 0.85f)
                    curveTo(17.18f, 6.53f, 19.0f, 9.06f, 19.0f, 12.0f)
                    reflectiveCurveToRelative(-1.82f, 5.47f, -4.4f, 6.5f)
                    curveToRelative(-0.36f, 0.14f, -0.6f, 0.47f, -0.6f, 0.85f)
                    verticalLineToRelative(0.2f)
                    curveToRelative(0.0f, 0.63f, 0.63f, 1.07f, 1.21f, 0.85f)
                    curveTo(18.6f, 19.11f, 21.0f, 15.84f, 21.0f, 12.0f)
                    reflectiveCurveToRelative(-2.4f, -7.11f, -5.79f, -8.4f)
                    curveToRelative(-0.58f, -0.23f, -1.21f, 0.22f, -1.21f, 0.85f)
                    close()
                }
            }
            return _volumeUp!!
        }
    private var _volumeUp: ImageVector? = null

    val VolumeOff: ImageVector
        get() {
            if (_volumeOff != null) return _volumeOff!!
            _volumeOff = materialIcon(name = "AutoMirrored.Rounded.VolumeOff", autoMirror = true) {
                materialPath {
                    moveTo(3.63f, 3.63f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineTo(7.29f, 8.7f)
                    lineTo(7.0f, 9.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(4.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(3.0f)
                    lineToRelative(3.29f, 3.29f)
                    curveToRelative(0.63f, 0.63f, 1.71f, 0.18f, 1.71f, -0.71f)
                    verticalLineToRelative(-4.17f)
                    lineToRelative(4.18f, 4.18f)
                    curveToRelative(-0.49f, 0.37f, -1.02f, 0.68f, -1.6f, 0.91f)
                    curveToRelative(-0.36f, 0.15f, -0.58f, 0.53f, -0.58f, 0.92f)
                    curveToRelative(0.0f, 0.72f, 0.73f, 1.18f, 1.39f, 0.91f)
                    curveToRelative(0.8f, -0.33f, 1.55f, -0.77f, 2.22f, -1.31f)
                    lineToRelative(1.34f, 1.34f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineTo(5.05f, 3.63f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.42f, 0.0f)
                    close()
                    moveTo(19.0f, 12.0f)
                    curveToRelative(0.0f, 0.82f, -0.15f, 1.61f, -0.41f, 2.34f)
                    lineToRelative(1.53f, 1.53f)
                    curveToRelative(0.56f, -1.17f, 0.88f, -2.48f, 0.88f, -3.87f)
                    curveToRelative(0.0f, -3.83f, -2.4f, -7.11f, -5.78f, -8.4f)
                    curveToRelative(-0.59f, -0.23f, -1.22f, 0.23f, -1.22f, 0.86f)
                    verticalLineToRelative(0.19f)
                    curveToRelative(0.0f, 0.38f, 0.25f, 0.71f, 0.61f, 0.85f)
                    curveTo(17.18f, 6.54f, 19.0f, 9.06f, 19.0f, 12.0f)
                    close()
                    moveTo(10.29f, 5.71f)
                    lineTo(10.12f, 5.88f)
                    lineTo(12.0f, 7.76f)
                    verticalLineTo(6.41f)
                    curveToRelative(0.0f, -0.89f, -1.08f, -1.33f, -1.71f, -0.7f)
                    close()
                    moveTo(16.5f, 12.0f)
                    curveToRelative(0.0f, -1.77f, -1.02f, -3.29f, -2.5f, -4.03f)
                    verticalLineToRelative(1.79f)
                    lineToRelative(2.48f, 2.48f)
                    curveToRelative(0.01f, -0.08f, 0.02f, -0.16f, 0.02f, -0.24f)
                    close()
                }
            }
            return _volumeOff!!
        }
    private var _volumeOff: ImageVector? = null

    val BarChart: ImageVector
        get() {
            if (_barChart != null) return _barChart!!
            _barChart = materialIcon(name = "Outlined.BarChart") {
                materialPath {
                    moveTo(4.0f, 9.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(11.0f)
                    horizontalLineTo(4.0f)
                    close()
                    moveTo(16.0f, 13.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(7.0f)
                    horizontalLineToRelative(-4.0f)
                    close()
                    moveTo(10.0f, 4.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(16.0f)
                    horizontalLineToRelative(-4.0f)
                    close()
                }
            }
            return _barChart!!
        }
    private var _barChart: ImageVector? = null

    val Download: ImageVector
        get() {
            if (_download != null) return _download!!
            _download = materialIcon(name = "Outlined.Download") {
                materialPath {
                    moveTo(19.0f, 9.0f)
                    horizontalLineToRelative(-4.0f)
                    verticalLineTo(3.0f)
                    horizontalLineTo(9.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineTo(5.0f)
                    lineToRelative(7.0f, 7.0f)
                    lineToRelative(7.0f, -7.0f)
                    close()
                    moveTo(11.0f, 11.0f)
                    verticalLineTo(5.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(1.17f)
                    lineTo(12.0f, 13.17f)
                    lineTo(9.83f, 11.0f)
                    horizontalLineTo(11.0f)
                    close()
                    moveTo(5.0f, 18.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineTo(5.0f)
                    close()
                }
            }
            return _download!!
        }
    private var _download: ImageVector? = null

    val Upload: ImageVector
        get() {
            if (_upload != null) return _upload!!
            _upload = materialIcon(name = "Outlined.Upload") {
                materialPath {
                    moveTo(9.0f, 16.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineToRelative(-6.0f)
                    horizontalLineToRelative(4.0f)
                    lineToRelative(-7.0f, -7.0f)
                    lineToRelative(-7.0f, 7.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(6.0f)
                    close()
                    moveTo(12.0f, 5.83f)
                    lineTo(14.17f, 8.0f)
                    horizontalLineTo(13.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineTo(8.0f)
                    horizontalLineTo(9.83f)
                    lineTo(12.0f, 5.83f)
                    close()
                    moveTo(5.0f, 18.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineTo(5.0f)
                    close()
                }
            }
            return _upload!!
        }
    private var _upload: ImageVector? = null

    val EditNote: ImageVector
        get() {
            if (_editNote != null) return _editNote!!
            _editNote = materialIcon(name = "Outlined.EditNote") {
                materialPath {
                    moveTo(3.0f, 10.0f)
                    horizontalLineToRelative(11.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineTo(3.0f)
                    verticalLineTo(10.0f)
                    close()
                    moveTo(3.0f, 8.0f)
                    horizontalLineToRelative(11.0f)
                    verticalLineTo(6.0f)
                    horizontalLineTo(3.0f)
                    verticalLineTo(8.0f)
                    close()
                    moveTo(3.0f, 16.0f)
                    horizontalLineToRelative(7.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineTo(3.0f)
                    verticalLineTo(16.0f)
                    close()
                    moveTo(18.01f, 12.87f)
                    lineToRelative(0.71f, -0.71f)
                    curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
                    lineToRelative(0.71f, 0.71f)
                    curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(-0.71f, 0.71f)
                    lineTo(18.01f, 12.87f)
                    close()
                    moveTo(17.3f, 13.58f)
                    lineToRelative(-5.3f, 5.3f)
                    verticalLineTo(21.0f)
                    horizontalLineToRelative(2.12f)
                    lineToRelative(5.3f, -5.3f)
                    lineTo(17.3f, 13.58f)
                    close()
                }
            }
            return _editNote!!
        }
    private var _editNote: ImageVector? = null

    val Watch: ImageVector
        get() {
            if (_watch != null) return _watch!!
            _watch = materialIcon(name = "Outlined.Watch") {
                materialPath {
                    moveTo(14.31f, 2.0f)
                    lineToRelative(0.41f, 2.48f)
                    curveTo(13.87f, 4.17f, 12.96f, 4.0f, 12.0f, 4.0f)
                    curveToRelative(-0.95f, 0.0f, -1.87f, 0.17f, -2.71f, 0.47f)
                    lineTo(9.7f, 2.0f)
                    horizontalLineToRelative(4.61f)
                    moveToRelative(0.41f, 17.52f)
                    lineTo(14.31f, 22.0f)
                    horizontalLineTo(9.7f)
                    lineToRelative(-0.41f, -2.47f)
                    curveToRelative(0.84f, 0.3f, 1.76f, 0.47f, 2.71f, 0.47f)
                    curveToRelative(0.96f, 0.0f, 1.87f, -0.17f, 2.72f, -0.48f)
                    moveTo(16.0f, 0.0f)
                    horizontalLineTo(8.0f)
                    lineToRelative(-0.95f, 5.73f)
                    curveTo(5.19f, 7.19f, 4.0f, 9.45f, 4.0f, 12.0f)
                    reflectiveCurveToRelative(1.19f, 4.81f, 3.05f, 6.27f)
                    lineTo(8.0f, 24.0f)
                    horizontalLineToRelative(8.0f)
                    lineToRelative(0.96f, -5.73f)
                    curveTo(18.81f, 16.81f, 20.0f, 14.54f, 20.0f, 12.0f)
                    reflectiveCurveToRelative(-1.19f, -4.81f, -3.04f, -6.27f)
                    lineTo(16.0f, 0.0f)
                    close()
                    moveTo(12.0f, 18.0f)
                    curveToRelative(-3.31f, 0.0f, -6.0f, -2.69f, -6.0f, -6.0f)
                    reflectiveCurveToRelative(2.69f, -6.0f, 6.0f, -6.0f)
                    reflectiveCurveToRelative(6.0f, 2.69f, 6.0f, 6.0f)
                    reflectiveCurveToRelative(-2.69f, 6.0f, -6.0f, 6.0f)
                    close()
                }
            }
            return _watch!!
        }
    private var _watch: ImageVector? = null

    val Air: ImageVector
        get() {
            if (_air != null) return _air!!
            _air = materialIcon(name = "Rounded.Air") {
                materialPath {
                    moveTo(14.5f, 17.0f)
                    curveToRelative(0.0f, 1.65f, -1.35f, 3.0f, -3.0f, 3.0f)
                    curveToRelative(-1.11f, 0.0f, -2.08f, -0.61f, -2.6f, -1.51f)
                    curveToRelative(-0.27f, -0.47f, -0.11f, -1.08f, 0.36f, -1.35f)
                    curveToRelative(0.47f, -0.27f, 1.08f, -0.11f, 1.35f, 0.36f)
                    curveToRelative(0.18f, 0.3f, 0.51f, 0.5f, 0.89f, 0.5f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(3.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(8.5f)
                    curveToRelative(1.65f, 0.0f, 3.0f, 1.35f, 3.0f, 3.0f)
                    close()
                    moveTo(19.0f, 6.5f)
                    curveTo(19.0f, 4.57f, 17.43f, 3.0f, 15.5f, 3.0f)
                    curveToRelative(-1.46f, 0.0f, -2.72f, 0.9f, -3.24f, 2.18f)
                    curveToRelative(-0.21f, 0.51f, 0.04f, 1.09f, 0.55f, 1.3f)
                    curveToRelative(0.51f, 0.21f, 1.09f, -0.04f, 1.3f, -0.55f)
                    curveToRelative(0.23f, -0.55f, 0.76f, -0.93f, 1.39f, -0.93f)
                    curveToRelative(0.83f, 0.0f, 1.5f, 0.67f, 1.5f, 1.5f)
                    reflectiveCurveTo(16.33f, 8.0f, 15.5f, 8.0f)
                    horizontalLineTo(3.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(12.5f)
                    curveToRelative(1.93f, 0.0f, 3.5f, -1.57f, 3.5f, -3.5f)
                    close()
                    moveTo(18.5f, 11.0f)
                    horizontalLineTo(3.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(15.5f)
                    curveToRelative(0.83f, 0.0f, 1.5f, 0.67f, 1.5f, 1.5f)
                    reflectiveCurveTo(19.33f, 16.0f, 18.5f, 16.0f)
                    curveToRelative(-0.63f, 0.0f, -1.16f, -0.38f, -1.39f, -0.93f)
                    curveToRelative(-0.21f, -0.51f, -0.79f, -0.76f, -1.3f, -0.55f)
                    curveToRelative(-0.51f, 0.21f, -0.76f, 0.79f, -0.55f, 1.3f)
                    curveTo(15.78f, 17.1f, 17.04f, 18.0f, 18.5f, 18.0f)
                    curveToRelative(1.93f, 0.0f, 3.5f, -1.57f, 3.5f, -3.5f)
                    reflectiveCurveTo(20.43f, 11.0f, 18.5f, 11.0f)
                    close()
                }
            }
            return _air!!
        }
    private var _air: ImageVector? = null

    val AllInclusive: ImageVector
        get() {
            if (_allInclusive != null) return _allInclusive!!
            _allInclusive = materialIcon(name = "Rounded.AllInclusive") {
                materialPath {
                    moveTo(18.6f, 6.62f)
                    curveToRelative(-1.44f, 0.0f, -2.8f, 0.56f, -3.77f, 1.53f)
                    lineTo(7.8f, 14.39f)
                    curveToRelative(-0.64f, 0.64f, -1.49f, 0.99f, -2.4f, 0.99f)
                    curveToRelative(-1.87f, 0.0f, -3.39f, -1.51f, -3.39f, -3.38f)
                    reflectiveCurveTo(3.53f, 8.62f, 5.4f, 8.62f)
                    curveToRelative(0.91f, 0.0f, 1.76f, 0.35f, 2.44f, 1.03f)
                    lineToRelative(1.13f, 1.0f)
                    lineToRelative(1.51f, -1.34f)
                    lineTo(9.22f, 8.2f)
                    curveTo(8.2f, 7.18f, 6.84f, 6.62f, 5.4f, 6.62f)
                    curveTo(2.42f, 6.62f, 0.0f, 9.04f, 0.0f, 12.0f)
                    reflectiveCurveToRelative(2.42f, 5.38f, 5.4f, 5.38f)
                    curveToRelative(1.44f, 0.0f, 2.8f, -0.56f, 3.77f, -1.53f)
                    lineToRelative(7.03f, -6.24f)
                    curveToRelative(0.64f, -0.64f, 1.49f, -0.99f, 2.4f, -0.99f)
                    curveToRelative(1.87f, 0.0f, 3.39f, 1.51f, 3.39f, 3.38f)
                    reflectiveCurveToRelative(-1.52f, 3.38f, -3.39f, 3.38f)
                    curveToRelative(-0.9f, 0.0f, -1.76f, -0.35f, -2.44f, -1.03f)
                    lineToRelative(-1.14f, -1.01f)
                    lineToRelative(-1.51f, 1.34f)
                    lineToRelative(1.27f, 1.12f)
                    curveToRelative(1.02f, 1.01f, 2.37f, 1.57f, 3.82f, 1.57f)
                    curveToRelative(2.98f, 0.0f, 5.4f, -2.41f, 5.4f, -5.38f)
                    reflectiveCurveToRelative(-2.42f, -5.37f, -5.4f, -5.37f)
                    close()
                }
            }
            return _allInclusive!!
        }
    private var _allInclusive: ImageVector? = null

    val BrightnessLow: ImageVector
        get() {
            if (_brightnessLow != null) return _brightnessLow!!
            _brightnessLow = materialIcon(name = "Rounded.BrightnessLow") {
                materialPath {
                    moveTo(20.0f, 15.31f)
                    lineToRelative(2.6f, -2.6f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineTo(20.0f, 8.69f)
                    verticalLineTo(5.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-3.69f)
                    lineToRelative(-2.6f, -2.6f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineTo(8.69f, 4.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(3.69f)
                    lineToRelative(-2.6f, 2.6f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineTo(4.0f, 15.3f)
                    verticalLineTo(19.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(3.69f)
                    lineToRelative(2.6f, 2.6f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineToRelative(2.6f, -2.6f)
                    horizontalLineTo(19.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-3.69f)
                    close()
                    moveTo(12.0f, 18.0f)
                    curveToRelative(-3.31f, 0.0f, -6.0f, -2.69f, -6.0f, -6.0f)
                    reflectiveCurveToRelative(2.69f, -6.0f, 6.0f, -6.0f)
                    reflectiveCurveToRelative(6.0f, 2.69f, 6.0f, 6.0f)
                    reflectiveCurveToRelative(-2.69f, 6.0f, -6.0f, 6.0f)
                    close()
                }
            }
            return _brightnessLow!!
        }
    private var _brightnessLow: ImageVector? = null

    val CalendarMonth: ImageVector
        get() {
            if (_calendarMonth != null) return _calendarMonth!!
            _calendarMonth = materialIcon(name = "Rounded.CalendarMonth") {
                materialPath {
                    moveTo(19.0f, 4.0f)
                    horizontalLineToRelative(-1.0f)
                    verticalLineTo(3.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineTo(8.0f)
                    verticalLineTo(3.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-1.11f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
                    lineTo(3.0f, 20.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(6.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(19.0f, 20.0f)
                    horizontalLineTo(5.0f)
                    verticalLineTo(10.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineTo(20.0f)
                    close()
                    moveTo(9.0f, 14.0f)
                    horizontalLineTo(7.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(14.0f)
                    close()
                    moveTo(13.0f, 14.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(14.0f)
                    close()
                    moveTo(17.0f, 14.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(14.0f)
                    close()
                    moveTo(9.0f, 18.0f)
                    horizontalLineTo(7.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(18.0f)
                    close()
                    moveTo(13.0f, 18.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(18.0f)
                    close()
                    moveTo(17.0f, 18.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(18.0f)
                    close()
                }
            }
            return _calendarMonth!!
        }
    private var _calendarMonth: ImageVector? = null

    val DoNotDisturbOn: ImageVector
        get() {
            if (_doNotDisturbOn != null) return _doNotDisturbOn!!
            _doNotDisturbOn = materialIcon(name = "Rounded.DoNotDisturbOn") {
                materialPath {
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(16.0f, 13.0f)
                    horizontalLineTo(8.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                }
            }
            return _doNotDisturbOn!!
        }
    private var _doNotDisturbOn: ImageVector? = null

    val EmojiEvents: ImageVector
        get() {
            if (_emojiEvents != null) return _emojiEvents!!
            _emojiEvents = materialIcon(name = "Rounded.EmojiEvents") {
                materialPath {
                    moveTo(19.0f, 5.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineTo(4.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(8.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(1.0f)
                    curveToRelative(0.0f, 2.55f, 1.92f, 4.63f, 4.39f, 4.94f)
                    curveToRelative(0.63f, 1.5f, 1.98f, 2.63f, 3.61f, 2.96f)
                    verticalLineTo(19.0f)
                    horizontalLineTo(8.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineToRelative(-3.1f)
                    curveToRelative(1.63f, -0.33f, 2.98f, -1.46f, 3.61f, -2.96f)
                    curveTo(19.08f, 12.63f, 21.0f, 10.55f, 21.0f, 8.0f)
                    verticalLineTo(7.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(5.0f, 8.0f)
                    verticalLineTo(7.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(3.82f)
                    curveTo(5.84f, 10.4f, 5.0f, 9.3f, 5.0f, 8.0f)
                    close()
                    moveTo(19.0f, 8.0f)
                    curveToRelative(0.0f, 1.3f, -0.84f, 2.4f, -2.0f, 2.82f)
                    verticalLineTo(7.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(1.0f)
                    close()
                }
            }
            return _emojiEvents!!
        }
    private var _emojiEvents: ImageVector? = null

    val EventAvailable: ImageVector
        get() {
            if (_eventAvailable != null) return _eventAvailable!!
            _eventAvailable = materialIcon(name = "Rounded.EventAvailable") {
                materialPath {
                    moveTo(16.0f, 10.53f)
                    curveToRelative(-0.29f, -0.29f, -0.77f, -0.29f, -1.06f, 0.0f)
                    lineToRelative(-4.35f, 4.35f)
                    lineTo(9.0f, 13.29f)
                    curveToRelative(-0.29f, -0.29f, -0.77f, -0.29f, -1.06f, 0.0f)
                    curveToRelative(-0.29f, 0.29f, -0.29f, 0.77f, 0.0f, 1.06f)
                    lineToRelative(1.94f, 1.94f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineToRelative(4.7f, -4.7f)
                    curveToRelative(0.3f, -0.29f, 0.3f, -0.77f, 0.01f, -1.06f)
                    close()
                    moveTo(19.0f, 3.0f)
                    horizontalLineToRelative(-1.0f)
                    verticalLineTo(2.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineTo(8.0f)
                    verticalLineTo(2.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(5.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(18.0f, 19.0f)
                    horizontalLineTo(6.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    verticalLineTo(8.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineToRelative(10.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                }
            }
            return _eventAvailable!!
        }
    private var _eventAvailable: ImageVector? = null

    val GraphicEq: ImageVector
        get() {
            if (_graphicEq != null) return _graphicEq!!
            _graphicEq = materialIcon(name = "Rounded.GraphicEq") {
                materialPath {
                    moveTo(8.0f, 18.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineTo(7.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(10.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    close()
                    moveTo(12.0f, 22.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineTo(3.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(18.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    close()
                    moveTo(4.0f, 14.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-2.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(2.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    close()
                    moveTo(16.0f, 18.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineTo(7.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(10.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    close()
                    moveTo(19.0f, 11.0f)
                    verticalLineToRelative(2.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-2.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    close()
                }
            }
            return _graphicEq!!
        }
    private var _graphicEq: ImageVector? = null

    val Headphones: ImageVector
        get() {
            if (_headphones != null) return _headphones!!
            _headphones = materialIcon(name = "Rounded.Headphones") {
                materialPath {
                    moveTo(12.0f, 3.0f)
                    curveToRelative(-4.97f, 0.0f, -9.0f, 4.03f, -9.0f, 9.0f)
                    verticalLineToRelative(7.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineToRelative(-4.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(-1.0f)
                    curveToRelative(0.0f, -3.87f, 3.13f, -7.0f, 7.0f, -7.0f)
                    reflectiveCurveToRelative(7.0f, 3.13f, 7.0f, 7.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineToRelative(-2.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(4.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineToRelative(-7.0f)
                    curveToRelative(0.0f, -4.97f, -4.03f, -9.0f, -9.0f, -9.0f)
                    close()
                }
            }
            return _headphones!!
        }
    private var _headphones: ImageVector? = null

    val LocalFireDepartment: ImageVector
        get() {
            if (_localFireDepartment != null) return _localFireDepartment!!
            _localFireDepartment = materialIcon(name = "Rounded.LocalFireDepartment") {
                materialPath {
                    moveTo(12.0f, 12.9f)
                    lineToRelative(-2.13f, 2.09f)
                    curveTo(9.31f, 15.55f, 9.0f, 16.28f, 9.0f, 17.06f)
                    curveTo(9.0f, 18.68f, 10.35f, 20.0f, 12.0f, 20.0f)
                    reflectiveCurveToRelative(3.0f, -1.32f, 3.0f, -2.94f)
                    curveToRelative(0.0f, -0.78f, -0.31f, -1.52f, -0.87f, -2.07f)
                    lineTo(12.0f, 12.9f)
                    close()
                }
                materialPath {
                    moveTo(16.0f, 6.0f)
                    lineToRelative(-0.44f, 0.55f)
                    curveTo(14.38f, 8.02f, 12.0f, 7.19f, 12.0f, 5.3f)
                    verticalLineTo(2.0f)
                    curveToRelative(0.0f, 0.0f, -8.0f, 4.0f, -8.0f, 11.0f)
                    curveToRelative(0.0f, 2.92f, 1.56f, 5.47f, 3.89f, 6.86f)
                    curveTo(7.33f, 19.07f, 7.0f, 18.1f, 7.0f, 17.06f)
                    curveToRelative(0.0f, -1.32f, 0.52f, -2.56f, 1.47f, -3.5f)
                    lineTo(12.0f, 10.1f)
                    lineToRelative(3.53f, 3.47f)
                    curveToRelative(0.95f, 0.93f, 1.47f, 2.17f, 1.47f, 3.5f)
                    curveToRelative(0.0f, 1.02f, -0.31f, 1.96f, -0.85f, 2.75f)
                    curveToRelative(1.89f, -1.15f, 3.29f, -3.06f, 3.71f, -5.3f)
                    curveTo(20.52f, 10.97f, 18.79f, 7.62f, 16.0f, 6.0f)
                    close()
                }
            }
            return _localFireDepartment!!
        }
    private var _localFireDepartment: ImageVector? = null

    val MoreTime: ImageVector
        get() {
            if (_moreTime != null) return _moreTime!!
            _moreTime = materialIcon(name = "Rounded.MoreTime") {
                materialPath {
                    moveTo(10.75f, 8.0f)
                    curveToRelative(-0.41f, 0.0f, -0.75f, 0.34f, -0.75f, 0.75f)
                    verticalLineToRelative(4.69f)
                    curveToRelative(0.0f, 0.35f, 0.18f, 0.67f, 0.47f, 0.85f)
                    lineToRelative(3.64f, 2.24f)
                    curveToRelative(0.33f, 0.2f, 0.76f, 0.11f, 0.97f, -0.21f)
                    curveToRelative(0.23f, -0.34f, 0.12f, -0.8f, -0.23f, -1.01f)
                    lineTo(11.5f, 13.3f)
                    verticalLineTo(8.75f)
                    curveTo(11.5f, 8.34f, 11.16f, 8.0f, 10.75f, 8.0f)
                    close()
                }
                materialPath {
                    moveTo(17.92f, 12.0f)
                    curveToRelative(0.05f, 0.33f, 0.08f, 0.66f, 0.08f, 1.0f)
                    curveToRelative(0.0f, 3.9f, -3.1f, 7.0f, -7.0f, 7.0f)
                    reflectiveCurveToRelative(-7.0f, -3.1f, -7.0f, -7.0f)
                    curveToRelative(0.0f, -3.9f, 3.1f, -7.0f, 7.0f, -7.0f)
                    curveToRelative(0.7f, 0.0f, 1.37f, 0.1f, 2.0f, 0.29f)
                    verticalLineTo(4.23f)
                    curveTo(12.36f, 4.08f, 11.69f, 4.0f, 11.0f, 4.0f)
                    curveToRelative(-5.0f, 0.0f, -9.0f, 4.0f, -9.0f, 9.0f)
                    reflectiveCurveToRelative(4.0f, 9.0f, 9.0f, 9.0f)
                    reflectiveCurveToRelative(9.0f, -4.0f, 9.0f, -9.0f)
                    curveToRelative(0.0f, -0.34f, -0.02f, -0.67f, -0.06f, -1.0f)
                    horizontalLineTo(17.92f)
                    close()
                }
                materialPath {
                    moveTo(22.0f, 5.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineTo(3.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-2.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineTo(7.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    close()
                }
            }
            return _moreTime!!
        }
    private var _moreTime: ImageVector? = null

    val NotificationsActive: ImageVector
        get() {
            if (_notificationsActive != null) return _notificationsActive!!
            _notificationsActive = materialIcon(name = "Rounded.NotificationsActive") {
                materialPath {
                    moveTo(12.0f, 22.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    horizontalLineToRelative(-4.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    close()
                    moveTo(18.0f, 16.0f)
                    verticalLineToRelative(-5.0f)
                    curveToRelative(0.0f, -3.07f, -1.63f, -5.64f, -4.5f, -6.32f)
                    verticalLineTo(4.0f)
                    curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
                    reflectiveCurveToRelative(-1.5f, 0.67f, -1.5f, 1.5f)
                    verticalLineToRelative(0.68f)
                    curveTo(7.64f, 5.36f, 6.0f, 7.92f, 6.0f, 11.0f)
                    verticalLineToRelative(5.0f)
                    lineToRelative(-1.29f, 1.29f)
                    curveToRelative(-0.63f, 0.63f, -0.19f, 1.71f, 0.7f, 1.71f)
                    horizontalLineToRelative(13.17f)
                    curveToRelative(0.89f, 0.0f, 1.34f, -1.08f, 0.71f, -1.71f)
                    lineTo(18.0f, 16.0f)
                    close()
                    moveTo(7.58f, 4.08f)
                    lineTo(6.15f, 2.65f)
                    curveTo(3.75f, 4.48f, 2.17f, 7.3f, 2.03f, 10.5f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(0.15f, -2.65f, 1.51f, -4.97f, 3.55f, -6.42f)
                    close()
                    moveTo(19.97f, 10.5f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(-0.15f, -3.2f, -1.73f, -6.02f, -4.12f, -7.85f)
                    lineToRelative(-1.42f, 1.43f)
                    curveToRelative(2.02f, 1.45f, 3.39f, 3.77f, 3.54f, 6.42f)
                    close()
                }
            }
            return _notificationsActive!!
        }
    private var _notificationsActive: ImageVector? = null

    val Pause: ImageVector
        get() {
            if (_pause != null) return _pause!!
            _pause = materialIcon(name = "Rounded.Pause") {
                materialPath {
                    moveTo(8.0f, 19.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(7.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(10.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    close()
                    moveTo(14.0f, 7.0f)
                    verticalLineToRelative(10.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(7.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
                    close()
                }
            }
            return _pause!!
        }
    private var _pause: ImageVector? = null

    val Remove: ImageVector
        get() {
            if (_remove != null) return _remove!!
            _remove = materialIcon(name = "Rounded.Remove") {
                materialPath {
                    moveTo(18.0f, 13.0f)
                    horizontalLineTo(6.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(12.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                }
            }
            return _remove!!
        }
    private var _remove: ImageVector? = null

    val Replay: ImageVector
        get() {
            if (_replay != null) return _replay!!
            _replay = materialIcon(name = "Rounded.Replay") {
                materialPath {
                    moveTo(12.0f, 5.0f)
                    verticalLineTo(2.21f)
                    curveToRelative(0.0f, -0.45f, -0.54f, -0.67f, -0.85f, -0.35f)
                    lineToRelative(-3.8f, 3.79f)
                    curveToRelative(-0.2f, 0.2f, -0.2f, 0.51f, 0.0f, 0.71f)
                    lineToRelative(3.79f, 3.79f)
                    curveToRelative(0.32f, 0.31f, 0.86f, 0.09f, 0.86f, -0.36f)
                    verticalLineTo(7.0f)
                    curveToRelative(3.73f, 0.0f, 6.68f, 3.42f, 5.86f, 7.29f)
                    curveToRelative(-0.47f, 2.27f, -2.31f, 4.1f, -4.57f, 4.57f)
                    curveToRelative(-3.57f, 0.75f, -6.75f, -1.7f, -7.23f, -5.01f)
                    curveToRelative(-0.07f, -0.48f, -0.49f, -0.85f, -0.98f, -0.85f)
                    curveToRelative(-0.6f, 0.0f, -1.08f, 0.53f, -1.0f, 1.13f)
                    curveToRelative(0.62f, 4.39f, 4.8f, 7.64f, 9.53f, 6.72f)
                    curveToRelative(3.12f, -0.62f, 5.63f, -3.12f, 6.24f, -6.24f)
                    curveTo(20.84f, 9.48f, 16.94f, 5.0f, 12.0f, 5.0f)
                    close()
                }
            }
            return _replay!!
        }
    private var _replay: ImageVector? = null

    val Schedule: ImageVector
        get() {
            if (_schedule != null) return _schedule!!
            _schedule = materialIcon(name = "Rounded.Schedule") {
                materialPath {
                    moveTo(11.99f, 2.0f)
                    curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
                    curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
                    reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
                    reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
                    close()
                    moveTo(11.78f, 7.0f)
                    horizontalLineToRelative(-0.06f)
                    curveToRelative(-0.4f, 0.0f, -0.72f, 0.32f, -0.72f, 0.72f)
                    verticalLineToRelative(4.72f)
                    curveToRelative(0.0f, 0.35f, 0.18f, 0.68f, 0.49f, 0.86f)
                    lineToRelative(4.15f, 2.49f)
                    curveToRelative(0.34f, 0.2f, 0.78f, 0.1f, 0.98f, -0.24f)
                    curveToRelative(0.21f, -0.34f, 0.1f, -0.79f, -0.25f, -0.99f)
                    lineToRelative(-3.87f, -2.3f)
                    verticalLineTo(7.72f)
                    curveToRelative(0.0f, -0.4f, -0.32f, -0.72f, -0.72f, -0.72f)
                    close()
                }
            }
            return _schedule!!
        }
    private var _schedule: ImageVector? = null

    val Stop: ImageVector
        get() {
            if (_stop != null) return _stop!!
            _stop = materialIcon(name = "Rounded.Stop") {
                materialPath {
                    moveTo(8.0f, 6.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, 0.9f, 2.0f, 2.0f)
                    verticalLineToRelative(8.0f)
                    curveToRelative(0.0f, 1.1f, -0.9f, 2.0f, -2.0f, 2.0f)
                    horizontalLineTo(8.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, -0.9f, -2.0f, -2.0f)
                    verticalLineTo(8.0f)
                    curveToRelative(0.0f, -1.1f, 0.9f, -2.0f, 2.0f, -2.0f)
                    close()
                }
            }
            return _stop!!
        }
    private var _stop: ImageVector? = null

    val Timelapse: ImageVector
        get() {
            if (_timelapse != null) return _timelapse!!
            _timelapse = materialIcon(name = "Rounded.Timelapse") {
                materialPath {
                    moveTo(16.24f, 7.76f)
                    curveTo(15.07f, 6.59f, 13.54f, 6.0f, 12.0f, 6.0f)
                    verticalLineToRelative(6.0f)
                    lineToRelative(-4.24f, 4.24f)
                    curveToRelative(2.34f, 2.34f, 6.14f, 2.34f, 8.49f, 0.0f)
                    curveToRelative(2.34f, -2.34f, 2.34f, -6.14f, -0.01f, -8.48f)
                    close()
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
                    reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
                    reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
                    close()
                }
            }
            return _timelapse!!
        }
    private var _timelapse: ImageVector? = null

    val Tune: ImageVector
        get() {
            if (_tune != null) return _tune!!
            _tune = materialIcon(name = "Rounded.Tune") {
                materialPath {
                    moveTo(3.0f, 18.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    close()
                    moveTo(3.0f, 6.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(9.0f)
                    verticalLineTo(5.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    close()
                    moveTo(13.0f, 20.0f)
                    verticalLineToRelative(-1.0f)
                    horizontalLineToRelative(7.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-7.0f)
                    verticalLineToRelative(-1.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(4.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                    close()
                    moveTo(7.0f, 10.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(1.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-4.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    close()
                    moveTo(21.0f, 12.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-9.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(9.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    close()
                    moveTo(16.0f, 9.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineTo(7.0f)
                    horizontalLineToRelative(3.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineTo(4.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(4.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    close()
                }
            }
            return _tune!!
        }
    private var _tune: ImageVector? = null

    val Vibration: ImageVector
        get() {
            if (_vibration != null) return _vibration!!
            _vibration = materialIcon(name = "Rounded.Vibration") {
                materialPath {
                    moveTo(1.0f, 15.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-4.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(4.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    close()
                    moveTo(4.0f, 17.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineTo(8.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(8.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    close()
                    moveTo(22.0f, 10.0f)
                    verticalLineToRelative(4.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-4.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    close()
                    moveTo(20.0f, 17.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineTo(8.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(8.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    close()
                    moveTo(16.5f, 3.0f)
                    horizontalLineToRelative(-9.0f)
                    curveTo(6.67f, 3.0f, 6.0f, 3.67f, 6.0f, 4.5f)
                    verticalLineToRelative(15.0f)
                    curveToRelative(0.0f, 0.83f, 0.67f, 1.5f, 1.5f, 1.5f)
                    horizontalLineToRelative(9.0f)
                    curveToRelative(0.83f, 0.0f, 1.5f, -0.67f, 1.5f, -1.5f)
                    verticalLineToRelative(-15.0f)
                    curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
                    close()
                    moveTo(16.0f, 19.0f)
                    horizontalLineTo(8.0f)
                    verticalLineTo(5.0f)
                    horizontalLineToRelative(8.0f)
                    verticalLineToRelative(14.0f)
                    close()
                }
            }
            return _vibration!!
        }
    private var _vibration: ImageVector? = null

    val Visibility: ImageVector
        get() {
            if (_visibility != null) return _visibility!!
            _visibility = materialIcon(name = "Rounded.Visibility") {
                materialPath {
                    moveTo(12.0f, 4.5f)
                    curveTo(7.0f, 4.5f, 2.73f, 7.61f, 1.0f, 12.0f)
                    curveToRelative(1.73f, 4.39f, 6.0f, 7.5f, 11.0f, 7.5f)
                    reflectiveCurveToRelative(9.27f, -3.11f, 11.0f, -7.5f)
                    curveToRelative(-1.73f, -4.39f, -6.0f, -7.5f, -11.0f, -7.5f)
                    close()
                    moveTo(12.0f, 17.0f)
                    curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
                    reflectiveCurveToRelative(2.24f, -5.0f, 5.0f, -5.0f)
                    reflectiveCurveToRelative(5.0f, 2.24f, 5.0f, 5.0f)
                    reflectiveCurveToRelative(-2.24f, 5.0f, -5.0f, 5.0f)
                    close()
                    moveTo(12.0f, 9.0f)
                    curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
                    reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
                    reflectiveCurveToRelative(3.0f, -1.34f, 3.0f, -3.0f)
                    reflectiveCurveToRelative(-1.34f, -3.0f, -3.0f, -3.0f)
                    close()
                }
            }
            return _visibility!!
        }
    private var _visibility: ImageVector? = null

    val Bookmark: ImageVector
        get() {
            if (_bookmark != null) return _bookmark!!
            _bookmark = materialIcon(name = "Rounded.Bookmark") {
                materialPath {
                    moveTo(17.0f, 3.0f)
                    horizontalLineTo(7.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(16.0f)
                    lineToRelative(7.0f, -3.0f)
                    lineToRelative(7.0f, 3.0f)
                    verticalLineTo(5.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                }
            }
            return _bookmark!!
        }
    private var _bookmark: ImageVector? = null

    val BookmarkBorder: ImageVector
        get() {
            if (_bookmarkBorder != null) return _bookmarkBorder!!
            _bookmarkBorder = materialIcon(name = "Rounded.BookmarkBorder") {
                materialPath {
                    moveTo(17.0f, 3.0f)
                    horizontalLineTo(7.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(16.0f)
                    lineToRelative(7.0f, -3.0f)
                    lineToRelative(7.0f, 3.0f)
                    verticalLineTo(5.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(17.0f, 18.0f)
                    lineToRelative(-5.0f, -2.18f)
                    lineTo(7.0f, 18.0f)
                    verticalLineTo(6.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    verticalLineToRelative(12.0f)
                    close()
                }
            }
            return _bookmarkBorder!!
        }
    private var _bookmarkBorder: ImageVector? = null

    val PushPin: ImageVector
        get() {
            if (_pushPin != null) return _pushPin!!
            _pushPin = materialIcon(name = "Rounded.PushPin") {
                materialPath {
                    moveTo(16.0f, 9.0f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(1.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(7.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(1.0f)
                    verticalLineToRelative(5.0f)
                    curveToRelative(0.0f, 1.66f, -1.34f, 3.0f, -3.0f, 3.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(5.97f)
                    verticalLineToRelative(7.0f)
                    lineToRelative(1.0f, 1.0f)
                    lineToRelative(1.0f, -1.0f)
                    verticalLineToRelative(-7.0f)
                    horizontalLineTo(19.0f)
                    verticalLineToRelative(-2.0f)
                    curveToRelative(-1.66f, 0.0f, -3.0f, -1.34f, -3.0f, -3.0f)
                    close()
                }
            }
            return _pushPin!!
        }
    private var _pushPin: ImageVector? = null

    val Spa: ImageVector
        get() {
            if (_spa != null) return _spa!!
            _spa = materialIcon(name = "Rounded.Spa") {
                materialPath {
                    moveTo(8.55f, 12.0f)
                    curveToRelative(-1.07f, -0.71f, -2.25f, -1.27f, -3.53f, -1.61f)
                    curveToRelative(1.28f, 0.34f, 2.46f, 0.9f, 3.53f, 1.61f)
                    close()
                    moveTo(15.49f, 9.63f)
                    curveTo(15.32f, 6.22f, 13.78f, 3.16f, 12.0f, 2.0f)
                    curveToRelative(-1.78f, 1.16f, -3.32f, 4.22f, -3.49f, 7.63f)
                    curveToRelative(1.28f, 0.68f, 2.46f, 1.56f, 3.49f, 2.63f)
                    curveToRelative(1.03f, -1.07f, 2.21f, -1.95f, 3.49f, -2.63f)
                    close()
                    moveTo(2.0f, 12.0f)
                    curveToRelative(0.0f, 5.52f, 4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    curveToRelative(-4.0f, 0.0f, -7.5f, 2.0f, -10.0f, 5.0f)
                    curveToRelative(-2.5f, -3.0f, -6.0f, -5.0f, -10.0f, -5.0f)
                    close()
                }
            }
            return _spa!!
        }
    private var _spa: ImageVector? = null

    val Insights: ImageVector
        get() {
            if (_insights != null) return _insights!!
            _insights = materialIcon(name = "Rounded.Insights") {
                materialPath {
                    moveTo(21.0f, 8.0f)
                    curveToRelative(-1.45f, 0.0f, -2.26f, 1.44f, -1.93f, 2.51f)
                    lineToRelative(-3.55f, 3.56f)
                    curveToRelative(-0.3f, -0.09f, -0.74f, -0.09f, -1.04f, 0.0f)
                    lineToRelative(-2.55f, -2.55f)
                    curveTo(12.27f, 10.45f, 11.46f, 9.0f, 10.0f, 9.0f)
                    curveToRelative(-1.45f, 0.0f, -2.27f, 1.44f, -1.93f, 2.52f)
                    lineToRelative(-4.56f, 4.55f)
                    curveTo(2.44f, 15.74f, 1.0f, 16.55f, 1.0f, 18.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    curveToRelative(1.45f, 0.0f, 2.26f, -1.44f, 1.93f, -2.51f)
                    lineToRelative(4.55f, -4.56f)
                    curveToRelative(0.3f, 0.09f, 0.74f, 0.09f, 1.04f, 0.0f)
                    lineToRelative(2.55f, 2.55f)
                    curveTo(12.73f, 16.55f, 13.54f, 18.0f, 15.0f, 18.0f)
                    curveToRelative(1.45f, 0.0f, 2.27f, -1.44f, 1.93f, -2.52f)
                    lineToRelative(3.56f, -3.55f)
                    curveTo(21.56f, 12.26f, 23.0f, 11.45f, 23.0f, 10.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                }
            }
            return _insights!!
        }
    private var _insights: ImageVector? = null

    val Lightbulb: ImageVector
        get() {
            if (_lightbulb != null) return _lightbulb!!
            _lightbulb = materialIcon(name = "Rounded.Lightbulb") {
                materialPath {
                    moveTo(9.0f, 21.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(4.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-1.0f)
                    horizontalLineTo(9.0f)
                    verticalLineToRelative(1.0f)
                    close()
                    moveTo(12.0f, 2.0f)
                    curveTo(8.14f, 2.0f, 5.0f, 5.14f, 5.0f, 9.0f)
                    curveToRelative(0.0f, 2.38f, 1.19f, 4.47f, 3.0f, 5.74f)
                    verticalLineTo(17.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(6.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-2.26f)
                    curveToRelative(1.81f, -1.27f, 3.0f, -3.36f, 3.0f, -5.74f)
                    curveToRelative(0.0f, -3.86f, -3.14f, -7.0f, -7.0f, -7.0f)
                    close()
                }
            }
            return _lightbulb!!
        }
    private var _lightbulb: ImageVector? = null

    val BugReport: ImageVector
        get() {
            if (_bugReport != null) return _bugReport!!
            _bugReport = materialIcon(name = "Rounded.BugReport") {
                materialPath {
                    moveTo(19.0f, 8.0f)
                    horizontalLineToRelative(-1.81f)
                    curveToRelative(-0.45f, -0.78f, -1.07f, -1.45f, -1.82f, -1.96f)
                    lineToRelative(0.93f, -0.93f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineToRelative(-1.47f, 1.47f)
                    curveTo(12.96f, 5.06f, 12.49f, 5.0f, 12.0f, 5.0f)
                    reflectiveCurveToRelative(-0.96f, 0.06f, -1.41f, 0.17f)
                    lineTo(9.11f, 3.7f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(0.92f, 0.93f)
                    curveTo(7.88f, 6.55f, 7.26f, 7.22f, 6.81f, 8.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(1.09f)
                    curveToRelative(-0.05f, 0.33f, -0.09f, 0.66f, -0.09f, 1.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(1.0f)
                    verticalLineToRelative(1.0f)
                    curveToRelative(0.0f, 0.34f, 0.04f, 0.67f, 0.09f, 1.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(1.81f)
                    curveToRelative(1.04f, 1.79f, 2.97f, 3.0f, 5.19f, 3.0f)
                    reflectiveCurveToRelative(4.15f, -1.21f, 5.19f, -3.0f)
                    horizontalLineTo(19.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-1.09f)
                    curveToRelative(0.05f, -0.33f, 0.09f, -0.66f, 0.09f, -1.0f)
                    verticalLineToRelative(-1.0f)
                    horizontalLineToRelative(1.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-1.0f)
                    verticalLineToRelative(-1.0f)
                    curveToRelative(0.0f, -0.34f, -0.04f, -0.67f, -0.09f, -1.0f)
                    horizontalLineTo(19.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    close()
                    moveTo(14.0f, 16.0f)
                    horizontalLineToRelative(-4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(4.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                    moveTo(14.0f, 12.0f)
                    horizontalLineToRelative(-4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(4.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                }
            }
            return _bugReport!!
        }
    private var _bugReport: ImageVector? = null

    val OpenInNew: ImageVector
        get() {
            if (_openInNew != null) return _openInNew!!
            _openInNew = materialIcon(name = "AutoMirrored.Rounded.OpenInNew", autoMirror = true) {
                materialPath {
                    moveTo(18.0f, 19.0f)
                    horizontalLineTo(6.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    verticalLineTo(6.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(5.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineToRelative(-6.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(5.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                    moveTo(14.0f, 4.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(2.59f)
                    lineToRelative(-9.13f, 9.13f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineTo(19.0f, 6.41f)
                    verticalLineTo(9.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineTo(4.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-5.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    close()
                }
            }
            return _openInNew!!
        }
    private var _openInNew: ImageVector? = null

    val ContentCopy: ImageVector
        get() {
            if (_contentCopy != null) return _contentCopy!!
            _contentCopy = materialIcon(name = "Rounded.ContentCopy") {
                materialPath {
                    moveTo(15.0f, 20.0f)
                    horizontalLineTo(5.0f)
                    verticalLineTo(7.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(13.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(10.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    close()
                    moveTo(20.0f, 16.0f)
                    verticalLineTo(4.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    horizontalLineTo(9.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(12.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(9.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    close()
                    moveTo(18.0f, 16.0f)
                    horizontalLineTo(9.0f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(9.0f)
                    verticalLineToRelative(12.0f)
                    close()
                }
            }
            return _contentCopy!!
        }
    private var _contentCopy: ImageVector? = null

    val DarkMode: ImageVector
        get() {
            if (_darkMode != null) return _darkMode!!
            _darkMode = materialIcon(name = "Rounded.DarkMode") {
                materialPath {
                    moveTo(11.01f, 3.05f)
                    curveTo(6.51f, 3.54f, 3.0f, 7.36f, 3.0f, 12.0f)
                    curveToRelative(0.0f, 4.97f, 4.03f, 9.0f, 9.0f, 9.0f)
                    curveToRelative(4.63f, 0.0f, 8.45f, -3.5f, 8.95f, -8.0f)
                    curveToRelative(0.09f, -0.79f, -0.78f, -1.42f, -1.54f, -0.95f)
                    curveToRelative(-0.84f, 0.54f, -1.84f, 0.85f, -2.91f, 0.85f)
                    curveToRelative(-2.98f, 0.0f, -5.4f, -2.42f, -5.4f, -5.4f)
                    curveToRelative(0.0f, -1.06f, 0.31f, -2.06f, 0.84f, -2.89f)
                    curveToRelative(0.45f, -0.67f, -0.04f, -1.63f, -0.93f, -1.56f)
                    close()
                }
            }
            return _darkMode!!
        }
    private var _darkMode: ImageVector? = null

    val NotificationsOff: ImageVector
        get() {
            if (_notificationsOff != null) return _notificationsOff!!
            _notificationsOff = materialIcon(name = "Rounded.NotificationsOff") {
                materialPath {
                    moveTo(12.0f, 22.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    horizontalLineToRelative(-4.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
                    close()
                    moveTo(18.0f, 11.0f)
                    curveToRelative(0.0f, -3.07f, -1.64f, -5.64f, -4.5f, -6.32f)
                    verticalLineTo(4.0f)
                    curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
                    reflectiveCurveToRelative(-1.5f, 0.67f, -1.5f, 1.5f)
                    verticalLineToRelative(0.68f)
                    curveToRelative(-0.24f, 0.06f, -0.47f, 0.15f, -0.69f, 0.23f)
                    lineToRelative(8.19f, 8.19f)
                    verticalLineTo(11.0f)
                    close()
                    moveTo(5.41f, 3.35f)
                    lineTo(4.0f, 4.76f)
                    lineToRelative(2.81f, 2.81f)
                    curveTo(6.29f, 8.57f, 6.0f, 9.74f, 6.0f, 11.0f)
                    verticalLineToRelative(5.0f)
                    lineToRelative(-1.29f, 1.29f)
                    curveToRelative(-0.63f, 0.63f, -0.19f, 1.71f, 0.7f, 1.71f)
                    horizontalLineToRelative(11.73f)
                    lineToRelative(2.1f, 2.1f)
                    lineToRelative(1.41f, -1.41f)
                    lineTo(5.41f, 3.35f)
                    close()
                }
            }
            return _notificationsOff!!
        }
    private var _notificationsOff: ImageVector? = null
}

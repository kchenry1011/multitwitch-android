package com.multitwitch.android.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object AppIcons {
    private fun icon(name: String, pathData: androidx.compose.ui.graphics.vector.ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(pathData).build()
    }

    val VolumeUp: ImageVector by lazy {
        icon("VolumeUp") {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 9f)
                verticalLineTo(15f)
                horizontalLineTo(7f)
                lineTo(12f, 20f)
                verticalLineTo(4f)
                lineTo(7f, 9f)
                horizontalLineTo(3f)
                close()
                moveTo(16.5f, 12f)
                curveTo(16.5f, 10.23f, 15.48f, 8.71f, 14f, 7.97f)
                verticalLineTo(16.02f)
                curveTo(15.48f, 15.29f, 16.5f, 13.77f, 16.5f, 12f)
                close()
                moveTo(14f, 3.23f)
                verticalLineTo(5.29f)
                curveTo(16.89f, 6.15f, 19f, 8.83f, 19f, 12f)
                curveTo(19f, 15.17f, 16.89f, 17.85f, 14f, 18.71f)
                verticalLineTo(20.77f)
                curveTo(18.01f, 19.86f, 21f, 16.28f, 21f, 12f)
                curveTo(21f, 7.72f, 18.01f, 4.14f, 14f, 3.23f)
                close()
            }
        }
    }

    val VolumeOff: ImageVector by lazy {
        icon("VolumeOff") {
            path(fill = SolidColor(Color.White)) {
                moveTo(16.5f, 12f)
                curveTo(16.5f, 10.23f, 15.48f, 8.71f, 14f, 7.97f)
                verticalLineTo(10.18f)
                lineTo(16.45f, 12.63f)
                curveTo(16.48f, 12.43f, 16.5f, 12.22f, 16.5f, 12f)
                close()
                moveTo(19f, 12f)
                curveTo(19f, 12.94f, 18.8f, 13.82f, 18.46f, 14.64f)
                lineTo(19.97f, 16.15f)
                curveTo(20.63f, 14.91f, 21f, 13.5f, 21f, 12f)
                curveTo(21f, 7.72f, 18.01f, 4.14f, 14f, 3.23f)
                verticalLineTo(5.29f)
                curveTo(16.89f, 6.15f, 19f, 8.83f, 19f, 12f)
                close()
                moveTo(4.27f, 3f)
                lineTo(3f, 4.27f)
                lineTo(7.73f, 9f)
                horizontalLineTo(3f)
                verticalLineTo(15f)
                horizontalLineTo(7f)
                lineTo(12f, 20f)
                verticalLineTo(13.27f)
                lineTo(16.25f, 17.53f)
                curveTo(15.58f, 18.04f, 14.83f, 18.46f, 14f, 18.7f)
                verticalLineTo(20.77f)
                curveTo(15.38f, 20.45f, 16.63f, 19.82f, 17.68f, 18.96f)
                lineTo(19.73f, 21f)
                lineTo(21f, 19.73f)
                lineTo(12f, 10.73f)
                lineTo(4.27f, 3f)
                close()
                moveTo(12f, 4f)
                lineTo(9.91f, 6.09f)
                lineTo(12f, 8.18f)
                verticalLineTo(4f)
                close()
            }
        }
    }

    val Headphones: ImageVector by lazy {
        icon("Headphones") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 3f)
                curveTo(7.03f, 3f, 3f, 7.03f, 3f, 12f)
                verticalLineTo(19f)
                curveTo(3f, 20.1f, 3.9f, 21f, 5f, 21f)
                horizontalLineTo(9f)
                verticalLineTo(13f)
                horizontalLineTo(5f)
                verticalLineTo(12f)
                curveTo(5f, 8.13f, 8.13f, 5f, 12f, 5f)
                curveTo(15.87f, 5f, 19f, 8.13f, 19f, 12f)
                verticalLineTo(13f)
                horizontalLineTo(15f)
                verticalLineTo(21f)
                horizontalLineTo(19f)
                curveTo(20.1f, 21f, 21f, 20.1f, 21f, 19f)
                verticalLineTo(12f)
                curveTo(21f, 7.03f, 16.97f, 3f, 12f, 3f)
                close()
            }
        }
    }

    val Chat: ImageVector by lazy {
        icon("Chat") {
            path(fill = SolidColor(Color.White)) {
                moveTo(20f, 2f)
                horizontalLineTo(4f)
                curveTo(2.9f, 2f, 2f, 2.9f, 2f, 4f)
                verticalLineTo(22f)
                lineTo(6f, 18f)
                horizontalLineTo(20f)
                curveTo(21.1f, 18f, 22f, 17.1f, 22f, 16f)
                verticalLineTo(4f)
                curveTo(22f, 2.9f, 21.1f, 2f, 20f, 2f)
                close()
                moveTo(20f, 16f)
                horizontalLineTo(5.17f)
                lineTo(4f, 17.17f)
                verticalLineTo(4f)
                horizontalLineTo(20f)
                verticalLineTo(16f)
                close()
            }
        }
    }

    val Add: ImageVector by lazy {
        icon("Add") {
            path(fill = SolidColor(Color.White)) {
                moveTo(19f, 13f)
                horizontalLineTo(13f)
                verticalLineTo(19f)
                horizontalLineTo(11f)
                verticalLineTo(13f)
                horizontalLineTo(5f)
                verticalLineTo(11f)
                horizontalLineTo(11f)
                verticalLineTo(5f)
                horizontalLineTo(13f)
                verticalLineTo(11f)
                horizontalLineTo(19f)
                verticalLineTo(13f)
                close()
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            path(fill = SolidColor(Color.White)) {
                moveTo(19f, 6.41f)
                lineTo(17.59f, 5f)
                lineTo(12f, 10.59f)
                lineTo(6.41f, 5f)
                lineTo(5f, 6.41f)
                lineTo(10.59f, 12f)
                lineTo(5f, 17.59f)
                lineTo(6.41f, 19f)
                lineTo(12f, 13.41f)
                lineTo(17.59f, 19f)
                lineTo(19f, 17.59f)
                lineTo(13.41f, 12f)
                close()
            }
        }
    }

    val Fullscreen: ImageVector by lazy {
        icon("Fullscreen") {
            path(fill = SolidColor(Color.White)) {
                moveTo(7f, 14f)
                horizontalLineTo(5f)
                verticalLineTo(19f)
                horizontalLineTo(10f)
                verticalLineTo(17f)
                horizontalLineTo(7f)
                verticalLineTo(14f)
                close()
                moveTo(5f, 10f)
                horizontalLineTo(7f)
                verticalLineTo(7f)
                horizontalLineTo(10f)
                verticalLineTo(5f)
                horizontalLineTo(5f)
                verticalLineTo(10f)
                close()
                moveTo(17f, 17f)
                horizontalLineTo(14f)
                verticalLineTo(19f)
                horizontalLineTo(19f)
                verticalLineTo(14f)
                horizontalLineTo(17f)
                verticalLineTo(17f)
                close()
                moveTo(14f, 5f)
                verticalLineTo(7f)
                horizontalLineTo(17f)
                verticalLineTo(10f)
                horizontalLineTo(19f)
                verticalLineTo(5f)
                horizontalLineTo(14f)
                close()
            }
        }
    }

    val FullscreenExit: ImageVector by lazy {
        icon("FullscreenExit") {
            path(fill = SolidColor(Color.White)) {
                moveTo(5f, 16f)
                horizontalLineTo(8f)
                verticalLineTo(19f)
                horizontalLineTo(10f)
                verticalLineTo(14f)
                horizontalLineTo(5f)
                verticalLineTo(16f)
                close()
                moveTo(8f, 8f)
                horizontalLineTo(5f)
                verticalLineTo(10f)
                horizontalLineTo(10f)
                verticalLineTo(5f)
                horizontalLineTo(8f)
                verticalLineTo(8f)
                close()
                moveTo(14f, 19f)
                horizontalLineTo(16f)
                verticalLineTo(16f)
                horizontalLineTo(19f)
                verticalLineTo(14f)
                horizontalLineTo(14f)
                verticalLineTo(19f)
                close()
                moveTo(16f, 8f)
                verticalLineTo(5f)
                horizontalLineTo(14f)
                verticalLineTo(10f)
                horizontalLineTo(19f)
                verticalLineTo(8f)
                horizontalLineTo(16f)
                close()
            }
        }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            path(fill = SolidColor(Color.White)) {
                moveTo(17.65f, 6.35f)
                curveTo(16.2f, 4.9f, 14.21f, 4f, 12f, 4f)
                curveTo(7.58f, 4f, 4.01f, 7.58f, 4.01f, 12f)
                curveTo(4.01f, 16.42f, 7.58f, 20f, 12f, 20f)
                curveTo(15.73f, 20f, 18.84f, 17.45f, 19.73f, 14f)
                horizontalLineTo(17.65f)
                curveTo(16.83f, 16.33f, 14.61f, 18f, 12f, 18f)
                curveTo(8.69f, 18f, 6f, 15.31f, 6f, 12f)
                curveTo(6f, 8.69f, 8.69f, 6f, 12f, 6f)
                curveTo(13.66f, 6f, 15.14f, 6.69f, 16.22f, 7.78f)
                lineTo(13f, 11f)
                horizontalLineTo(20f)
                verticalLineTo(4f)
                lineTo(17.65f, 6.35f)
                close()
            }
        }
    }

    val GridView: ImageVector by lazy {
        icon("GridView") {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 3f)
                verticalLineTo(11f)
                horizontalLineTo(11f)
                verticalLineTo(3f)
                horizontalLineTo(3f)
                close()
                moveTo(9f, 9f)
                horizontalLineTo(5f)
                verticalLineTo(5f)
                horizontalLineTo(9f)
                verticalLineTo(9f)
                close()
                moveTo(3f, 13f)
                verticalLineTo(21f)
                horizontalLineTo(11f)
                verticalLineTo(13f)
                horizontalLineTo(3f)
                close()
                moveTo(9f, 19f)
                horizontalLineTo(5f)
                verticalLineTo(15f)
                horizontalLineTo(9f)
                verticalLineTo(19f)
                close()
                moveTo(13f, 3f)
                verticalLineTo(11f)
                horizontalLineTo(21f)
                verticalLineTo(3f)
                horizontalLineTo(13f)
                close()
                moveTo(19f, 9f)
                horizontalLineTo(15f)
                verticalLineTo(5f)
                horizontalLineTo(19f)
                verticalLineTo(9f)
                close()
                moveTo(13f, 13f)
                verticalLineTo(21f)
                horizontalLineTo(21f)
                verticalLineTo(13f)
                horizontalLineTo(13f)
                close()
                moveTo(19f, 19f)
                horizontalLineTo(15f)
                verticalLineTo(15f)
                horizontalLineTo(19f)
                verticalLineTo(19f)
                close()
            }
        }
    }

    val PictureInPicture: ImageVector by lazy {
        icon("PictureInPicture") {
            path(fill = SolidColor(Color.White)) {
                moveTo(19f, 11f)
                horizontalLineTo(11f)
                verticalLineTo(17f)
                horizontalLineTo(19f)
                verticalLineTo(11f)
                close()
                moveTo(23f, 19f)
                verticalLineTo(4.98f)
                curveTo(23f, 3.88f, 22.1f, 3f, 21f, 3f)
                horizontalLineTo(3f)
                curveTo(1.9f, 3f, 1f, 3.88f, 1f, 4.98f)
                verticalLineTo(19f)
                curveTo(1f, 20.1f, 1.9f, 21f, 3f, 21f)
                horizontalLineTo(21f)
                curveTo(22.1f, 21f, 23f, 20.1f, 23f, 19f)
                close()
                moveTo(21f, 19.02f)
                horizontalLineTo(3f)
                verticalLineTo(4.97f)
                horizontalLineTo(21f)
                verticalLineTo(19.02f)
                close()
            }
        }
    }

    val Person: ImageVector by lazy {
        icon("Person") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 12f)
                curveTo(14.21f, 12f, 16f, 10.21f, 16f, 8f)
                curveTo(16f, 5.79f, 14.21f, 4f, 12f, 4f)
                curveTo(9.79f, 4f, 8f, 5.79f, 8f, 8f)
                curveTo(8f, 10.21f, 9.79f, 12f, 12f, 12f)
                close()
                moveTo(12f, 14f)
                curveTo(9.33f, 14f, 4f, 15.34f, 4f, 18f)
                verticalLineTo(20f)
                horizontalLineTo(20f)
                verticalLineTo(18f)
                curveTo(20f, 15.34f, 14.67f, 14f, 12f, 14f)
                close()
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        icon("ChevronLeft") {
            path(fill = SolidColor(Color.White)) {
                moveTo(15.41f, 7.41f)
                lineTo(14f, 6f)
                lineTo(8f, 12f)
                lineTo(14f, 18f)
                lineTo(15.41f, 16.59f)
                lineTo(10.83f, 12f)
                close()
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") {
            path(fill = SolidColor(Color.White)) {
                moveTo(10f, 6f)
                lineTo(8.59f, 7.41f)
                lineTo(13.17f, 12f)
                lineTo(8.59f, 16.59f)
                lineTo(10f, 18f)
                lineTo(16f, 12f)
                close()
            }
        }
    }

    val ViewCarousel: ImageVector by lazy {
        icon("ViewCarousel") {
            path(fill = SolidColor(Color.White)) {
                moveTo(2f, 7f)
                horizontalLineTo(6f)
                verticalLineTo(17f)
                horizontalLineTo(2f)
                close()
                moveTo(7f, 4f)
                horizontalLineTo(17f)
                verticalLineTo(20f)
                horizontalLineTo(7f)
                close()
                moveTo(18f, 7f)
                horizontalLineTo(22f)
                verticalLineTo(17f)
                horizontalLineTo(18f)
                close()
            }
        }
    }

    val Layers: ImageVector by lazy {
        icon("Layers") {
            path(fill = SolidColor(Color.White)) {
                moveTo(11.99f, 18.54f)
                lineTo(4.62f, 12.81f)
                lineTo(3f, 14.07f)
                lineTo(12f, 21.07f)
                lineTo(21f, 14.07f)
                lineTo(19.37f, 12.8f)
                lineTo(11.99f, 18.54f)
                close()
                moveTo(12f, 16f)
                lineTo(19.36f, 10.27f)
                lineTo(21f, 9f)
                lineTo(12f, 2f)
                lineTo(3f, 9f)
                lineTo(4.63f, 10.27f)
                lineTo(12f, 16f)
                close()
            }
        }
    }

    val Opacity: ImageVector by lazy {
        icon("Opacity") {
            path(fill = SolidColor(Color.White)) {
                moveTo(17.66f, 8f)
                lineTo(12f, 2.35f)
                lineTo(6.34f, 8f)
                curveTo(4.78f, 9.56f, 4f, 11.64f, 4f, 13.64f)
                curveTo(4f, 15.64f, 4.78f, 17.75f, 6.34f, 19.31f)
                curveTo(7.9f, 20.87f, 9.95f, 21.66f, 12f, 21.66f)
                curveTo(14.05f, 21.66f, 16.1f, 20.87f, 17.66f, 19.31f)
                curveTo(19.22f, 17.75f, 20f, 15.64f, 20f, 13.64f)
                curveTo(20f, 11.64f, 19.22f, 9.56f, 17.66f, 8f)
                close()
                moveTo(6f, 14f)
                curveTo(6.01f, 12f, 6.62f, 10.73f, 7.76f, 9.6f)
                lineTo(12f, 5.27f)
                lineTo(16.24f, 9.65f)
                curveTo(17.38f, 10.77f, 17.99f, 12f, 18f, 14f)
                horizontalLineTo(6f)
                close()
            }
        }
    }

    val SwapHoriz: ImageVector by lazy {
        icon("SwapHoriz") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6.99f, 11f)
                lineTo(3f, 15f)
                lineTo(6.99f, 19f)
                verticalLineTo(16f)
                horizontalLineTo(14f)
                verticalLineTo(14f)
                horizontalLineTo(6.99f)
                verticalLineTo(11f)
                close()
                moveTo(21f, 9f)
                lineTo(17.01f, 5f)
                verticalLineTo(8f)
                horizontalLineTo(10f)
                verticalLineTo(10f)
                horizontalLineTo(17.01f)
                verticalLineTo(13f)
                lineTo(21f, 9f)
                close()
            }
        }
    }

    val Cast: ImageVector by lazy {
        icon("Cast") {
            path(fill = SolidColor(Color.White)) {
                moveTo(21f, 3f)
                horizontalLineTo(3f)
                curveTo(1.9f, 3f, 1f, 3.9f, 1f, 5f)
                verticalLineTo(8f)
                horizontalLineTo(3f)
                verticalLineTo(5f)
                horizontalLineTo(21f)
                verticalLineTo(19f)
                horizontalLineTo(14f)
                verticalLineTo(21f)
                horizontalLineTo(21f)
                curveTo(22.1f, 21f, 23f, 20.1f, 23f, 19f)
                verticalLineTo(5f)
                curveTo(23f, 3.9f, 22.1f, 3f, 21f, 3f)
                close()
                moveTo(1f, 18f)
                verticalLineTo(21f)
                horizontalLineTo(4f)
                curveTo(4f, 19.34f, 2.66f, 18f, 1f, 18f)
                close()
                moveTo(1f, 14f)
                verticalLineTo(16f)
                curveTo(3.76f, 16f, 6f, 18.24f, 6f, 21f)
                horizontalLineTo(8f)
                curveTo(8f, 17.13f, 4.87f, 14f, 1f, 14f)
                close()
                moveTo(1f, 10f)
                verticalLineTo(12f)
                curveTo(5.97f, 12f, 10f, 16.03f, 10f, 21f)
                horizontalLineTo(12f)
                curveTo(12f, 14.92f, 7.07f, 10f, 1f, 10f)
                close()
            }
        }
    }

    val Tune: ImageVector by lazy {
        icon("Tune") {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 17f)
                verticalLineTo(19f)
                horizontalLineTo(9f)
                verticalLineTo(17f)
                horizontalLineTo(3f)
                close()
                moveTo(3f, 5f)
                verticalLineTo(7f)
                horizontalLineTo(13f)
                verticalLineTo(5f)
                horizontalLineTo(3f)
                close()
                moveTo(13f, 21f)
                verticalLineTo(19f)
                horizontalLineTo(21f)
                verticalLineTo(17f)
                horizontalLineTo(13f)
                verticalLineTo(15f)
                horizontalLineTo(11f)
                verticalLineTo(21f)
                horizontalLineTo(13f)
                close()
                moveTo(7f, 9f)
                verticalLineTo(11f)
                horizontalLineTo(3f)
                verticalLineTo(13f)
                horizontalLineTo(7f)
                verticalLineTo(15f)
                horizontalLineTo(9f)
                verticalLineTo(9f)
                horizontalLineTo(7f)
                close()
                moveTo(21f, 13f)
                verticalLineTo(11f)
                horizontalLineTo(11f)
                verticalLineTo(13f)
                horizontalLineTo(21f)
                close()
                moveTo(15f, 9f)
                horizontalLineTo(17f)
                verticalLineTo(7f)
                horizontalLineTo(21f)
                verticalLineTo(5f)
                horizontalLineTo(17f)
                verticalLineTo(3f)
                horizontalLineTo(15f)
                verticalLineTo(9f)
                close()
            }
        }
    }

    val Tv: ImageVector by lazy {
        icon("Tv") {
            path(fill = SolidColor(Color.White)) {
                moveTo(21f, 3f)
                horizontalLineTo(3f)
                curveTo(1.9f, 3f, 1f, 3.9f, 1f, 5f)
                verticalLineTo(17f)
                curveTo(1f, 18.1f, 1.9f, 19f, 3f, 19f)
                horizontalLineTo(8f)
                verticalLineTo(21f)
                horizontalLineTo(16f)
                verticalLineTo(19f)
                horizontalLineTo(21f)
                curveTo(22.1f, 19f, 22.99f, 18.1f, 22.99f, 17f)
                lineTo(23f, 5f)
                curveTo(23f, 3.9f, 22.1f, 3f, 21f, 3f)
                close()
                moveTo(21f, 17f)
                horizontalLineTo(3f)
                verticalLineTo(5f)
                horizontalLineTo(21f)
                verticalLineTo(17f)
                close()
            }
        }
    }

    val Star: ImageVector by lazy {
        icon("Star") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 17.27f)
                lineTo(18.18f, 21f)
                lineTo(16.54f, 13.97f)
                lineTo(22f, 9.24f)
                lineTo(14.81f, 8.63f)
                lineTo(12f, 2f)
                lineTo(9.19f, 8.63f)
                lineTo(2f, 9.24f)
                lineTo(7.46f, 13.97f)
                lineTo(5.82f, 21f)
                close()
            }
        }
    }

    val StarOutline: ImageVector by lazy {
        icon("StarOutline") {
            path(fill = SolidColor(Color.White)) {
                moveTo(22f, 9.24f)
                lineTo(14.81f, 8.62f)
                lineTo(12f, 2f)
                lineTo(9.19f, 8.63f)
                lineTo(2f, 9.24f)
                lineTo(7.46f, 13.97f)
                lineTo(5.82f, 21f)
                lineTo(12f, 17.27f)
                lineTo(18.18f, 21f)
                lineTo(16.55f, 13.97f)
                lineTo(22f, 9.24f)
                close()
                moveTo(12f, 15.4f)
                lineTo(8.24f, 17.67f)
                lineTo(9.24f, 13.39f)
                lineTo(5.92f, 10.51f)
                lineTo(10.3f, 10.13f)
                lineTo(12f, 6.1f)
                lineTo(13.71f, 10.14f)
                lineTo(18.09f, 10.52f)
                lineTo(14.77f, 13.4f)
                lineTo(15.77f, 17.68f)
                lineTo(12f, 15.4f)
                close()
            }
        }
    }
}

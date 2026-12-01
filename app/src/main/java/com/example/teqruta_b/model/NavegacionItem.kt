package com.example.teqruta_b.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

val IconoInicio: ImageVector = ImageVector.Builder(
    name = "InicioIcon",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(fill = SolidColor(Color.Black)) {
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
}.build()

val IconoViaje: ImageVector = ImageVector.Builder(
    name = "ViajeIcon",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(12f, 2f)
        lineTo(4f, 18f)
        lineTo(12f, 15f)
        lineTo(20f, 18f)
        lineTo(12f, 2f)
        close()
    }
}.build()

val IconoHistorial: ImageVector = ImageVector.Builder(
    name = "HistorialIcon",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(3f, 13f)
        horizontalLineTo(5f)
        verticalLineTo(11f)
        horizontalLineTo(3f)
        verticalLineTo(13f)
        close()
        moveTo(3f, 17f)
        horizontalLineTo(5f)
        verticalLineTo(15f)
        horizontalLineTo(3f)
        verticalLineTo(17f)
        close()
        moveTo(3f, 9f)
        horizontalLineTo(5f)
        verticalLineTo(7f)
        horizontalLineTo(3f)
        verticalLineTo(9f)
        close()
        moveTo(7f, 13f)
        horizontalLineTo(21f)
        verticalLineTo(11f)
        horizontalLineTo(7f)
        verticalLineTo(13f)
        close()
        moveTo(7f, 17f)
        horizontalLineTo(21f)
        verticalLineTo(15f)
        horizontalLineTo(7f)
        verticalLineTo(17f)
        close()
        moveTo(7f, 7f)
        verticalLineTo(9f)
        horizontalLineTo(21f)
        verticalLineTo(7f)
        horizontalLineTo(7f)
        close()
    }
}.build()

val IconoVolver: ImageVector = ImageVector.Builder(
    name = "VolverIcon",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(20f, 11f)
        horizontalLineTo(7.83f)
        lineTo(13.42f, 5.41f)
        lineTo(12f, 4f)
        lineTo(4f, 12f)
        lineTo(12f, 20f)
        lineTo(13.41f, 18.59f)
        lineTo(7.83f, 13f)
        horizontalLineTo(20f)
        verticalLineTo(11f)
        close()
    }
}.build()

sealed class NavegacionItem(
    val ruta: String,
    val titulo: String,
    val icono: ImageVector
) {
    object Inicio : NavegacionItem("inicio", "Inicio", IconoInicio)
    object Viaje : NavegacionItem("viaje", "Viaje", IconoViaje)
    object Historial : NavegacionItem("historial", "Historial", IconoHistorial)
}

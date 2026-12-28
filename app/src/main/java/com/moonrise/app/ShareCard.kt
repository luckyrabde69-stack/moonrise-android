package com.moonrise.app

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt

// Makes a picture of the day's moon and opens the phone's share list.
fun shareMoonCard(context: Context, date: LocalDate, moonrise: String, moonset: String, place: String) {
    val phase = calculateMoonPhase(date)
    val card = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(card)
    canvas.drawColor(Color.BLACK)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    val cream = AppTheme.text.toArgb()

    fun line(text: String, y: Float, size: Float, color: Int) {
        paint.textSize = size
        paint.color = color
        canvas.drawText(text, 540f, y, paint)
    }

    line("MOONRISE", 130f, 56f, cream)
    line("${shortDate(date)} ${date.year}", 195f, 36f, Color.GRAY)
    canvas.drawBitmap(moonBitmap(phase.fraction, 560), 260f, 260f, null)
    line(phaseName(phase.name), 940f, 66f, cream)
    line(
        "${(phase.illumination * 100).roundToInt()}% " + tr("illuminated", "प्रकाशित"),
        1005f, 38f, Color.GRAY
    )
    val use24 = uses24Hour(context)
    line("↑ ${showTime(moonrise, use24)}     ↓ ${showTime(moonset, use24)}", 1130f, 56f, cream)
    line(placeName(place), 1230f, 36f, Color.GRAY)

    val folder = File(context.cacheDir, "share").apply { mkdirs() }
    val file = File(folder, "moonrise.png")
    file.outputStream().use { card.compress(Bitmap.CompressFormat.PNG, 100, it) }

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("moon", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null))
}

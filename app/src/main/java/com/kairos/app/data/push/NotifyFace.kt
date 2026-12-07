package com.kairos.app.data.push

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import androidx.core.graphics.drawable.toBitmap
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.kairos.app.data.remote.ApiClient
import com.kairos.app.data.remote.dto.PersonDto

/**
 * The round picture on a notification about someone (0.631): their photo with
 * the same crop as everywhere else, their companion, or their emoji / initials
 * on their color.
 */
internal object NotifyFace {
    private const val SIZE = 192

    suspend fun of(context: Context, p: PersonDto): Bitmap? {
        val container = (context.applicationContext as? com.kairos.app.KairosApp)?.container ?: return initials(p)
        val base = container.sessionRepository.baseUrlRaw
        val companion = p.avatarCompanion?.image
        val url = companion ?: p.avatarUrl
        if (url != null && base != null) {
            val req = ImageRequest.Builder(context)
                .data(ApiClient.resolveUrl(base, url))
                .allowHardware(false)
                .size(512)
                .build()
            val d = (container.imageLoader.execute(req) as? SuccessResult)?.drawable
            if (d != null) {
                val src = (d as? BitmapDrawable)?.bitmap ?: d.toBitmap()
                return if (companion != null) whole(src, tintOf(p)) else photo(src, p.avatarPosition)
            }
        }
        return initials(p)
    }

    private fun circle(): Path = Path().apply { addCircle(SIZE / 2f, SIZE / 2f, SIZE / 2f, Path.Direction.CW) }

    /** The web's "tx ty scale" crop: shift by % of the circle, zoom about its centre. */
    private fun photo(src: Bitmap, position: String?): Bitmap {
        val m = Regex("^(-?\\d+(?:\\.\\d+)?) (-?\\d+(?:\\.\\d+)?) (\\d+(?:\\.\\d+)?)$").find(position ?: "")
        val tx = m?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
        val ty = m?.groupValues?.get(2)?.toFloatOrNull() ?: 0f
        val zoom = m?.groupValues?.get(3)?.toFloatOrNull() ?: 1f
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.clipPath(circle())
        val fit = SIZE.toFloat() / minOf(src.width, src.height)
        c.translate(SIZE / 2f + tx / 100f * SIZE, SIZE / 2f + ty / 100f * SIZE)
        c.scale(fit * zoom, fit * zoom)
        c.drawBitmap(src, -src.width / 2f, -src.height / 2f, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** A companion, drawn whole on a light disc of the person's color. */
    private fun whole(src: Bitmap, tint: Int): Bitmap {
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.clipPath(circle())
        c.drawColor(Color.argb(40, Color.red(tint), Color.green(tint), Color.blue(tint)))
        val s = SIZE * 0.8f / maxOf(src.width, src.height)
        c.translate(SIZE / 2f, SIZE / 2f)
        c.scale(s, s)
        c.drawBitmap(src, -src.width / 2f, -src.height / 2f, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun initials(p: PersonDto): Bitmap {
        val tint = tintOf(p)
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawCircle(SIZE / 2f, SIZE / 2f, SIZE / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint })
        val label = p.avatarIcon ?: p.name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = if (p.avatarIcon != null) SIZE * 0.5f else SIZE * 0.4f
            isFakeBoldText = p.avatarIcon == null
        }
        val y = SIZE / 2f - (paint.descent() + paint.ascent()) / 2f
        c.drawText(label, SIZE / 2f, y, paint)
        return out
    }

    private fun tintOf(p: PersonDto): Int =
        runCatching { Color.parseColor(p.color?.takeIf { it.startsWith("#") } ?: "#64748B") }.getOrDefault(Color.parseColor("#64748B"))
}

package io.github.yuuarr.flowcast.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImagePrepTest {
    @Test fun image_downscaled_to_1600() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val file = File(context.cacheDir, "big.jpg")
        file.outputStream().use { Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }

        val jpeg = ImagePrep.toJpeg(context, Uri.fromFile(file))
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, opts)
        assertEquals(1600, maxOf(opts.outWidth, opts.outHeight))
        assertEquals(1200, minOf(opts.outWidth, opts.outHeight))

        assertEquals(800 to 600, ImagePrep.targetSize(800, 600, 1600))
        assertEquals(1200 to 1600, ImagePrep.targetSize(3000, 4000, 1600))
    }
}

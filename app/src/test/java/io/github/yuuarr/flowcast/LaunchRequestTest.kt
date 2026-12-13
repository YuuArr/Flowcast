package io.github.yuuarr.flowcast

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LaunchRequestTest {
    @Test
    fun widget_and_notification_actions_pick_a_screen() {
        assertEquals(LaunchRequest("entry"), LaunchRequest.from(Intent(LaunchRequest.ACTION_QUICK_ADD)))
        assertEquals(LaunchRequest("tx/new?type=EXPENSE"), LaunchRequest.from(Intent(LaunchRequest.ACTION_NEW_EXPENSE)))
        assertEquals(LaunchRequest("plan"), LaunchRequest.from(Intent(LaunchRequest.ACTION_OPEN_PLAN)))
        assertNull(LaunchRequest.from(Intent(Intent.ACTION_MAIN)))
        assertNull(LaunchRequest.from(null))
    }

    @Test
    fun shared_image_or_text_opens_quick_add() {
        val uri = Uri.parse("content://media/external/images/1")
        val image = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri)
        assertEquals(LaunchRequest("entry", image = uri), LaunchRequest.from(image))

        val text = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "  kopi 18rb pakai dana ")
        assertEquals(LaunchRequest("entry", text = "kopi 18rb pakai dana"), LaunchRequest.from(text))

        val long = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "a".repeat(5_000))
        assertEquals(LaunchRequest.MAX_SHARED_TEXT, LaunchRequest.from(long)!!.text!!.length)

        assertNull(LaunchRequest.from(Intent(Intent.ACTION_SEND).setType("image/png")))
    }
}

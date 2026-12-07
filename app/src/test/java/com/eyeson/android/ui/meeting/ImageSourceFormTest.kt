package com.eyeson.android.ui.meeting

import com.eyeson.sdk.model.local.api.ImageSource
import com.eyeson.sdk.model.local.api.LayoutFitting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageSourceFormTest {

    private val dashboard = ImageSource(
        imageSourceId = "dashboard",
        name = "Dashboard",
        url = "https://example.com/dashboard.png",
        contentType = "image/png",
        objectFit = LayoutFitting.CONTAIN,
        refreshIntervalSeconds = 30
    )
    private val imageSources = listOf(dashboard)

    @Test
    fun `an ID that is already taken updates`() {
        assertTrue(ImageSourceForm(imageSourceId = " dashboard ").updates(imageSources))
        assertFalse(ImageSourceForm(imageSourceId = "logo").updates(imageSources))
        assertFalse(ImageSourceForm(imageSourceId = "").updates(imageSources))
    }

    @Test
    fun `adding after editing gets a new ID and no name`() {
        val form = ImageSourceForm().editing(dashboard).adding(fromFile = true, imageSources)

        assertTrue(form.fromFile)
        assertNotEquals("dashboard", form.imageSourceId)
        assertTrue(form.imageSourceId.isNotBlank())
        assertEquals("", form.name)
        assertFalse(form.updates(imageSources))
    }

    @Test
    fun `adding keeps an ID and a name that are not taken`() {
        val form = ImageSourceForm(fromFile = true, imageSourceId = "logo", name = "Logo")
            .adding(fromFile = false, imageSources)

        assertFalse(form.fromFile)
        assertEquals("logo", form.imageSourceId)
        assertEquals("Logo", form.name)
    }
}

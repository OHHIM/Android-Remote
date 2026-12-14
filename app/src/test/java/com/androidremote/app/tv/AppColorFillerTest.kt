package com.androidremote.app.tv

import com.androidremote.app.data.AppShortcut
import com.androidremote.app.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppColorFillerTest {
    private val purple = AppColors(0xFF785AF4.toInt(), 0xFFFFFFFF.toInt())

    private class Harness(start: Settings, private val answers: Map<String, IconLookup>) {
        // Unconfined: the fake source answers at once, so everything has run when calls return.
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val settings = MutableStateFlow(start)
        val asked = mutableListOf<String>()
        val filler = AppColorFiller(scope, settings, { pkg -> asked += pkg; answers.getValue(pkg) }) { transform ->
            settings.update(transform)
        }
    }

    @Test
    fun `chosen app gets its icon colours without Settings being open`() {
        val h = Harness(Settings(leftApp = AppShortcut("com.stremio.one", "Stremio")), mapOf("com.stremio.one" to IconLookup.Found(purple)))
        assertEquals(purple.background, h.settings.value.leftApp?.background)
        assertEquals(purple.text, h.settings.value.leftApp?.text)
        assertEquals(emptyMap<String, ColorStatus>(), h.filler.status.value)
        h.scope.cancel()
    }

    @Test
    fun `app picked later is looked up too, and each app only once`() {
        val h = Harness(Settings(), mapOf("com.stremio.one" to IconLookup.Found(purple)))
        h.settings.update { it.copy(leftApp = AppShortcut("com.stremio.one", "Stremio")) }
        assertEquals(purple.background, h.settings.value.leftApp?.background)
        // Back to "From icon": the remembered colours come back without another download.
        h.settings.update { it.copy(leftApp = it.leftApp?.copy(background = null, text = null)) }
        assertEquals(purple.background, h.settings.value.leftApp?.background)
        assertEquals(listOf("com.stremio.one"), h.asked)
        h.scope.cancel()
    }

    @Test
    fun `sideloaded app keeps default colours and says why`() {
        val h = Harness(Settings(rightApp = AppShortcut("my.sideloaded", "Mine")), mapOf("my.sideloaded" to IconLookup.NotOnStore))
        assertNull(h.settings.value.rightApp?.background)
        assertEquals(ColorStatus.NotOnStore, h.filler.status.value["my.sideloaded"])
        h.scope.cancel()
    }

    @Test
    fun `failed lookup is retried only when asked`() {
        val answers = mutableMapOf<String, IconLookup>("a.b" to IconLookup.Failed("offline"))
        val h = Harness(Settings(leftApp = AppShortcut("a.b", "B")), answers)
        assertEquals(ColorStatus.Failed, h.filler.status.value["a.b"])
        h.settings.update { it.copy(rightApp = AppShortcut("a.b", "B")) } // settings change: no retry storm
        assertEquals(1, h.asked.size)
        answers["a.b"] = IconLookup.Found(purple)
        h.filler.retry("a.b")
        assertEquals(purple.background, h.settings.value.leftApp?.background)
        assertEquals(purple.background, h.settings.value.rightApp?.background)
        h.scope.cancel()
    }

    @Test
    fun `colours never overwrite a choice or a different app`() {
        val chosen = AppShortcut("com.stremio.one", "Stremio", background = 0xFF112233.toInt())
        val start = Settings(leftApp = chosen, rightApp = AppShortcut("other.app", "Other"))
        val after = start.withIconColors("com.stremio.one", purple)
        assertEquals(start, after)
        val keepText = Settings(leftApp = AppShortcut("com.stremio.one", "S", text = 0xFF000000.toInt()))
            .withIconColors("com.stremio.one", purple)
        assertEquals(0xFF000000.toInt(), keepText.leftApp?.text)
        assertEquals(purple.background, keepText.leftApp?.background)
    }
}

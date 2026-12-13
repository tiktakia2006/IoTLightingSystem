package ua.kpi.practical_example_11

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import ua.kpi.practical_example_11.auth.EncryptedTokenStorage
import ua.kpi.practical_example_11.auth.TokenPair

@RunWith(AndroidJUnit4::class)
class EncryptedTokenStorageTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var storage: EncryptedTokenStorage

    @Before
    fun setUp() {
        storage = EncryptedTokenStorage(context)
        storage.clear()
    }

    @After
    fun tearDown() {
        storage.clear()
    }

    @Test
    fun tokensRoundTripThroughTheKeystore() {
        storage.save(TokenPair("access-token", "refresh-token"))
        val loaded = EncryptedTokenStorage(context).load()
        assertEquals(TokenPair("access-token", "refresh-token"), loaded)
    }

    @Test
    fun storedValuesAreNotPlainText() {
        storage.save(TokenPair("access-token", "refresh-token"))
        val raw = context.getSharedPreferences("iot_secure_session", 0).all.values.joinToString()
        assertTrue(!raw.contains("access-token"))
        assertTrue(!raw.contains("refresh-token"))
    }

    @Test
    fun clearRemovesTheSession() {
        storage.save(TokenPair("a", "b"))
        storage.clear()
        assertNull(EncryptedTokenStorage(context).load())
    }
}

package com.example.auth

import android.app.Application
import android.content.Context
import com.example.core.auth.SignedOutCache
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SignedOutCacheTest {

    private val preferences =
        RuntimeEnvironment.getApplication().getSharedPreferences("signed_out_test", Context.MODE_PRIVATE)

    @Test
    fun `a guest and a returning account keep the copy`() {
        SignedOutCache.note(preferences, null)
        SignedOutCache.note(preferences, "a")
        SignedOutCache.note(preferences, "a")
        assertFalse(SignedOutCache.isDue(preferences))
    }

    @Test
    fun `signing out marks the copy for removal`() {
        SignedOutCache.note(preferences, "a")
        SignedOutCache.note(preferences, null)
        assertTrue(SignedOutCache.isDue(preferences))
    }

    @Test
    fun `another account marks the copy for removal`() {
        SignedOutCache.note(preferences, "a")
        SignedOutCache.note(preferences, "b")
        assertTrue(SignedOutCache.isDue(preferences))
    }
}

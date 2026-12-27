package com.example.widget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSessionKeyTest {
    @Test
    fun `same account and same role retain the cache identity`() {
        val cached = WidgetSessionKey(uid = "user-1", isAdmin = true)
        assertTrue(cached == WidgetSessionKey(uid = "user-1", isAdmin = true))
    }

    @Test
    fun `admin to customer transition changes the cache identity`() {
        val cached = WidgetSessionKey(uid = "user-1", isAdmin = true)
        assertFalse(cached == WidgetSessionKey(uid = "user-1", isAdmin = false))
    }

    @Test
    fun `different accounts never share a cache identity`() {
        val cached = WidgetSessionKey(uid = "user-1", isAdmin = false)
        assertFalse(cached == WidgetSessionKey(uid = "user-2", isAdmin = false))
    }
}

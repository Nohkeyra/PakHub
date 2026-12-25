package com.example.update

import android.app.Application
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.AppRelease
import com.example.data.repository.AppUpdates
import com.example.data.repository.UpdateCheck
import com.squareup.moshi.Moshi
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The answers of the public repository are made up here; nothing leaves the computer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class AppUpdatesTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val apk = ByteArray(200_000) { (it % 251).toByte() }
    private val sum = MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }
    private val asked = mutableListOf<String>()
    private var release: String? = version(30)

    private fun version(code: Int, min: Int = 0, sha: String = sum, size: Int = apk.size, name: String = "1.23.0") =
        """{"versionCode":$code,"versionName":"$name","minVersionCode":$min,"sha256":"$sha","size":$size,"notes":{"en":["a"],"ms":["b"]}}"""

    private fun updates(): AppUpdates {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url.toString()
            synchronized(asked) { asked += url }
            val body = if (url.endsWith(".apk")) apk else release?.toByteArray() ?: throw IOException("offline")
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK").body(body.toResponseBody()).build()
        }.build()
        return AppUpdates(context, client, Moshi.Builder().build(), CoroutineScope(Dispatchers.Default), installed = 29)
    }

    private fun waitFor(what: String, isDone: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!isDone()) {
            assertTrue("Still waiting: $what", System.currentTimeMillis() < end)
            Thread.sleep(10)
        }
    }

    @Test
    fun `a new version is offered once and then waits in the settings`() {
        val first = updates()
        first.checkQuietly(1)
        waitFor("offer") { first.state.value.isOpen }
        assertEquals("b", first.state.value.release!!.notes.ms.single())
        first.later()
        assertFalse(first.state.value.isOpen)

        val nextStart = updates()
        nextStart.checkQuietly(1)
        waitFor("release") { nextStart.state.value.release != null }
        assertFalse(nextStart.state.value.isOpen)
        nextStart.check()
        waitFor("asked") { nextStart.state.value.isOpen }

        release = version(31, name = "1.24.0")
        val later = updates()
        later.checkQuietly(1)
        waitFor("newer offer") { later.state.value.isOpen }
    }

    @Test
    fun `the same or an older version says nothing, and the settings say so`() {
        release = version(29)
        val updates = updates()
        updates.check()
        waitFor("latest") { updates.state.value.check == UpdateCheck.LATEST }
        assertNull(updates.state.value.release)
        release = null
        updates.check()
        waitFor("failed") { updates.state.value.check == UpdateCheck.FAILED }
        assertFalse(updates.state.value.isOpen)
    }

    @Test
    fun `an app that is too old must update`() {
        release = version(30, min = 30)
        val updates = updates()
        updates.checkQuietly(1)
        waitFor("forced") { updates.state.value.isForced }
        release = version(30, min = 29)
        val enough = updates()
        enough.checkQuietly(1)
        waitFor("offer") { enough.state.value.release != null }
        assertFalse(enough.state.value.isForced)
    }

    @Test
    fun `the download is whole and the installer can read it`() {
        val updates = updates()
        updates.check()
        waitFor("offer") { updates.state.value.isOpen }
        updates.download()
        waitFor("file") { updates.state.value.opensInstaller }
        val file = updates.state.value.file!!
        assertArrayEquals(apk, file.readBytes())
        assertEquals("https://github.com/Nohkeyra/Wawasan-order/releases/download/v1.23.0/Wawasan-Order.apk", asked.last())
        assertEquals("content", FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file).scheme)
        updates.installerOpened(true)
        assertFalse(updates.state.value.opensInstaller)

        // Once it is installed the file has no more use.
        release = version(29)
        val installed = updates()
        installed.checkQuietly(1)
        waitFor("cleaned") { !file.exists() }
    }

    @Test
    fun `a broken or too long download is thrown away`() {
        listOf(version(30, sha = "00"), version(30, size = 1000)).forEach { answer ->
            release = answer
            val updates = updates()
            updates.check()
            waitFor("offer") { updates.state.value.isOpen }
            updates.download()
            waitFor("failure") { updates.state.value.hasFailed }
            assertNull(updates.state.value.file)
        }
    }

    @Test
    fun `a strange version name is not used for an address`() {
        release = version(30, name = "../../x")
        val updates = updates()
        updates.check()
        waitFor("refused") { updates.state.value.check == UpdateCheck.FAILED }
    }

    @Test
    fun `the notes of this version exist in both languages`() {
        val about = JSONObject(File("../release.json").readText())
        val notes = about.getJSONObject("notes")
        assertTrue(notes.getJSONArray("en").length() > 0)
        assertEquals(notes.getJSONArray("en").length(), notes.getJSONArray("ms").length())
        assertTrue(about.has("minVersionCode"))
        assertEquals(0, Moshi.Builder().build().adapter(AppRelease::class.java).fromJson(version(1))!!.minVersionCode)
    }
}

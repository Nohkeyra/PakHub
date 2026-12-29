package com.example.api

import com.example.data.local.SavedBooking
import com.example.data.remote.CalendarNoteInputAdapter
import com.example.data.remote.GenericApiErrorDto
import com.example.data.remote.OperationsApi
import com.example.data.remote.WawasanApiService
import com.example.data.repository.AppRelease
import com.example.data.repository.ForecastDto
import com.example.domain.booking.MenuDish
import com.squareup.moshi.Moshi
import okhttp3.RequestBody
import okhttp3.ResponseBody
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import retrofit2.http.Body
import java.lang.reflect.Method
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.WildcardType

/**
 * The app reads and writes JSON with generated adapters only. A type without one would fail on the
 * phone at its first call, so every type of every call is asked for here.
 */
class ApiAdaptersTest {
    // The one adapter written by hand, as in AppContainer.
    private val moshi = Moshi.Builder().add(CalendarNoteInputAdapter).build()

    @Test
    fun `every type sent to or received from the server has an adapter`() {
        val calls = listOf(WawasanApiService::class.java, OperationsApi::class.java)
            .flatMap { api -> api.declaredMethods.filterNot { it.isSynthetic } }
        val types = calls.flatMap { it.jsonTypes() } +
            listOf(GenericApiErrorDto::class.java, MenuDish::class.java, SavedBooking::class.java, AppRelease::class.java, ForecastDto::class.java)
        assertTrue("found ${types.size} types", types.size > calls.size / 2)
        val missing = types.toSet().mapNotNull { type -> runCatching { moshi.adapter<Any>(type) }.exceptionOrNull()?.message }
        assertTrue(missing.joinToString("\n"), missing.isEmpty())
    }

    private fun Method.jsonTypes(): List<Type> {
        val sent = genericParameterTypes.filterIndexed { index, _ -> parameterAnnotations[index].any { it is Body } }
        // A suspending call answers through its last parameter: Continuation<? super Answer>.
        val answer = (genericParameterTypes.lastOrNull() as? ParameterizedType)
            ?.takeIf { it.rawType == kotlin.coroutines.Continuation::class.java }
            ?.let { (it.actualTypeArguments[0] as WildcardType).lowerBounds[0] }
        val received = if (answer is ParameterizedType && answer.rawType == Response::class.java) answer.actualTypeArguments[0] else answer
        return (sent + listOfNotNull(received))
            .map { if (it is WildcardType) it.upperBounds[0] else it }
            .filterNot { it == ResponseBody::class.java || it == RequestBody::class.java || it == Unit::class.java }
    }
}

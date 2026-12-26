package com.tvbox.app.data

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tvbox.app.domain.PlatformLiveRoom
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceLiveMetadataTest {
    /** Opt-in ADB probe. Only fetches platform metadata, never opens a media URL. */
    @Test fun deviceResolvesPlatformRoomWithoutATvboxService() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        val samples = arguments.getString("liveRooms").orEmpty().split(',').mapNotNull { value ->
            val pair = value.split(':', limit = 2)
            if (pair.size == 2) pair[0] to pair[1] else null
        }.take(12)
        assumeTrue(samples.isNotEmpty())
        val required = arguments.getString("liveRequired").orEmpty().split(',').filter { it.isNotBlank() }.toSet()
        val repository = DefaultPlatformLiveRepository()

        val reports = samples.groupBy({ it.first }, { it.second }).map { (site, ids) -> async {
            var passed = false
            for (id in ids) {
                val room = PlatformLiveRoom("$site:$id", site, id, "Room", "", "", 0, "", "")
                try {
                    val result = repository.resolve(room = room, forceRefresh = true)
                    assertEquals(room.id, result.channelId)
                    assertTrue(result.candidates.isNotEmpty())
                    Log.i(TAG, "$site metadata OK candidates=${result.candidates.size} format=${result.protocol}")
                    passed = true
                    break
                } catch (e: IOException) {
                    Log.i(TAG, "$site metadata unavailable: ${e.message}")
                }
            }
            site to passed
        } }.awaitAll().toMap()
        assertTrue("Sites with no verified address: ${required.filter { reports[it] != true }}", required.all { reports[it] == true })
    }

    private companion object { const val TAG = "TVBoxDeviceLiveQA" }
}

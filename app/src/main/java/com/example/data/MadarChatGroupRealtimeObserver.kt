package com.example.data

import android.util.Log
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

/** Realtime updates for shared student groups; access is filtered by the database RLS policies. */
object MadarChatGroupRealtimeObserver {
    private const val TAG = "MadarChatGroupRealtime"

    fun observe(client: SupabaseClient, scope: CoroutineScope, onChanged: () -> Unit): Job =
        scope.launch {
            var retryAttempt = 0
            while (isActive) {
                // Do not spin/reconnect or spam logs while the device has no validated internet.
                MadarNetworkMonitor.isOnline.first { it == true }
                val realtime = client.realtime
                val channel = realtime.channel("family-chat-groups:" + UUID.randomUUID())
                val connectedAt = System.currentTimeMillis()
                try {
                    val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                        table = "teacher_chat_group_messages"
                    }
                    coroutineScope {
                        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
                            changes.collect {
                                if (System.currentTimeMillis() - connectedAt >= 60_000L) retryAttempt = 0
                                onChanged()
                            }
                        }
                        try {
                            realtime.connect()
                            channel.subscribe(blockUntilSubscribed = true)
                            collector.join()
                            error("Group chat Realtime stream completed unexpectedly.")
                        } finally {
                            collector.cancel()
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Throwable) {
                    retryAttempt = (retryAttempt + 1).coerceAtMost(8)
                    val retryDelay = (1_000L shl (retryAttempt - 1)).coerceAtMost(30_000L)
                    if (MadarNetworkMonitor.isOnline.value == false) {
                        MadarNetworkMonitor.isOnline.first { it == true }
                    } else {
                        Log.w(TAG, "Group Realtime disconnected; retrying in " + retryDelay + "ms.", failure)
                        delay(retryDelay)
                    }
                } finally {
                    runCatching { realtime.removeChannel(channel) }
                }
            }
        }
}

package com.example.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Opens a participant-RLS-scoped Supabase Realtime listener for one family thread.
 * Messages are filtered by thread id; reaction events are filtered by the table's RLS policy.
 */
object MadarChatRealtimeObserver {
    fun observe(
        client: SupabaseClient,
        threadId: String,
        scope: CoroutineScope,
        onChanged: () -> Unit,
    ): Job {
        require(threadId.isNotBlank())
        return scope.launch {
            val realtime = client.realtime
            val channel = realtime.createChannel("family-chat:$threadId:${UUID.randomUUID()}")
            val messageChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "family_messages"
                filter = "thread_id=eq.$threadId"
            }
            val reactionChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "family_message_reactions"
            }
            val messageCollector = launch { messageChanges.catch { }.collect { onChanged() } }
            val reactionCollector = launch { reactionChanges.catch { }.collect { onChanged() } }
            try {
                val joined = runCatching {
                    realtime.connect()
                    channel.join(blockUntilJoined = true)
                }.isSuccess
                if (joined) awaitCancellation()
            } finally {
                messageCollector.cancel()
                reactionCollector.cancel()
                runCatching { realtime.removeChannel(channel) }
            }
        }
    }
}

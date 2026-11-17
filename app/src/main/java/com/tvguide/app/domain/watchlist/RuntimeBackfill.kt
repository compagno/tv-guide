package com.tvguide.app.domain.watchlist

import com.tvguide.app.domain.detail.TitleDetailsRemote
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.scan.NetworkStatus
import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

/** Saves a runtime for a title on every saved copy of it (cache, Liked, Watch later). Never overwrites an existing one. */
interface RuntimeSink {
    suspend fun fill(id: String, minutes: Int)
}

/** Remembers that the one-off runtime top-up has finished. */
interface RuntimeTopUpState {
    suspend fun isDone(): Boolean
    suspend fun markDone()
}

/** The titles the top-up looks at (all of them; [RuntimeTopUp.select] decides which need a runtime). */
fun interface TitleSource {
    suspend fun titles(): List<Title>
}

/** What a list page asks for when it opens. The real work is in [RuntimeTopUpRunner]. */
fun interface RuntimeBackfill {
    suspend fun runIfNeeded()

    companion object {
        /** Does nothing (used by tests and previews). */
        val None = RuntimeBackfill { }
    }
}

/**
 * The one-off top-up (owner-approved design `docs/designs/watchlist-tools`): fetches the runtime of saved titles that
 * have none, once, and only while loading is allowed (Wi-Fi, or the mobile-data setting). If every fetch failed (for
 * example the connection dropped) it is NOT marked done, so it tries again on a later visit.
 */
class RuntimeTopUpRunner(
    private val tracked: TitleSource,
    private val cached: TitleSource,
    private val remote: TitleDetailsRemote,
    private val sink: RuntimeSink,
    private val state: RuntimeTopUpState,
    private val network: NetworkStatus,
) : RuntimeBackfill {
    private val running = AtomicBoolean(false)

    override suspend fun runIfNeeded() {
        if (!RuntimeTopUp.shouldRun(alreadyDone = state.isDone(), loadingAllowed = network.isOnWifi())) return
        // Two pages opened close together must not both run it.
        if (!running.compareAndSet(false, true)) return
        try {
            val picks = RuntimeTopUp.select(tracked.titles(), cached.titles(), MAX_TITLES_PER_RUN)
            var failures = 0
            for (title in picks) {
                if (!fetchAndSave(title)) failures++
            }
            if (picks.isEmpty() || failures < picks.size) state.markDone()
        } finally {
            running.set(false)
        }
    }

    /** True when the title was answered (even without a runtime); false on a problem. */
    private suspend fun fetchAndSave(title: Title): Boolean = try {
        remote.fetch(TitleRef(title.id, title.kind))?.runtimeMinutes?.let { sink.fill(title.id, it) }
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (problem: Exception) {
        false
    }

    private companion object {
        /** Keeps one run short; titles beyond it are filled when their detail opens. */
        const val MAX_TITLES_PER_RUN = 150
    }
}

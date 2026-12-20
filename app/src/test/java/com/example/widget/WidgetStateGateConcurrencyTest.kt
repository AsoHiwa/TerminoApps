package com.example.widget

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetStateGateConcurrencyTest {

    @Test
    fun `delete waits for active state work and rejects subsequent writes`() = runTest {
        val gate = WidgetStateGate()
        val key = WidgetInstanceKey(WidgetProvider.EXAM, 41)
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()

        val activeWrite = async {
            gate.withActiveState(key, isBound = { true }) {
                entered.complete(Unit)
                release.await()
            }
        }
        entered.await()

        val deletion = async { gate.markDeleting(key) }
        runCurrent()
        assertTrue(gate.isClosing(key))
        assertFalse(deletion.isCompleted)

        var lateWriteStarted = false
        val lateWrite = async {
            gate.withActiveState(key, isBound = { true }) {
                lateWriteStarted = true
            }
        }

        release.complete(Unit)
        activeWrite.await()
        deletion.await()
        assertNull(lateWrite.await())
        assertFalse(lateWriteStarted)
    }

    @Test
    fun `different widget IDs can perform state work concurrently`() = runTest {
        val gate = WidgetStateGate()
        val entered = Channel<Int>(Channel.UNLIMITED)
        val release = CompletableDeferred<Unit>()
        val firstKey = WidgetInstanceKey(WidgetProvider.EXAM, 51)
        val secondKey = WidgetInstanceKey(WidgetProvider.EXAM, 52)

        val first = async {
            gate.withActiveState(firstKey, isBound = { true }) {
                entered.send(firstKey.appWidgetId)
                release.await()
            }
        }
        val second = async {
            gate.withActiveState(secondKey, isBound = { true }) {
                entered.send(secondKey.appWidgetId)
                release.await()
            }
        }

        assertEquals(setOf(51, 52), setOf(entered.receive(), entered.receive()))
        release.complete(Unit)
        first.await()
        second.await()
    }

    @Test
    fun `provider update reactivates a drained widget generation`() = runTest {
        val gate = WidgetStateGate()
        val key = WidgetInstanceKey(WidgetProvider.CLASS, 61)

        gate.markDeleting(key)
        assertNull(gate.withActiveState(key, isBound = { true }) { "stale" })

        gate.finishDeleting(key)
        gate.activateFromProviderUpdate(key, isBound = { true })
        assertEquals("new generation", gate.withActiveState(key, isBound = { true }) { "new generation" })
    }

    @Test
    fun `provider update cannot reactivate a recycled ID before Glance finishes deleting its store`() = runTest {
        val gate = WidgetStateGate()
        val key = WidgetInstanceKey(WidgetProvider.EXAM, 63)
        gate.markDeleting(key)

        val activation = async {
            gate.activateFromProviderUpdate(key, isBound = { true })
        }
        runCurrent()
        assertFalse(activation.isCompleted)
        assertNull(gate.withActiveState(key, isBound = { true }) { "write during deletion" })

        gate.finishDeleting(key)
        activation.await()
        assertEquals("active after deletion", gate.withActiveState(key, isBound = { true }) { "active after deletion" })
    }

    @Test
    fun `stale generation cannot access a rebound widget ID`() = runTest {
        val gate = WidgetStateGate()
        val key = WidgetInstanceKey(WidgetProvider.EXAM, 62)
        val oldGeneration = gate.withActiveState(key, isBound = { true }) { it }!!

        gate.markDeleting(key)
        gate.finishDeleting(key)
        gate.activateFromProviderUpdate(key, isBound = { true })

        assertNull(
            gate.withActiveState(
                key,
                isBound = { true },
                expectedGeneration = oldGeneration
            ) { "stale operation" }
        )
        val currentGeneration = gate.withActiveState(key, isBound = { true }) { it }!!
        assertTrue(currentGeneration != oldGeneration)
    }

    @Test
    fun `same widget update queue serializes duplicate work`() = runTest {
        val locks = KeyedMutex<Int>()
        val active = AtomicInteger()
        val maxActive = AtomicInteger()
        val release = CompletableDeferred<Unit>()

        suspend fun update() = locks.withLock(71) {
            val now = active.incrementAndGet()
            maxActive.updateAndGet { previous -> maxOf(previous, now) }
            release.await()
            active.decrementAndGet()
        }

        val first = async { update() }
        runCurrent()
        val second = async { update() }
        runCurrent()
        assertEquals(1, maxActive.get())
        release.complete(Unit)
        first.await()
        second.await()
        assertEquals(1, maxActive.get())
    }

    @Test
    fun `state gate releases its lock after exception and cancellation`() = runTest {
        val gate = WidgetStateGate()
        val key = WidgetInstanceKey(WidgetProvider.PROGRESS, 81)

        try {
            gate.withActiveState(key, isBound = { true }) {
                error("state write failed")
            }
        } catch (_: IllegalStateException) {
            // Expected; the next operation must still acquire the per-widget gate.
        }
        assertEquals("after exception", gate.withActiveState(key, isBound = { true }) { "after exception" })

        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val cancelledOperation = async {
            gate.withActiveState(key, isBound = { true }) {
                entered.complete(Unit)
                release.await()
            }
        }
        entered.await()
        cancelledOperation.cancelAndJoin()
        assertEquals("after cancellation", gate.withActiveState(key, isBound = { true }) { "after cancellation" })
    }

    @Test
    fun `per-key update mutex is released after cancellation and exceptions`() = runTest {
        val locks = KeyedMutex<Int>()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()

        val owner = async {
            locks.withLock(7) {
                entered.complete(Unit)
                release.await()
            }
        }
        entered.await()
        val waiterStarted = CompletableDeferred<Unit>()
        val waiter = launch {
            waiterStarted.complete(Unit)
            locks.withLock(7) { error("cancelled waiter must not run") }
        }
        waiterStarted.await()
        runCurrent()
        waiter.cancelAndJoin()
        release.complete(Unit)
        owner.join()

        try {
            locks.withLock(7) { error("expected test exception") }
        } catch (_: IllegalStateException) {
            // The keyed lock must still be acquirable after a failed operation.
        }
        var reacquired = false
        locks.withLock(7) { reacquired = true }
        assertTrue(reacquired)
    }

    @Test
    fun `rollback revision comparison rejects an obsolete snapshot`() {
        assertTrue(isWidgetRollbackCurrent(currentRevision = 8L, expectedRevision = 8L))
        assertFalse(isWidgetRollbackCurrent(currentRevision = 9L, expectedRevision = 8L))
    }
}

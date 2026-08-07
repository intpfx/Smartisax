package com.smartisanos.sidebar.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameworkRegistrationPolicyTest {
    @Test
    fun unavailableFrameworkSchedulesBoundedRetry() {
        val transition = FrameworkRegistrationPolicy.afterAttempt(
            state = FrameworkRegistrationState(),
            succeeded = false,
        )

        assertEquals(
            FrameworkRegistrationState(attempts = 1),
            transition.state,
        )
        assertEquals(FrameworkRegistrationPolicy.RETRY_DELAY_MILLIS, transition.retryAfterMillis)
    }

    @Test
    fun successfulRetryStopsScheduling() {
        val waiting = FrameworkRegistrationPolicy.afterAttempt(
            state = FrameworkRegistrationState(),
            succeeded = false,
        )

        val registered = FrameworkRegistrationPolicy.afterAttempt(
            state = waiting.state,
            succeeded = true,
        )

        assertEquals(2, registered.state.attempts)
        assertEquals(true, registered.state.registered)
        assertEquals(null, registered.retryAfterMillis)
    }

    @Test
    fun exhaustedRetryBudgetIsTerminal() {
        val exhausted = (1..FrameworkRegistrationPolicy.MAX_ATTEMPTS).fold(
            FrameworkRegistrationTransition(FrameworkRegistrationState()),
        ) { transition, _ ->
            FrameworkRegistrationPolicy.afterAttempt(
                state = transition.state,
                succeeded = false,
            )
        }
        val ignored = FrameworkRegistrationPolicy.afterAttempt(
            state = exhausted.state,
            succeeded = false,
        )

        assertEquals(FrameworkRegistrationPolicy.MAX_ATTEMPTS, exhausted.state.attempts)
        assertEquals(true, exhausted.state.exhausted)
        assertEquals(null, exhausted.retryAfterMillis)
        assertEquals(exhausted.state, ignored.state)
        assertEquals(null, ignored.retryAfterMillis)
    }

    @Test
    fun stoppedRuntimeIgnoresPendingRetry() {
        val waiting = FrameworkRegistrationPolicy.afterAttempt(
            state = FrameworkRegistrationState(),
            succeeded = false,
        )
        val stopped = FrameworkRegistrationPolicy.stop(waiting.state)

        val ignored = FrameworkRegistrationPolicy.afterAttempt(
            state = stopped,
            succeeded = true,
        )

        assertEquals(FrameworkRegistrationStatus.STOPPED, stopped.status)
        assertEquals(stopped, ignored.state)
        assertEquals(null, ignored.retryAfterMillis)
    }
}

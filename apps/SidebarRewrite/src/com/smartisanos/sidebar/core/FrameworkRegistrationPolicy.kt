package com.smartisanos.sidebar.core

enum class FrameworkRegistrationStatus {
    PENDING,
    REGISTERED,
    EXHAUSTED,
    STOPPED,
}

data class FrameworkRegistrationState(
    val attempts: Int = 0,
    val status: FrameworkRegistrationStatus = FrameworkRegistrationStatus.PENDING,
) {
    val registered: Boolean get() = status == FrameworkRegistrationStatus.REGISTERED
    val exhausted: Boolean get() = status == FrameworkRegistrationStatus.EXHAUSTED
}

data class FrameworkRegistrationTransition(
    val state: FrameworkRegistrationState,
    val retryAfterMillis: Long? = null,
)

object FrameworkRegistrationPolicy {
    const val RETRY_DELAY_MILLIS = 500L
    const val MAX_ATTEMPTS = 20

    fun afterAttempt(
        state: FrameworkRegistrationState,
        succeeded: Boolean,
    ): FrameworkRegistrationTransition {
        if (state.status != FrameworkRegistrationStatus.PENDING) {
            return FrameworkRegistrationTransition(state)
        }

        val attempts = state.attempts + 1
        val attempted = FrameworkRegistrationState(
            attempts = attempts,
            status = when {
                succeeded -> FrameworkRegistrationStatus.REGISTERED
                attempts >= MAX_ATTEMPTS -> FrameworkRegistrationStatus.EXHAUSTED
                else -> FrameworkRegistrationStatus.PENDING
            },
        )
        return FrameworkRegistrationTransition(
            state = attempted,
            retryAfterMillis = if (!succeeded && attempted.attempts < MAX_ATTEMPTS) {
                RETRY_DELAY_MILLIS
            } else {
                null
            },
        )
    }

    fun stop(state: FrameworkRegistrationState): FrameworkRegistrationState = state.copy(
        status = FrameworkRegistrationStatus.STOPPED,
    )
}

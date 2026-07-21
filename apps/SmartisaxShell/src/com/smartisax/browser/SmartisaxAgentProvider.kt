package com.smartisax.browser

internal interface SmartisaxAgentProvider {
    fun id(): String

    fun needsVision(): Boolean

    @Throws(Exception::class)
    fun plan(request: SmartisaxAgentRuntime.StepRequest): SmartisaxAgentAction
}

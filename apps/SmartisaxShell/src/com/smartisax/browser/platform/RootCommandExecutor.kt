package com.smartisax.browser.platform

import com.smartisax.browser.controls.ControlAction
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

internal fun interface RootCommandExecutor {
    fun execute(script: String): ControlAction
}

internal class KpRootCommandExecutor(
    private val executable: String = "/system/bin/kp",
    private val timeoutSeconds: Long = 10,
) : RootCommandExecutor {
    override fun execute(script: String): ControlAction {
        var process: Process? = null
        return try {
            process = ProcessBuilder(executable, "-c", script)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            val output = String(process.inputStream.readBytes(), StandardCharsets.UTF_8)
            if (!finished) {
                process.destroy()
                ControlAction("root", 124, "$output\ntimeout")
            } else {
                ControlAction("root", process.exitValue(), output)
            }
        } catch (error: Exception) {
            ControlAction("root", 125, error.toString())
        } finally {
            process?.destroy()
        }
    }
}

class RootCommandRunner private constructor(
    private val executor: RootCommandExecutor,
) {
    fun execute(script: String): ControlAction = executor.execute(script)

    companion object {
        @JvmStatic
        fun create(): RootCommandRunner = RootCommandRunner(KpRootCommandExecutor())
    }
}

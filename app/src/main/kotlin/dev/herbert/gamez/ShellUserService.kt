package dev.herbert.gamez

import android.content.Context
import androidx.annotation.Keep
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Runs inside Shizuku's user-service process as shell (uid 2000) / root.
 * Shizuku instantiates this class by name — it is not an Android Service
 * and must not be declared in the manifest.
 */
class ShellUserService : IShellService.Stub {

    constructor()

    @Keep
    constructor(context: Context) {
        // Context here is the package context Shizuku creates; not needed for shelling out.
    }

    override fun destroy() {
        exitProcess(0)
    }

    override fun getUid(): Int = android.os.Process.myUid()

    override fun exec(command: String?): String {
        if (command.isNullOrEmpty()) return ""
        return try {
            val process = ProcessBuilder("/system/bin/sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val out = process.inputStream.bufferedReader().use { it.readText() }
            if (!process.waitFor(15, TimeUnit.SECONDS)) process.destroy()
            out
        } catch (e: Exception) {
            ""
        }
    }
}

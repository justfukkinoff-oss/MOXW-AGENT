package me.rerere.workspace

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit

interface WorkspaceShellRunner {
    fun execute(context: WorkspaceShellContext): WorkspaceCommandResult

    /**
     * Launch [context.command] as a live process for background use. The returned
     * Process is NOT waited on and NOT timed out; the caller owns draining and
     * lifecycle. [context.timeoutMillis] and [context.stdin] are ignored.
     * Throws IllegalStateException on setup failure (rootfs / proot / loader missing).
     */
    fun start(context: WorkspaceShellContext): Process
}

data class WorkspaceShellContext(
    val root: String,
    val command: String,
    val cwd: String,
    val filesDir: File,
    val linuxDir: File,
    val tempDir: File,
    val workingDir: File,
    val timeoutMillis: Long,
    val stdin: ByteArray? = null,
    val bindMounts: List<WorkspaceBindMount> = emptyList(),
    val shellCompatibilityMode: Boolean = false,
)

class HostShellRunner : WorkspaceShellRunner {
    override fun execute(context: WorkspaceShellContext): WorkspaceCommandResult {
        val process = newProcessBuilder(context).start()
        return process.readResult(context.timeoutMillis, context.stdin)
    }

    override fun start(context: WorkspaceShellContext): Process =
        newProcessBuilder(context).start()

    private fun newProcessBuilder(context: WorkspaceShellContext): ProcessBuilder =
        ProcessBuilder(defaultShell(), "-c", context.command)
            .directory(context.workingDir)
            .redirectErrorStream(false)

    private fun defaultShell(): String =
        if (File("/system/bin/sh").exists()) "/system/bin/sh" else "/bin/sh"
}

// Maximum number of characters retained for a single stream to prevent OOM or overflowing LLM context due to crazy command output
const val MAX_OUTPUT_CHARS = 128 * 1024

fun Process.readResult(timeoutMillis: Long, stdin: ByteArray? = null): WorkspaceCommandResult {
    val stdout = StreamCollector(inputStream)
    val stderr = StreamCollector(errorStream)
    val stdinWriter = stdin?.let { bytes -> StreamWriter(outputStream, bytes) }
    if (stdinWriter == null) {
        // Immediately close the pipe when there is no stdin input so the child process reads EOF;
        // otherwise, tools like cat/gh/kubectl that determine status via isatty will treat this never-written pipe as an incoming input stream and block forever
        try {
            outputStream.close()
        } catch (_: IOException) {
            // The child process exited early causing the pipe to close, ignore
        }
    }
    try {
        val finished = waitFor(timeoutMillis, TimeUnit.MILLISECONDS)
        if (!finished) {
            destroyForcibly()
        }
        stdinWriter?.join(1_000)
        stdout.join(1_000)
        stderr.join(1_000)
        return WorkspaceCommandResult(
            exitCode = if (finished) exitValue() else -1,
            stdout = stdout.text(),
            stderr = stderr.text(),
            timedOut = !finished,
            truncated = stdout.truncated || stderr.truncated,
        )
    } catch (e: InterruptedException) {
        // Caller thread was interrupted (such as runInterruptible on coroutine cancellation), kill the process to prevent the command from continuing execution
        destroyForcibly()
        // Once the process is killed, stdout/stderr will close. Join here to reclaim the two collector threads and avoid leaking a pair of threads on each cancellation
        stdinWriter?.join(1_000)
        stdout.join(1_000)
        stderr.join(1_000)
        throw e
    }
}

private class StreamWriter(
    private val stream: java.io.OutputStream,
    private val bytes: ByteArray,
) {
    private val thread = Thread {
        try {
            stream.use { output ->
                output.write(bytes)
                output.flush()
            }
        } catch (_: IOException) {
            // stdin may close when the child process exits early or is forcibly killed, which can be safely ignored as the exit status will be returned by the process itself
        }
    }.apply {
        isDaemon = true
        start()
    }

    fun join(millis: Long) = thread.join(millis)
}

private class StreamCollector(
    stream: InputStream,
    private val maxChars: Int = MAX_OUTPUT_CHARS,
) {
    private val builder = StringBuilder()

    @Volatile
    var truncated = false
        private set

    private val thread = Thread {
        try {
            stream.bufferedReader().use { reader ->
                val buffer = CharArray(4096)
                while (true) {
                    val read = reader.read(buffer)
                    if (read < 0) break
                    // Continue reading to EOF and discarding after exceeding the limit; otherwise, a full pipe will block the child process, preventing it from exiting
                    synchronized(builder) {
                        val remaining = maxChars - builder.length
                        if (remaining > 0) {
                            builder.append(buffer, 0, minOf(read, remaining))
                        }
                        if (read > remaining) {
                            truncated = true
                        }
                    }
                }
            }
        } catch (_: IOException) {
            // The stream will be closed when the process is forcibly killed (timeout/cancellation), and a blocked read will throw InterruptedIOException, etc.,
            // just keep the already read content; exceptions must not escape, otherwise they will trigger the thread's default exception handler and crash the application
        }
    }.apply {
        // Set as daemon: Even if proot grandchild lingering FDs cause read() to block indefinitely, it will not prevent the JVM from exiting
        isDaemon = true
        start()
    }

    fun join(millis: Long) = thread.join(millis)

    fun text(): String = synchronized(builder) { builder.toString() }
}

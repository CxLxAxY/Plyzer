package com.danszzz.plyzer.engine

import android.content.Context
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.io.PrintWriter
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Manages Stockfish 19 UCI engine binary process lifecycle and thread IO.
 */
class StockfishEngine(private val context: Context) {

    private var process: Process? = null
    private var writer: PrintWriter? = null
    private var readerJob: Job? = null

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        _eventFlow.tryEmit(EngineEvent.Error("Engine exception: ${throwable.localizedMessage}"))
    }
    private val scope = CoroutineScope(Dispatchers.IO + Job() + exceptionHandler)

    private val currentGenerationId = AtomicLong(0L)
    private val activeJobId = AtomicReference("MAIN")
    private val isRunning = AtomicBoolean(false)

    private val _eventFlow = MutableSharedFlow<EngineEvent>(extraBufferCapacity = 500)
    val eventFlow: SharedFlow<EngineEvent> = _eventFlow.asSharedFlow()

    private val _rawLogFlow = MutableSharedFlow<String>(extraBufferCapacity = 500)
    val rawLogFlow: SharedFlow<String> = _rawLogFlow.asSharedFlow()

    fun isEngineRunning(): Boolean = isRunning.get() && process?.isAlive == true

    /**
     * Finds Stockfish executable path in nativeLibraryDir or app internal storage.
     */
    fun findBinaryFile(): File? {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val candidateNames = listOf("libstockfish.so", "stockfish", "stockfish.so")
        for (name in candidateNames) {
            val file = File(nativeDir, name)
            if (file.exists() && file.canExecute()) return file
        }
        val filesDir = context.filesDir
        for (name in candidateNames) {
            val file = File(filesDir, name)
            if (file.exists() && file.canExecute()) return file
        }
        return null
    }

    /**
     * Starts Stockfish engine process, sets up UCI handshake.
     */
    @Synchronized
    fun startEngine(
        threads: Int = maxOf(1, Runtime.getRuntime().availableProcessors() / 2),
        hashMb: Int = 64,
        multiPv: Int = 3
    ): Boolean {
        stopEngine()

        val binaryFile = findBinaryFile()
        if (binaryFile == null) {
            val errorMsg = "Stockfish 19 binary (libstockfish.so) not found in native library dir.\n" +
                    "Path checked: ${context.applicationInfo.nativeLibraryDir}\n" +
                    "Please copy libstockfish.so into app/src/main/jniLibs/arm64-v8a/ as explained in README."
            _eventFlow.tryEmit(EngineEvent.Error(errorMsg))
            return false
        }

        return try {
            val proc = ProcessBuilder(binaryFile.absolutePath)
                .redirectErrorStream(true)
                .start()
            process = proc
            writer = PrintWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8), true)

            isRunning.set(true)
            startReadingStdout(proc)

            // UCI Handshake
            sendCommand("uci")
            applyOptions(threads = threads, hashMb = hashMb, multiPv = multiPv)
            sendCommand("isready")
            true
        } catch (e: Exception) {
            isRunning.set(false)
            val errorMsg = "Failed to launch Stockfish engine: ${e.localizedMessage}"
            _eventFlow.tryEmit(EngineEvent.Error(errorMsg))
            false
        }
    }

    private fun startReadingStdout(proc: Process) {
        readerJob?.cancel()
        readerJob = scope.launch {
            try {
                val bufferedReader = BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8))
                var line: String?
                while (bufferedReader.readLine().also { line = it } != null) {
                    val currentLine = line ?: break
                    _rawLogFlow.tryEmit(currentLine)
                    val event = UciParser.parseLine(currentLine, currentGenerationId.get(), activeJobId.get())
                    if (event != null) {
                        _eventFlow.tryEmit(event)
                    }
                }
            } catch (_: IOException) {
            } finally {
                isRunning.set(false)
            }
        }
    }

    fun applyOptions(threads: Int, hashMb: Int, multiPv: Int) {
        sendCommand("setoption name Threads value $threads")
        sendCommand("setoption name Hash value $hashMb")
        sendCommand("setoption name MultiPV value $multiPv")
    }

    /**
     * Starts position analysis with new generation ID.
     */
    fun startAnalysis(
        fen: String,
        depth: Int = 18,
        movetimeMs: Long? = 1500L,
        multiPv: Int = 3,
        jobId: String = "MAIN"
    ): Long {
        activeJobId.set(jobId)
        val genId = currentGenerationId.incrementAndGet()
        sendCommand("stop")
        sendCommand("isready")
        sendCommand("setoption name MultiPV value $multiPv")
        sendCommand("position fen $fen")
        if (movetimeMs != null && movetimeMs > 0) {
            sendCommand("go movetime $movetimeMs")
        } else {
            sendCommand("go depth $depth")
        }
        return genId
    }

    fun stopAnalysis() {
        sendCommand("stop")
        sendCommand("isready")
    }

    fun sendCommand(cmd: String) {
        if (isRunning.get() && writer != null) {
            try {
                writer?.println(cmd)
                writer?.flush()
            } catch (e: Exception) {
                _eventFlow.tryEmit(EngineEvent.Error("Error sending command to Stockfish: ${e.localizedMessage}"))
            }
        }
    }

    @Synchronized
    fun stopEngine() {
        if (isRunning.get()) {
            try {
                sendCommand("quit")
            } catch (_: Exception) {}
        }
        readerJob?.cancel()
        readerJob = null
        try {
            process?.destroy()
        } catch (_: Exception) {}
        process = null
        writer = null
        isRunning.set(false)
    }

    fun getGenerationId(): Long = currentGenerationId.get()
}

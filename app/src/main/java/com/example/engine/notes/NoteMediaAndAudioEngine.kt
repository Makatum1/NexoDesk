package com.example.engine.notes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.model.notes.NoteAttachment
import com.example.model.notes.NoteAttachmentKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Motor multimedia y de audio local para Notas Nexo:
 * - Fotografías (cámara / galería) copiadas al almacenamiento privado de la nota para ir dentro del `.nxn`.
 * - Dibujos guardados como PNG de alta calidad.
 * - Grabadora local de notas de voz (.m4a) + importación de audio externo + reproductor integrado.
 */
object NoteMediaAndAudioEngine {

    private fun noteMediaDir(context: Context, noteId: String): File =
        File(context.filesDir, "NexoNotesMedia/$noteId").apply { mkdirs() }

    fun createCameraPhotoTarget(context: Context, noteId: String): Pair<File, Uri> {
        val dir = noteMediaDir(context, noteId)
        val file = File(dir, "foto_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    fun saveCapturedPhotoFile(noteId: String, file: File): NoteAttachment? {
        if (!file.exists() || file.length() <= 0L) return null
        return NoteAttachment(
            id = UUID.randomUUID().toString(),
            kind = NoteAttachmentKind.PHOTO,
            localPath = file.absolutePath,
            displayName = file.name,
            mimeType = "image/jpeg"
        )
    }

    suspend fun importImageFromUri(
        context: Context,
        noteId: String,
        sourceUri: Uri
    ): Result<NoteAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = noteMediaDir(context, noteId)
            val displayName = resolveName(context, sourceUri) ?: "imagen_${System.currentTimeMillis()}.jpg"
            val dstFile = File(dir, "${System.currentTimeMillis()}_img.jpg")

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = context.contentResolver.openInputStream(sourceUri)
                ?: error("No se pudo abrir la imagen seleccionada.")
            boundsStream.use { BitmapFactory.decodeStream(it, null, boundsOpts) }

            val maxSide = 2048
            var sampleSize = 1
            while ((boundsOpts.outWidth / sampleSize) > maxSide * 2 ||
                (boundsOpts.outHeight / sampleSize) > maxSide * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawStream = context.contentResolver.openInputStream(sourceUri)
                ?: error("No se pudo abrir la imagen seleccionada.")
            val originalBmp = rawStream.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: error("Formato de imagen no compatible.")

            val scale = minOf(
                maxSide.toFloat() / originalBmp.width.toFloat(),
                maxSide.toFloat() / originalBmp.height.toFloat(),
                1f
            )
            val finalBmp = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    originalBmp,
                    (originalBmp.width * scale).toInt().coerceAtLeast(1),
                    (originalBmp.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                originalBmp
            }

            FileOutputStream(dstFile).use { fos ->
                finalBmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            if (finalBmp !== originalBmp) finalBmp.recycle()
            originalBmp.recycle()

            NoteAttachment(
                id = UUID.randomUUID().toString(),
                kind = NoteAttachmentKind.PHOTO,
                localPath = dstFile.absolutePath,
                displayName = displayName,
                mimeType = "image/jpeg"
            )
        }
    }

    suspend fun saveDrawingBitmap(
        context: Context,
        noteId: String,
        bitmap: Bitmap,
        existingAttachmentId: String? = null
    ): Result<NoteAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = noteMediaDir(context, noteId)
            val dstFile = File(dir, "dibujo_${System.currentTimeMillis()}.png")
            FileOutputStream(dstFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            NoteAttachment(
                id = existingAttachmentId ?: UUID.randomUUID().toString(),
                kind = NoteAttachmentKind.DRAWING,
                localPath = dstFile.absolutePath,
                displayName = "Dibujo.png",
                mimeType = "image/png"
            )
        }
    }

    suspend fun importAudioFromUri(
        context: Context,
        noteId: String,
        sourceUri: Uri
    ): Result<NoteAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = noteMediaDir(context, noteId)
            val rawName = resolveName(context, sourceUri) ?: "audio_${System.currentTimeMillis()}.m4a"
            val ext = rawName.substringAfterLast('.', "m4a").ifBlank { "m4a" }
            val dstFile = File(dir, "audio_${System.currentTimeMillis()}.$ext")

            val input = context.contentResolver.openInputStream(sourceUri)
                ?: error("No se pudo abrir el archivo de audio.")
            input.use { ins ->
                FileOutputStream(dstFile).use { out -> ins.copyTo(out) }
            }

            val duration = readDurationMs(dstFile.absolutePath)
            val mime = context.contentResolver.getType(sourceUri) ?: "audio/mp4"
            NoteAttachment(
                id = UUID.randomUUID().toString(),
                kind = NoteAttachmentKind.AUDIO,
                localPath = dstFile.absolutePath,
                displayName = rawName,
                mimeType = mime,
                durationMs = duration
            )
        }
    }

    fun readDurationMs(path: String): Long {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(path)
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun resolveName(context: Context, uri: Uri): String? {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val v = c.getString(idx)
                            if (!v.isNullOrBlank()) return v
                        }
                    }
                }
        }
        return uri.lastPathSegment
    }
}

class NoteAudioController(private val scope: CoroutineScope) {
    private var recorder: MediaRecorder? = null
    private var currentRecordFile: File? = null
    private var recordStartedAtMs: Long = 0L

    private var player: MediaPlayer? = null
    private var tickerJob: Job? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _playingAttachmentId = MutableStateFlow<String?>(null)
    val playingAttachmentId: StateFlow<String?> = _playingAttachmentId.asStateFlow()

    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    private val _playbackDurationMs = MutableStateFlow(0L)
    val playbackDurationMs: StateFlow<Long> = _playbackDurationMs.asStateFlow()

    fun startRecording(context: Context, noteId: String): Result<File> = runCatching {
        stopPlayback()
        releaseRecorder()
        val dir = File(context.filesDir, "NexoNotesMedia/$noteId").apply { mkdirs() }
        val file = File(dir, "voz_${System.currentTimeMillis()}.m4a")
        val mr = createPlatformRecorder(context)
        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44100)
            setAudioEncodingBitRate(96000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        currentRecordFile = file
        recordStartedAtMs = System.currentTimeMillis()
        _isRecording.value = true
        file
    }

    fun stopRecording(): Result<NoteAttachment> = runCatching {
        val mr = recorder ?: error("No hay ninguna grabación activa.")
        val file = currentRecordFile ?: error("Archivo de grabación no disponible.")
        runCatching { mr.stop() }
        releaseRecorder()
        _isRecording.value = false
        val fallbackDuration = (System.currentTimeMillis() - recordStartedAtMs).coerceAtLeast(300L)
        val duration = NoteMediaAndAudioEngine.readDurationMs(file.absolutePath)
            .takeIf { it > 0L } ?: fallbackDuration
        currentRecordFile = null
        NoteAttachment(
            id = UUID.randomUUID().toString(),
            kind = NoteAttachmentKind.AUDIO,
            localPath = file.absolutePath,
            displayName = "Nota de voz",
            mimeType = "audio/mp4",
            durationMs = duration
        )
    }

    fun togglePlay(attachment: NoteAttachment) {
        val currentlyPlaying = _playingAttachmentId.value
        if (currentlyPlaying == attachment.id) {
            stopPlayback()
            return
        }
        stopPlayback()
        val file = File(attachment.localPath)
        if (!file.exists()) return
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                start()
                setOnCompletionListener { stopPlayback() }
            }
            player = mp
            _playingAttachmentId.value = attachment.id
            _playbackDurationMs.value = mp.duration.toLong().coerceAtLeast(attachment.durationMs)
            _playbackPositionMs.value = 0L
            tickerJob?.cancel()
            tickerJob = scope.launch(Dispatchers.Main) {
                while (player != null && _playingAttachmentId.value == attachment.id) {
                    val cur = runCatching { player?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)
                    _playbackPositionMs.value = cur
                    delay(150)
                }
            }
        }.onFailure {
            stopPlayback()
        }
    }

    fun seekTo(ms: Long) {
        runCatching {
            player?.seekTo(ms.toInt().coerceAtLeast(0))
            _playbackPositionMs.value = ms
        }
    }

    fun stopPlayback() {
        tickerJob?.cancel()
        tickerJob = null
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        _playingAttachmentId.value = null
        _playbackPositionMs.value = 0L
    }

    fun releaseAll() {
        stopPlayback()
        releaseRecorder()
        _isRecording.value = false
    }

    private fun releaseRecorder() {
        runCatching { recorder?.release() }
        recorder = null
    }

    @Suppress("DEPRECATION")
    private fun createPlatformRecorder(context: Context): MediaRecorder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            MediaRecorder()
        }
    }
}

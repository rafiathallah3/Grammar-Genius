package com.dombagaming.grammargenius.util

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import java.util.Locale

class PronunciationPlayer(context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var ttsReady = false
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                ttsReady = true
            }
        }
    }

    fun speak(word: String, audioUrl: String?) {
        stopMediaPlayer()
        if (!audioUrl.isNullOrBlank()) {
            try {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    setDataSource(audioUrl)
                    setOnPreparedListener { it.start() }
                    setOnErrorListener { _, _, _ ->
                        speakWithTts(word)
                        true
                    }
                    prepareAsync()
                }
                mediaPlayer = player
                return
            } catch (_: Exception) {
                // Fall back to Android TTS
            }
        }
        speakWithTts(word)
    }

    private fun speakWithTts(word: String) {
        if (ttsReady) {
            tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "word_$word")
        }
    }

    private fun stopMediaPlayer() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun release() {
        stopMediaPlayer()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}

package com.dombagaming.grammargenius.ui.screens.image

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dombagaming.grammargenius.data.model.ImageAnalysisResult
import com.dombagaming.grammargenius.data.repository.GrammarRepository
import com.dombagaming.grammargenius.util.ImageUtils
import com.dombagaming.grammargenius.util.NormalizedCropRect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImageUiState(
    val imageUri: Uri? = null,
    val loading: Boolean = false,
    val cropping: Boolean = false,
    val cropperVisible: Boolean = false,
    val result: ImageAnalysisResult? = null,
    val error: String? = null
)

class ImageViewModel(
    private val repository: GrammarRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImageUiState())
    val uiState: StateFlow<ImageUiState> = _uiState.asStateFlow()

    fun onSharedImageReceived(uri: Uri) {
        _uiState.value = ImageUiState(imageUri = uri)
    }

    fun onImagePicked(uri: Uri) {
        _uiState.value = ImageUiState(imageUri = uri)
    }

    fun openCropper() {
        if (_uiState.value.imageUri != null) {
            _uiState.update { it.copy(cropperVisible = true) }
        }
    }

    fun closeCropper() {
        _uiState.update { it.copy(cropperVisible = false) }
    }

    fun applyCrop(context: Context, rect: NormalizedCropRect) {
        val currentUri = _uiState.value.imageUri ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(cropping = true) }
            val croppedUri = ImageUtils.cropAndSaveToCache(context, currentUri, rect)
            if (croppedUri != null) {
                _uiState.update {
                    it.copy(
                        imageUri = croppedUri,
                        cropping = false,
                        cropperVisible = false,
                        result = null,
                        error = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        cropping = false,
                        cropperVisible = false,
                        error = "Failed to crop image."
                    )
                }
            }
        }
    }

    fun analyzeCurrentImage(context: Context) {
        val currentUri = _uiState.value.imageUri ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null, result = null) }
            runCatching {
                val base64 = ImageUtils.encodeUriToBase64Jpeg(context, currentUri)
                repository.analyzeImage(base64)
            }.onSuccess { analysis ->
                _uiState.update { it.copy(loading = false, result = analysis) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        error = err.message ?: "Failed to analyze image."
                    )
                }
            }
        }
    }
}

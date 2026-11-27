package com.example.data.model

import android.graphics.Bitmap

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface ImageGenUiState {
    data object Idle : ImageGenUiState
    data object Loading : ImageGenUiState
    data class Success(
        val bitmap: Bitmap,
        val prompt: String,
        val modelLabel: String,
        val aspectRatio: AiAspectRatio,
        val imageSize: AiImageSize
    ) : ImageGenUiState
    data class Error(val message: String) : ImageGenUiState
}

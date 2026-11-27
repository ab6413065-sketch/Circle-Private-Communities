package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiAspectRatio
import com.example.data.model.AiImageModel
import com.example.data.model.AiImageSize
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val TAG = "AiImageRepository"

class AiImageRepository {

    suspend fun generateArtwork(
        prompt: String,
        modelChoice: AiImageModel,
        imageSize: AiImageSize,
        aspectRatio: AiAspectRatio
    ): Result<Bitmap> {
        val cleanedPrompt = prompt.trim()
        if (cleanedPrompt.length < 3) {
            return Result.failure(IllegalArgumentException("Please enter a prompt of at least 3 characters."))
        }

        val sdkAspectRatio = when (aspectRatio) {
            AiAspectRatio.RATIO_1_1 -> AspectRatio.SQUARE_1x1
            AiAspectRatio.RATIO_2_3 -> AspectRatio.PORTRAIT_2x3
            AiAspectRatio.RATIO_3_2 -> AspectRatio.LANDSCAPE_3x2
            AiAspectRatio.RATIO_3_4 -> AspectRatio.PORTRAIT_3x4
            AiAspectRatio.RATIO_4_3 -> AspectRatio.LANDSCAPE_4x3
            AiAspectRatio.RATIO_9_16 -> AspectRatio.PORTRAIT_9x16
            AiAspectRatio.RATIO_16_9 -> AspectRatio.LANDSCAPE_16x9
            AiAspectRatio.RATIO_21_9 -> AspectRatio.LANDSCAPE_21x9
        }
        val sdkImageSize = when (imageSize) {
            AiImageSize.SIZE_1K -> ImageSize.SIZE_1K
            AiImageSize.SIZE_2K -> ImageSize.SIZE_2K
            AiImageSize.SIZE_4K -> ImageSize.SIZE_4K
        }

        return try {
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(sdkAspectRatio)
                    .setImageSize(sdkImageSize)
                    .build()
            }
            val model = Firebase.ai.generativeModel(
                modelName = modelChoice.modelId,
                generationConfig = config
            )

            val bitmap = withTimeout(60_000L) {
                val response = model.generateContent(cleanedPrompt)
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                    ?.image
            }

            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(
                    IllegalStateException("No image was returned by ${modelChoice.displayName}. Try adjusting your prompt.")
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI image generation timed out", e)
            Result.failure(
                IllegalStateException("Image generation timed out after 60 seconds. Please try again.")
            )
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "AI image generation quota exceeded", e)
            Result.failure(
                IllegalStateException("Image generation quota reached. Note: Gemini image models require the Firebase Blaze plan.")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI image generation failed for ${modelChoice.modelId}", e)
            Result.failure(
                IllegalStateException(
                    e.localizedMessage ?: "Failed to generate image with ${modelChoice.displayName}."
                )
            )
        }
    }
}

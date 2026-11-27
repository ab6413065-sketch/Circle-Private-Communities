package com.example.core

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException

enum class OperationType { CREATE, UPDATE, DELETE, LIST, GET, WRITE }

data class FirestoreErrorInfo(
    val error: String,
    val operationType: OperationType,
    val path: String,
    val userId: String?,
    val email: String?
)

class FriendlyFirestoreException(
    val userMessage: String,
    val path: String,
    val operationType: OperationType,
    cause: Throwable
) : IllegalStateException(userMessage, cause)

fun handleFirestoreError(
    e: Exception,
    operationType: OperationType,
    path: String
): Exception {
    val user = Firebase.auth.currentUser
    val info = FirestoreErrorInfo(
        error = e.message ?: "Unknown Firestore error",
        operationType = operationType,
        path = path,
        userId = user?.uid,
        email = user?.email
    )
    Log.e("FirestoreError", "Operation=$operationType Path=$path Info=$info", e)
    if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        val friendly = friendlyPermissionMessage(path, user != null)
        return FriendlyFirestoreException(
            userMessage = friendly,
            path = path,
            operationType = operationType,
            cause = e
        )
    }
    return e
}

private fun friendlyPermissionMessage(path: String, signedIn: Boolean): String {
    if (!signedIn) {
        return "Please sign in with your Google account to continue."
    }
    return when {
        path.startsWith("privateChats") ->
            "You do not have permission to access this conversation. Only authorized participants can view or send messages here."
        path.startsWith("communities") && (path.contains("/messages") || path.contains("/posts") || path.contains("/members")) ->
            "You need to be an active member of this community to view or participate here."
        path.startsWith("communities") ->
            "You do not have permission to access or manage this community."
        path.startsWith("admin") || path.startsWith("superAdmins") ->
            "This area is restricted to verified application administrators."
        path.startsWith("socialPosts") || path.startsWith("stories") ->
            "This content is private or only visible to authorized friends."
        else ->
            "You do not have permission to perform this action right now. Your account may lack access or be restricted."
    }
}

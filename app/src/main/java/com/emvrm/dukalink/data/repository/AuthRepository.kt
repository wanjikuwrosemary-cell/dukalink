package com.emvrm.dukalink.data.repository

import com.emvrm.dukalink.model.BusinessSettings
import com.emvrm.dukalink.model.UserProfile
import com.emvrm.dukalink.util.AppSettings
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun register(email: String, password: String, businessName: String): Result<UserProfile> {
        return try {
            val user = auth.createUserWithEmailAndPassword(email, password).await().user
                ?: return Result.failure(IllegalStateException("We couldn't create your account. Please try again."))
            val profile = UserProfile(
                uid = user.uid,
                businessName = businessName,
                email = email,
                createdAt = System.currentTimeMillis()
            )

            try {
                firestore.collection("users").document(user.uid).set(profile).await()
                Result.success(profile)
            } catch (error: Exception) {
                val message = "Your account was created, but we couldn't save your business profile. Please try again."
                try {
                    user.delete().await()
                    auth.signOut()
                } catch (_: Exception) {
                    // Keep the profile-write failure clear; the new account may need a later profile retry.
                }
                Result.failure(IllegalStateException(message, error))
            }
        } catch (error: Exception) {
            Result.failure(friendlyFailure(error))
        }
    }

    suspend fun login(email: String, password: String): Result<Unit> = runFirebaseCall {
        auth.signInWithEmailAndPassword(email, password).await()
        Unit
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> = runFirebaseCall {
        auth.sendPasswordResetEmail(email).await()
        Unit
    }

    suspend fun logout(): Result<Unit> = runFirebaseCall {
        auth.signOut()
        Unit
    }

    fun currentUserId(): String? = auth.currentUser?.uid

    fun currentEmail(): String = auth.currentUser?.email.orEmpty()

    fun isLoggedIn(): Boolean = auth.currentUser != null

    suspend fun getBusinessName(): Result<String> = runFirebaseCall {
        val uid = currentUserId() ?: throw IllegalStateException("Please log in again to continue.")
        firestore.collection("users").document(uid).get().await().getString("businessName").orEmpty()
    }

    suspend fun getBusinessSettings(): Result<BusinessSettings> = runFirebaseCall {
        val uid = currentUserId() ?: throw IllegalStateException("Please log in again to continue.")
        val snapshot = firestore.collection("users").document(uid).get().await()
        val language = snapshot.getString("language")?.let { if (it == "sw") "sw" else "en" } ?: "en"
        val threshold = snapshot.getLong("lowStockThreshold")?.toInt() ?: 5
        val prefix = snapshot.getString("currencyPrefix")?.takeIf { it.isNotBlank() } ?: "KSh "
        BusinessSettings(
            businessName = snapshot.getString("businessName").orEmpty(),
            businessPhone = snapshot.getString("businessPhone").orEmpty(),
            lowStockThreshold = threshold,
            currencyPrefix = prefix,
            language = language
        )
    }

    suspend fun updateBusinessSettings(settings: BusinessSettings): Result<Unit> = runFirebaseCall {
        val uid = currentUserId() ?: throw IllegalStateException("Please log in again to continue.")
        firestore.collection("users").document(uid)
            .update(
                mapOf(
                    "businessName" to settings.businessName,
                    "businessPhone" to settings.businessPhone,
                    "lowStockThreshold" to settings.lowStockThreshold,
                    "currencyPrefix" to settings.currencyPrefix,
                    "language" to settings.language
                )
            )
            .await()
        AppSettings.update(settings)
        Unit
    }

    private suspend inline fun <T> runFirebaseCall(crossinline call: suspend () -> T): Result<T> =
        try {
            Result.success(call())
        } catch (error: Exception) {
            Result.failure(friendlyFailure(error))
        }

    private fun friendlyFailure(error: Exception): Exception {
        val message = when (error) {
            is FirebaseAuthUserCollisionException -> "An account already exists with this email. Try logging in."
            is FirebaseAuthWeakPasswordException -> "Choose a stronger password with at least 6 characters."
            is FirebaseAuthInvalidUserException -> when (error.errorCode) {
                "ERROR_USER_NOT_FOUND" -> "No account was found for this email."
                "ERROR_USER_DISABLED" -> "This account is disabled. Contact support for help."
                else -> "No account was found for this email."
            }
            is FirebaseAuthInvalidCredentialsException -> when (error.errorCode) {
                "ERROR_INVALID_EMAIL" -> "Enter a valid email address."
                else -> "Email or password is incorrect."
            }
            is FirebaseNetworkException -> "No internet connection. Check your connection and try again."
            is FirebaseTooManyRequestsException -> "Too many attempts. Wait a little and try again."
            is FirebaseFirestoreException -> when (error.code) {
                FirebaseFirestoreException.Code.UNAVAILABLE -> "No internet connection. Check your connection and try again."
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> "We couldn't save your profile. Check your account access and try again."
                else -> "We couldn't complete that request. Please try again."
            }
            else -> "We couldn't complete that request. Please try again."
        }
        return IllegalStateException(message, error)
    }
}

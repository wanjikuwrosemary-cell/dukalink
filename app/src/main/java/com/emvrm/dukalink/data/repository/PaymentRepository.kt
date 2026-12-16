package com.emvrm.dukalink.data.repository

import com.emvrm.dukalink.model.Payment
import com.emvrm.dukalink.model.PaymentMethod
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

class PaymentRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun getPaymentsForOrder(orderId: String): Result<List<Payment>> = try {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please log in again to continue.")
        val payments = firestore.collection("users").document(uid)
            .collection("payments")
            .whereEqualTo("orderId", orderId)
            .get()
            .await()
            .documents
            .map { it.toPayment() }
            .sortedByDescending { it.createdAt }
        Result.success(payments)
    } catch (error: Exception) {
        Result.failure(friendlyFailure(error))
    }

    suspend fun getPayments(): Result<List<Payment>> = try {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please log in again to continue.")
        val payments = firestore.collection("users").document(uid)
            .collection("payments")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .get()
            .await()
            .documents
            .map { it.toPayment() }
        Result.success(payments)
    } catch (error: Exception) {
        Result.failure(friendlyFailure(error))
    }

    private fun friendlyFailure(error: Exception): Exception {
        val message = when (error) {
            is IllegalStateException -> error.message ?: "Unable to load payments."
            is FirebaseNetworkException -> "No internet connection. Check your connection and try again."
            is FirebaseFirestoreException -> when (error.code) {
                FirebaseFirestoreException.Code.UNAVAILABLE -> "No internet connection. Check your connection and try again."
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> "You don't have access to payments. Please try again."
                else -> "Unable to load payments. Please try again."
            }
            else -> "Unable to load payments. Please try again."
        }
        return IllegalStateException(message, error)
    }
}

internal fun Payment.toFirestoreMap(): Map<String, Any?> = mapOf(
    "ownerId" to ownerId,
    "orderId" to orderId,
    "customerId" to customerId,
    "amount" to amount,
    "method" to method.name,
    "transactionCode" to transactionCode,
    "note" to note,
    "createdAt" to createdAt
)

internal fun DocumentSnapshot.toPayment(): Payment = Payment(
    id = id,
    ownerId = getString("ownerId").orEmpty(),
    orderId = getString("orderId").orEmpty(),
    customerId = getString("customerId"),
    amount = getDouble("amount") ?: 0.0,
    method = PaymentMethod.from(getString("method")),
    transactionCode = getString("transactionCode").orEmpty(),
    note = getString("note").orEmpty(),
    createdAt = getLong("createdAt") ?: 0L
)

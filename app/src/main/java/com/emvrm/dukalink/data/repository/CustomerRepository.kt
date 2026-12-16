package com.emvrm.dukalink.data.repository

import com.emvrm.dukalink.model.Customer
import com.emvrm.dukalink.model.CustomerDraft
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await

class CustomerRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun getCustomers(): Result<List<Customer>> = runFirebaseCall {
        val uid = requireUid()
        customersCollection(uid)
            .orderBy("name")
            .get()
            .await()
            .documents
            .map { it.toCustomer() }
    }

    suspend fun getCustomer(id: String): Result<Customer> = runFirebaseCall {
        val uid = requireUid()
        val snapshot = customersCollection(uid).document(id).get().await()
        if (!snapshot.exists()) throw IllegalStateException("This customer no longer exists.")
        snapshot.toCustomer()
    }

    suspend fun addCustomer(draft: CustomerDraft): Result<Customer> = runFirebaseCall {
        val uid = requireUid()
        val now = System.currentTimeMillis()
        val document = customersCollection(uid).document()
        val customer = draft.toCustomer(
            id = document.id,
            uid = uid,
            createdAt = now,
            updatedAt = now
        )
        document.set(customer.toMap()).await()
        customer
    }

    suspend fun updateCustomer(id: String, draft: CustomerDraft): Result<Customer> = runFirebaseCall {
        val uid = requireUid()
        val document = customersCollection(uid).document(id)
        val existing = document.get().await()
        if (!existing.exists()) throw IllegalStateException("This customer no longer exists.")
        val now = System.currentTimeMillis()
        val customer = draft.toCustomer(
            id = id,
            uid = uid,
            createdAt = existing.getLong("createdAt") ?: now,
            updatedAt = now
        )
        document.set(customer.toMap()).await()
        customer
    }

    suspend fun deleteCustomer(id: String): Result<Unit> = runFirebaseCall {
        val uid = requireUid()
        customersCollection(uid).document(id).delete().await()
        Unit
    }

    suspend fun adjustCredit(customerId: String, delta: Double): Result<Unit> = runFirebaseCall {
        val uid = requireUid()
        val document = customersCollection(uid).document(customerId)
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(document)
            if (!snapshot.exists()) throw IllegalStateException("This customer no longer exists.")
            val current = snapshot.getDouble("creditBalance") ?: 0.0
            val newBalance = (current + delta).coerceAtLeast(0.0)
            transaction.update(
                document,
                mapOf(
                    "creditBalance" to newBalance,
                    "updatedAt" to System.currentTimeMillis(),
                    "ownerId" to uid
                )
            )
            Unit
        }.await()
        Unit
    }

    private fun customersCollection(uid: String) =
        firestore.collection("users").document(uid).collection("customers")

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please log in again to continue.")

    private fun CustomerDraft.toCustomer(
        id: String,
        uid: String,
        createdAt: Long,
        updatedAt: Long
    ): Customer = Customer(
        id = id,
        ownerId = uid,
        name = name.trim(),
        phone = phone.trim(),
        email = email.trim(),
        notes = notes.trim(),
        creditBalance = creditBalance,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun Customer.toMap(): Map<String, Any> = mapOf(
        "ownerId" to ownerId,
        "name" to name,
        "phone" to phone,
        "email" to email,
        "notes" to notes,
        "creditBalance" to creditBalance,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt
    )

    private fun DocumentSnapshot.toCustomer(): Customer = Customer(
        id = id,
        ownerId = getString("ownerId").orEmpty(),
        name = getString("name").orEmpty(),
        phone = getString("phone").orEmpty(),
        email = getString("email").orEmpty(),
        notes = getString("notes").orEmpty(),
        creditBalance = getDouble("creditBalance") ?: 0.0,
        createdAt = getLong("createdAt") ?: 0L,
        updatedAt = getLong("updatedAt") ?: 0L
    )

    private suspend inline fun <T> runFirebaseCall(crossinline call: suspend () -> T): Result<T> =
        try {
            Result.success(call())
        } catch (error: Exception) {
            Result.failure(friendlyFailure(error))
        }

    private fun friendlyFailure(error: Exception): Exception {
        val message = when (error) {
            is IllegalStateException -> error.message ?: "We couldn't complete that request. Please try again."
            is FirebaseNetworkException -> "No internet connection. Check your connection and try again."
            is FirebaseFirestoreException -> when (error.code) {
                FirebaseFirestoreException.Code.UNAVAILABLE -> "No internet connection. Check your connection and try again."
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> "You don't have access to this customer. Please try again."
                else -> "We couldn't complete that request. Please try again."
            }
            else -> "We couldn't complete that request. Please try again."
        }
        return IllegalStateException(message, error)
    }
}

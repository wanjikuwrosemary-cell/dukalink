package com.emvrm.dukalink.data.repository

import com.emvrm.dukalink.model.Product
import com.emvrm.dukalink.model.ProductDraft
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await

class ProductRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun getProducts(): Result<List<Product>> = runFirebaseCall {
        val uid = requireUid()
        productsCollection(uid)
            .get()
            .await()
            .documents
            .map { it.toProduct() }
            .sortedBy { it.name.lowercase() }
    }

    suspend fun getProduct(id: String): Result<Product> = runFirebaseCall {
        val uid = requireUid()
        val snapshot = productsCollection(uid).document(id).get().await()
        if (!snapshot.exists()) throw IllegalStateException("This product no longer exists.")
        snapshot.toProduct()
    }

    suspend fun addProduct(draft: ProductDraft): Result<Product> = runFirebaseCall {
        val uid = requireUid()
        val now = System.currentTimeMillis()
        val document = productsCollection(uid).document()
        val product = draft.toProduct(
            id = document.id,
            uid = uid,
            createdAt = now,
            updatedAt = now
        )
        document.set(product.toMap()).await()
        product
    }

    suspend fun updateProduct(id: String, draft: ProductDraft): Result<Product> = runFirebaseCall {
        val uid = requireUid()
        val document = productsCollection(uid).document(id)
        val existing = document.get().await()
        if (!existing.exists()) throw IllegalStateException("This product no longer exists.")
        val now = System.currentTimeMillis()
        val product = draft.toProduct(
            id = id,
            uid = uid,
            createdAt = existing.getLong("createdAt") ?: now,
            updatedAt = now
        )
        document.set(product.toMap()).await()
        product
    }

    suspend fun deleteProduct(id: String): Result<Unit> = runFirebaseCall {
        val uid = requireUid()
        productsCollection(uid).document(id).delete().await()
        Unit
    }

    suspend fun adjustStock(id: String, delta: Int): Result<Int> = runFirebaseCall {
        val uid = requireUid()
        val document = productsCollection(uid).document(id)
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(document)
            if (!snapshot.exists()) throw IllegalStateException("This product no longer exists.")
            val current = snapshot.getLong("stock")?.toInt() ?: 0
            val newStock = current + delta
            if (newStock < 0) throw IllegalStateException("Stock cannot be less than 0.")
            transaction.update(
                document,
                mapOf(
                    "stock" to newStock,
                    "updatedAt" to System.currentTimeMillis(),
                    "ownerId" to uid
                )
            )
            newStock
        }.await()
    }

    private fun productsCollection(uid: String) =
        firestore.collection("users").document(uid).collection("products")

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please log in again to continue.")

    private fun ProductDraft.toProduct(
        id: String,
        uid: String,
        createdAt: Long,
        updatedAt: Long
    ): Product = Product(
        id = id,
        ownerId = uid,
        name = name.trim(),
        category = category.trim(),
        price = price,
        costPrice = costPrice,
        stock = stock,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun Product.toMap(): Map<String, Any?> = mapOf(
        "ownerId" to ownerId,
        "name" to name,
        "category" to category,
        "price" to price,
        "costPrice" to costPrice,
        "stock" to stock,
        "lowStockThreshold" to lowStockThreshold,
        "imageUrl" to imageUrl,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt
    )

    private fun DocumentSnapshot.toProduct(): Product = Product(
        id = id,
        ownerId = getString("ownerId").orEmpty(),
        name = getString("name").orEmpty(),
        category = getString("category").orEmpty(),
        price = getDouble("price") ?: 0.0,
        costPrice = getDouble("costPrice") ?: 0.0,
        stock = getLong("stock")?.toInt() ?: 0,
        lowStockThreshold = getLong("lowStockThreshold")?.toInt() ?: 5,
        imageUrl = getString("imageUrl").orEmpty(),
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
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> "You don't have access to products. Please try again."
                FirebaseFirestoreException.Code.NOT_FOUND -> "This product no longer exists."
                else -> "We couldn't complete that request. Please try again."
            }
            else -> "We couldn't complete that request. Please try again."
        }
        return IllegalStateException(message, error)
    }
}

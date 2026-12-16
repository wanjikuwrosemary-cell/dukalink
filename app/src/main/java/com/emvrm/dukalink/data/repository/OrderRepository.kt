package com.emvrm.dukalink.data.repository

import com.emvrm.dukalink.model.Order
import com.emvrm.dukalink.model.OrderDraft
import com.emvrm.dukalink.model.OrderItem
import com.emvrm.dukalink.model.OrderStatus
import com.emvrm.dukalink.model.Payment
import com.emvrm.dukalink.model.PaymentMethod
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

class OrderRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun getOrders(): Result<List<Order>> = runFirebaseCall {
        val uid = requireUid()
        ordersCollection(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .get()
            .await()
            .documents
            .map { it.toOrder() }
    }

    suspend fun getOrder(id: String): Result<Order> = runFirebaseCall {
        val uid = requireUid()
        val snapshot = ordersCollection(uid).document(id).get().await()
        if (!snapshot.exists()) throw IllegalStateException("This order no longer exists.")
        snapshot.toOrder()
    }

    suspend fun createOrder(draft: OrderDraft): Result<Order> = runFirebaseCall {
        val uid = requireUid()
        if (draft.items.isEmpty()) throw IllegalStateException("Add at least one product.")
        if (draft.discount < 0.0 || draft.amountPaid < 0.0) {
            throw IllegalStateException("Amounts cannot be negative.")
        }
        val subtotal = draft.items.sumOf { it.unitPrice * it.quantity }
        val total = (subtotal - draft.discount).coerceAtLeast(0.0)
        if (draft.amountPaid > total + 0.0001) {
            throw IllegalStateException("Amount paid cannot be more than the total.")
        }
        val paid = draft.amountPaid.coerceIn(0.0, total)
        val balance = (total - paid).coerceAtLeast(0.0)
        if (balance > 0.0001 && draft.customerId == null) {
            throw IllegalStateException("Choose a customer to track credit.")
        }
        val customerId = draft.customerId
        val now = System.currentTimeMillis()
        val orderRef = ordersCollection(uid).document()
        val paymentRef = paymentsCollection(uid).document()
        val status = when {
            balance <= 0.0001 -> OrderStatus.PAID
            paid > 0.0 -> OrderStatus.PARTIAL
            else -> OrderStatus.UNPAID
        }
        val order = Order(
            id = orderRef.id,
            ownerId = uid,
            customerId = customerId,
            customerName = draft.customerName.trim(),
            items = draft.items.map { it.copy(lineTotal = it.unitPrice * it.quantity) },
            subtotal = subtotal,
            discount = draft.discount,
            total = total,
            amountPaid = paid,
            balanceDue = balance,
            paymentMethod = draft.paymentMethod,
            status = status,
            note = draft.note.trim(),
            createdAt = now,
            updatedAt = now
        )

        firestore.runTransaction { transaction ->
            val quantities = draft.items
                .groupBy { it.productId }
                .mapValues { entry -> entry.value.sumOf { it.quantity } }

            for ((productId, quantity) in quantities) {
                val productRef = productsCollection(uid).document(productId)
                val snapshot = transaction.get(productRef)
                val fallbackName = draft.items.first { it.productId == productId }.productName
                if (!snapshot.exists()) {
                    throw IllegalStateException("This product no longer exists: $fallbackName.")
                }
                val name = snapshot.getString("name") ?: fallbackName
                val stock = snapshot.getLong("stock")?.toInt() ?: 0
                if (stock < quantity) {
                    throw IllegalStateException("Not enough stock for $name: $stock left")
                }
            }

            val customerRef = customerId?.let { customersCollection(uid).document(it) }
            val customerSnapshot = if (customerRef != null && balance > 0.0001) {
                transaction.get(customerRef)
            } else null
            if (customerRef != null && balance > 0.0001) {
                if (customerSnapshot == null || !customerSnapshot.exists()) {
                    throw IllegalStateException("This customer no longer exists.")
                }
            }

            for ((productId, quantity) in quantities) {
                val productRef = productsCollection(uid).document(productId)
                val snapshot = transaction.get(productRef)
                val stock = snapshot.getLong("stock")?.toInt() ?: 0
                transaction.update(productRef, mapOf("stock" to stock - quantity))
            }

            if (customerRef != null && customerSnapshot != null && balance > 0.0001) {
                val current = customerSnapshot.getDouble("creditBalance") ?: 0.0
                transaction.update(
                    customerRef,
                    mapOf(
                        "creditBalance" to current + balance,
                        "updatedAt" to now,
                        "ownerId" to uid
                    )
                )
            }

            transaction.set(orderRef, order.toFirestoreMap())

            if (paid > 0.0) {
                val payment = Payment(
                    id = paymentRef.id,
                    ownerId = uid,
                    orderId = orderRef.id,
                    customerId = customerId,
                    amount = paid,
                    method = draft.paymentMethod,
                    transactionCode = "",
                    note = "Payment at order",
                    createdAt = now
                )
                transaction.set(paymentRef, payment.toFirestoreMap())
            }
            Unit
        }.await()
        order
    }

    suspend fun updateOrder(id: String, draft: OrderDraft): Result<Order> = runFirebaseCall {
        val uid = requireUid()
        if (draft.items.isEmpty()) throw IllegalStateException("Add at least one product.")
        if (draft.discount < 0.0 || draft.amountPaid < 0.0) {
            throw IllegalStateException("Amounts cannot be negative.")
        }
        val subtotal = draft.items.sumOf { it.unitPrice * it.quantity }
        val total = (subtotal - draft.discount).coerceAtLeast(0.0)
        if (draft.amountPaid > total + 0.0001) {
            throw IllegalStateException("Amount paid cannot be more than the total.")
        }
        val paid = draft.amountPaid.coerceIn(0.0, total)
        val balance = (total - paid).coerceAtLeast(0.0)
        if (balance > 0.0001 && draft.customerId == null) {
            throw IllegalStateException("Choose a customer to track credit.")
        }
        val now = System.currentTimeMillis()
        val orderRef = ordersCollection(uid).document(id)

        firestore.runTransaction { transaction ->
            val existingSnapshot = transaction.get(orderRef)
            if (!existingSnapshot.exists()) throw IllegalStateException("This order no longer exists.")
            val existing = existingSnapshot.toOrder()
            val oldQuantities = existing.items
                .groupBy { it.productId }
                .mapValues { entry -> entry.value.sumOf { it.quantity } }
            val newQuantities = draft.items
                .groupBy { it.productId }
                .mapValues { entry -> entry.value.sumOf { it.quantity } }
            val productIds = (oldQuantities.keys + newQuantities.keys).distinct()

            val productSnapshots = productIds.associateWith { productId ->
                transaction.get(productsCollection(uid).document(productId))
            }

            val oldCustomerId = existing.customerId?.takeIf { existing.balanceDue > 0.0001 }
            val newCustomerId = draft.customerId?.takeIf { balance > 0.0001 }
            val customerIds = listOfNotNull(oldCustomerId, newCustomerId).distinct()
            val customerSnapshots = customerIds.associateWith { customerId ->
                transaction.get(customersCollection(uid).document(customerId))
            }

            for (productId in productIds) {
                val snapshot = productSnapshots.getValue(productId)
                val oldQty = oldQuantities[productId] ?: 0
                val newQty = newQuantities[productId] ?: 0
                val fallbackName = draft.items.firstOrNull { it.productId == productId }?.productName
                    ?: existing.items.firstOrNull { it.productId == productId }?.productName
                    ?: "product"
                if (!snapshot.exists()) {
                    if (newQty > 0) throw IllegalStateException("This product no longer exists: $fallbackName.")
                    continue
                }
                val name = snapshot.getString("name") ?: fallbackName
                val stock = snapshot.getLong("stock")?.toInt() ?: 0
                val available = stock + oldQty
                if (newQty > available) {
                    throw IllegalStateException("Not enough stock for $name: $available left")
                }
                transaction.update(
                    productsCollection(uid).document(productId),
                    mapOf("stock" to available - newQty)
                )
            }

            for (customerId in customerIds) {
                val snapshot = customerSnapshots.getValue(customerId)
                if (!snapshot.exists()) continue
                val current = snapshot.getDouble("creditBalance") ?: 0.0
                val added = if (customerId == newCustomerId) balance else 0.0
                val removed = if (customerId == oldCustomerId) existing.balanceDue else 0.0
                val updated = (current + added - removed).coerceAtLeast(0.0)
                transaction.update(
                    customersCollection(uid).document(customerId),
                    mapOf(
                        "creditBalance" to updated,
                        "updatedAt" to now,
                        "ownerId" to uid
                    )
                )
            }

            val updatedOrder = Order(
                id = id,
                ownerId = uid,
                customerId = draft.customerId,
                customerName = draft.customerName.trim(),
                items = draft.items.map { it.copy(lineTotal = it.unitPrice * it.quantity) },
                subtotal = subtotal,
                discount = draft.discount,
                total = total,
                amountPaid = paid,
                balanceDue = balance,
                paymentMethod = draft.paymentMethod,
                status = draftStatus(paid, total),
                note = draft.note.trim(),
                createdAt = existing.createdAt,
                updatedAt = now
            )
            transaction.set(orderRef, updatedOrder.toFirestoreMap())
            updatedOrder
        }.await()
    }

    suspend fun deleteOrder(id: String): Result<Unit> = runFirebaseCall {
        val uid = requireUid()
        val orderRef = ordersCollection(uid).document(id)
        val paymentRefs = paymentsCollection(uid)
            .whereEqualTo("orderId", id)
            .get()
            .await()
            .documents
            .map { it.reference }
        val now = System.currentTimeMillis()

        firestore.runTransaction { transaction ->
            val orderSnapshot = transaction.get(orderRef)
            if (!orderSnapshot.exists()) throw IllegalStateException("This order no longer exists.")
            val existing = orderSnapshot.toOrder()
            val quantities = existing.items
                .groupBy { it.productId }
                .mapValues { entry -> entry.value.sumOf { it.quantity } }

            for ((productId, quantity) in quantities) {
                val productRef = productsCollection(uid).document(productId)
                val snapshot = transaction.get(productRef)
                if (snapshot.exists()) {
                    val stock = snapshot.getLong("stock")?.toInt() ?: 0
                    transaction.update(productRef, mapOf("stock" to stock + quantity))
                }
            }

            val customerId = existing.customerId
            if (customerId != null && existing.balanceDue > 0.0001) {
                val customerRef = customersCollection(uid).document(customerId)
                val customerSnapshot = transaction.get(customerRef)
                if (customerSnapshot.exists()) {
                    val current = customerSnapshot.getDouble("creditBalance") ?: 0.0
                    transaction.update(
                        customerRef,
                        mapOf(
                            "creditBalance" to (current - existing.balanceDue).coerceAtLeast(0.0),
                            "updatedAt" to now,
                            "ownerId" to uid
                        )
                    )
                }
            }

            transaction.delete(orderRef)
            for (paymentRef in paymentRefs) {
                transaction.delete(paymentRef)
            }
            Unit
        }.await()
        Unit
    }

    suspend fun recordPayment(
        orderId: String,
        amount: Double,
        method: PaymentMethod,
        transactionCode: String
    ): Result<Unit> = runFirebaseCall {
        val uid = requireUid()
        if (amount <= 0.0) throw IllegalStateException("Enter an amount greater than 0.")
        val orderRef = ordersCollection(uid).document(orderId)
        val paymentRef = paymentsCollection(uid).document()
        val now = System.currentTimeMillis()

        firestore.runTransaction { transaction ->
            val orderSnapshot = transaction.get(orderRef)
            if (!orderSnapshot.exists()) throw IllegalStateException("This order no longer exists.")
            val order = orderSnapshot.toOrder()
            if (order.balanceDue <= 0.0001) {
                throw IllegalStateException("This order is already fully paid.")
            }
            if (amount > order.balanceDue + 0.0001) {
                throw IllegalStateException("Amount is more than the balance due.")
            }

            val customerId = order.customerId
            val customerRef = if (customerId != null && order.balanceDue > 0.0001) {
                customersCollection(uid).document(customerId)
            } else null
            val customerSnapshot = customerRef?.let { transaction.get(it) }

            val payment = Payment(
                id = paymentRef.id,
                ownerId = uid,
                orderId = orderId,
                customerId = customerId,
                amount = amount,
                method = method,
                transactionCode = transactionCode.trim(),
                note = "",
                createdAt = now
            )
            transaction.set(paymentRef, payment.toFirestoreMap())

            val newPaid = order.amountPaid + amount
            val newBalance = (order.balanceDue - amount).coerceAtLeast(0.0)
            val newStatus = if (newBalance <= 0.0001) OrderStatus.PAID else OrderStatus.PARTIAL
            transaction.update(
                orderRef,
                mapOf(
                    "amountPaid" to newPaid,
                    "balanceDue" to newBalance,
                    "status" to newStatus.name,
                    "updatedAt" to now
                )
            )

            if (customerRef != null && customerSnapshot != null && customerSnapshot.exists()) {
                val current = customerSnapshot.getDouble("creditBalance") ?: 0.0
                transaction.update(
                    customerRef,
                    mapOf(
                        "creditBalance" to (current - amount).coerceAtLeast(0.0),
                        "updatedAt" to now,
                        "ownerId" to uid
                    )
                )
            }
            Unit
        }.await()
        Unit
    }

    suspend fun updateOrderStatus(orderId: String, status: OrderStatus): Result<Unit> = runFirebaseCall {
        val uid = requireUid()
        ordersCollection(uid).document(orderId)
            .update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to System.currentTimeMillis()
                )
            )
            .await()
        Unit
    }

    private fun draftStatus(paid: Double, total: Double): OrderStatus = when {
        paid >= total - 0.0001 -> OrderStatus.PAID
        paid > 0.0 -> OrderStatus.PARTIAL
        else -> OrderStatus.UNPAID
    }

    private fun ordersCollection(uid: String) =
        firestore.collection("users").document(uid).collection("orders")

    private fun paymentsCollection(uid: String) =
        firestore.collection("users").document(uid).collection("payments")

    private fun productsCollection(uid: String) =
        firestore.collection("users").document(uid).collection("products")

    private fun customersCollection(uid: String) =
        firestore.collection("users").document(uid).collection("customers")

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please log in again to continue.")

    private fun Order.toFirestoreMap(): Map<String, Any?> = mapOf(
        "ownerId" to ownerId,
        "customerId" to customerId,
        "customerName" to customerName,
        "items" to items.map { item ->
            mapOf(
                "productId" to item.productId,
                "productName" to item.productName,
                "unitPrice" to item.unitPrice,
                "quantity" to item.quantity,
                "lineTotal" to item.lineTotal
            )
        },
        "subtotal" to subtotal,
        "discount" to discount,
        "total" to total,
        "amountPaid" to amountPaid,
        "balanceDue" to balanceDue,
        "paymentMethod" to paymentMethod.name,
        "status" to status.name,
        "note" to note,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt
    )

    private fun DocumentSnapshot.toOrder(): Order {
        val parsedItems = (get("items") as? List<*>)
            ?.mapNotNull { raw ->
                val map = raw as? Map<*, *> ?: return@mapNotNull null
                val unitPrice = (map["unitPrice"] as? Number)?.toDouble() ?: 0.0
                val quantity = (map["quantity"] as? Number)?.toInt() ?: 0
                OrderItem(
                    productId = map["productId"] as? String ?: "",
                    productName = map["productName"] as? String ?: "",
                    unitPrice = unitPrice,
                    quantity = quantity,
                    lineTotal = (map["lineTotal"] as? Number)?.toDouble() ?: unitPrice * quantity
                )
            }
            ?: emptyList()
        return Order(
            id = id,
            ownerId = getString("ownerId").orEmpty(),
            customerId = getString("customerId"),
            customerName = getString("customerName").orEmpty(),
            items = parsedItems,
            subtotal = getDouble("subtotal") ?: 0.0,
            discount = getDouble("discount") ?: 0.0,
            total = getDouble("total") ?: 0.0,
            amountPaid = getDouble("amountPaid") ?: 0.0,
            balanceDue = getDouble("balanceDue") ?: 0.0,
            paymentMethod = PaymentMethod.from(getString("paymentMethod")),
            status = OrderStatus.from(getString("status")),
            note = getString("note").orEmpty(),
            createdAt = getLong("createdAt") ?: 0L,
            updatedAt = getLong("updatedAt") ?: 0L
        )
    }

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
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> "You don't have access to orders. Please try again."
                FirebaseFirestoreException.Code.NOT_FOUND -> "This order no longer exists."
                else -> "We couldn't complete that request. Please try again."
            }
            else -> "We couldn't complete that request. Please try again."
        }
        return IllegalStateException(message, error)
    }
}

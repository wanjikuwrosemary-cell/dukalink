package com.emvrm.dukalink.data.service

data class MpesaTransaction(
    val transactionCode: String,
    val message: String
)

interface MpesaService {
    suspend fun initiatePayment(
        phone: String,
        amount: Double,
        accountReference: String
    ): Result<MpesaTransaction>
}

class StubMpesaService : MpesaService {
    override suspend fun initiatePayment(
        phone: String,
        amount: Double,
        accountReference: String
    ): Result<MpesaTransaction> {
        // TODO(M-Pesa): Replace this stub with a real STK Push through a secure backend.
        // No keys and no network call are used in this stub.
        val code = "STUB" + (System.currentTimeMillis() % 1_000_000).toString().padStart(6, '0')
        return Result.success(
            MpesaTransaction(
                transactionCode = code,
                message = "Payment recorded with stub M-Pesa code $code."
            )
        )
    }
}

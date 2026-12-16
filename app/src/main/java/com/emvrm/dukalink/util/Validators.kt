package com.emvrm.dukalink.util

object Validators {
    fun isValidEmail(email: String): Boolean {
        return android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
    }

    fun isValidPassword(password: String): Boolean {
        return password.length >= 6
    }

    fun isValidKenyanPhone(phone: String): Boolean {
        val cleaned = phone.trim()
        val regex = Regex("^(?:07|01)\\d{8}$|^\\+254[17]\\d{8}$")
        return regex.matches(cleaned)
    }

    fun isValidCustomerPhone(phone: String): Boolean {
        val cleaned = phone.trim().replace(" ", "").replace("-", "")
        if (cleaned.isEmpty()) return false
        val regex = Regex("^(?:\\+254|0)?\\d{9,12}$")
        return regex.matches(cleaned)
    }

    fun isValidPrice(price: Double): Boolean {
        return price > 0.0
    }

    fun isValidStock(stock: Int): Boolean {
        return stock >= 0
    }
}

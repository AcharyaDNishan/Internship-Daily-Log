package com.nishan.shubhampowerconnect.data

sealed class AuthResult {
    data class Success(val uid: String, val isNewUser: Boolean) : AuthResult()
    data class CodeSent(val verificationId: String) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

interface AuthRepository {
    fun getCurrentUserUid(): String?
    fun isUserLoggedIn(): Boolean
    fun signOut()
    suspend fun verifyOtp(verificationId: String, code: String): AuthResult
}

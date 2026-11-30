package com.nishan.shubhampowerconnect.data

import android.app.Activity
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

class FirebaseAuthRepositoryImpl(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AuthRepository {

    override fun getCurrentUserUid(): String? {
        return auth.currentUser?.uid
    }

    override fun isUserLoggedIn(): Boolean {
        return auth.currentUser != null
    }

    override fun signOut() {
        auth.signOut()
    }

    fun sendOtp(
        phoneNumber: String,
        activity: Activity
    ): Flow<AuthResult> = callbackFlow {
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phoneNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    auth.signInWithCredential(credential)
                        .addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                val user = auth.currentUser
                                val isNewUser = task.result?.additionalUserInfo?.isNewUser == true
                                trySend(AuthResult.Success(user?.uid ?: "", isNewUser))
                            } else {
                                trySend(AuthResult.Error(task.exception?.message ?: "Verification failed"))
                            }
                            close()
                        }
                }

                override fun onVerificationFailed(e: FirebaseException) {
                    trySend(AuthResult.Error(e.message ?: "Verification failed"))
                    close()
                }

                override fun onCodeSent(
                    verificationId: String,
                    token: PhoneAuthProvider.ForceResendingToken
                ) {
                    trySend(AuthResult.CodeSent(verificationId))
                }
            })
            .build()

        PhoneAuthProvider.verifyPhoneNumber(options)
        awaitClose {}
    }

    override suspend fun verifyOtp(verificationId: String, code: String): AuthResult {
        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, code)
            val authResult = auth.signInWithCredential(credential).await()
            val user = authResult.user
            val isNewUser = authResult.additionalUserInfo?.isNewUser == true
            if (user != null) {
                AuthResult.Success(user.uid, isNewUser)
            } else {
                AuthResult.Error("Sign in failed")
            }
        } catch (e: Exception) {
            AuthResult.Error(e.message ?: "Invalid OTP")
        }
    }
}

package com.nishan.shubhampowerconnect.data

import com.nishan.shubhampowerconnect.model.User
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    suspend fun getUserProfile(uid: String): User?
    suspend fun saveUserProfile(user: User): Boolean
    suspend fun checkVatExists(vatNumber: String): Boolean
    suspend fun checkPhoneExists(phoneNumber: String): Boolean
    fun observeAllCustomers(): Flow<List<User>>
}

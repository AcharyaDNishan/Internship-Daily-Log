package com.nishan.shubhampowerconnect

/** Repository for the admin panel's user and admin list. */
object AdminUsersRepository {
    suspend fun listUsers(adminUid: String): AppResult<List<AdminUserRow>> =
        appResultOf("Could not load the users.") {
            listUsersForAdmin(adminUid)
        }
}

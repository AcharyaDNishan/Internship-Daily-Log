package com.nishan.shubhampowerconnect

/** Repository for company members, company lists and the company blacklist. */
object CompanyRepository {
    suspend fun listCompanyMembers(company: String): AppResult<List<CompanyMember>> =
        appResultOf("Could not load the people for this company.") {
            com.nishan.shubhampowerconnect.listCompanyMembers(company)
        }

    suspend fun loadBlacklistStatus(uid: String): AppResult<CompanyBlacklistStatus?> =
        appResultOf("Could not check the company status.") {
            com.nishan.shubhampowerconnect.loadCompanyBlacklist(uid)
        }

    suspend fun listCompanies(adminUid: String): AppResult<List<CompanyRow>> =
        appResultOf("Could not load the companies.") {
            com.nishan.shubhampowerconnect.listCompanies(adminUid)
        }

    suspend fun blacklistCompany(
        adminUid: String,
        company: String,
        reason: String,
    ): AppResult<Unit> = appResultOf("Could not blacklist the company.") {
        com.nishan.shubhampowerconnect.blacklistCompany(adminUid, company, reason)
    }

    suspend fun liftBlacklist(adminUid: String, company: String): AppResult<Unit> =
        appResultOf("Could not remove the blacklist.") {
            com.nishan.shubhampowerconnect.liftCompanyBlacklist(adminUid, company)
        }
}

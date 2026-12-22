package com.nishan.shubhampowerconnect

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppResultTest {

    @Test
    fun successKeepsTheValue() {
        val result: AppResult<Int> = AppResult.Success(7)

        assertTrue(result.isSuccess)
        assertEquals(7, result.getOrNull())
        assertEquals(7, result.getOrDefault(0))
        assertNull(result.errorOrNull)
        assertNull(result.errorMessageOrNull)
    }

    @Test
    fun failureKeepsTheError() {
        val error = AppError(AppErrorKind.NOT_FOUND, "Product not found")
        val result: AppResult<Int> = AppResult.Failure(error)

        assertTrue(result.isFailure)
        assertNull(result.getOrNull())
        assertEquals(0, result.getOrDefault(0))
        assertEquals(error, result.errorOrNull)
        assertEquals("Product not found", result.errorMessageOrNull)
    }

    @Test
    fun mapChangesOnlySuccessfulValues() {
        val mapped = AppResult.Success("abc").map { it.length }
        assertEquals(3, mapped.getOrNull())

        val error = AppError(AppErrorKind.NETWORK, "Could not reach the server.")
        val failed: AppResult<String> = AppResult.Failure(error)
        assertEquals(error, failed.map { it.length }.errorOrNull)
    }

    @Test
    fun appResultOfTurnsThrownErrorsIntoFailure() = runBlocking {
        val result = appResultOf("Could not save the product.") {
            throw IllegalStateException("Could not save the product.")
        }

        assertTrue(result.isFailure)
        assertEquals("Could not save the product.", result.errorOrNull?.message)
        assertEquals(AppErrorKind.UNKNOWN, result.errorOrNull?.kind)
    }

    @Test
    fun appResultOfUsesFallbackWhenThereIsNoMessage() = runBlocking {
        val result = appResultOf("Could not load the brand.") {
            throw IllegalStateException()
        }

        assertEquals("Could not load the brand.", result.errorOrNull?.message)
    }

    @Test
    fun errorsAreClassifiedByTheirMessage() {
        assertEquals(
            AppErrorKind.VALIDATION,
            classifyAppError("VAT number must be exactly 9 digits."),
        )
        assertEquals(
            AppErrorKind.AUTH,
            classifyAppError("Invalid phone number or password."),
        )
        assertEquals(
            AppErrorKind.PERMISSION,
            classifyAppError("Only an active admin can perform this action."),
        )
        assertEquals(
            AppErrorKind.NOT_FOUND,
            classifyAppError("Product not found."),
        )
        assertEquals(
            AppErrorKind.CONFLICT,
            classifyAppError("That phone number is already registered."),
        )
        assertEquals(
            AppErrorKind.NETWORK,
            classifyAppError("Could not reach the account database. Please try again."),
        )
        assertEquals(
            AppErrorKind.SERVER,
            classifyAppError("Internal server error."),
        )
        assertEquals(
            AppErrorKind.UNKNOWN,
            classifyAppError("Something went wrong."),
        )
    }

    @Test
    fun thrownAppExceptionKeepsItsError() {
        val error = AppError(AppErrorKind.PERMISSION, "Admin only")
        val fromException = AppError.from(AppException(error), "fallback")

        assertEquals(error, fromException)
    }

    @Test
    fun validationErrorIsAMarkedFailure() {
        val error = AppError.validation("Please enter your password")

        assertEquals(AppErrorKind.VALIDATION, error.kind)
        assertEquals("Please enter your password", error.message)
    }

    @Test
    fun readableErrorKeepsSafeDatabaseMessage() {
        val raw = "{\"code\":\"P0001\",\"details\":null,\"hint\":null,\"message\":\"Product not found.\"}"

        assertEquals("Product not found.", readableError(IllegalStateException(raw), "fallback"))
    }

    @Test
    fun readableErrorDoesNotExposeDatabasePassword() {
        val fromJson = "{\"message\":\"connection failed: password=supersecret user=postgres\"}"
        val fromDriver = "FATAL: password authentication failed for user \"postgres\" jdbc:postgresql://db:5432/app?password=supersecret"

        assertEquals("fallback", readableError(IllegalStateException(fromJson), "fallback"))
        assertEquals("fallback", readableError(IllegalStateException(fromDriver), "fallback"))
    }

    @Test
    fun readableErrorUsesFallbackForHtmlAndRawNetworkErrors() {
        val html = "<html><body>500 Internal Server Error</body></html>"
        val network = "java.net.ConnectException: Failed to connect to 10.0.0.5:5432"

        assertEquals("fallback", readableError(IllegalStateException(html), "fallback"))
        assertEquals("fallback", readableError(IllegalStateException(network), "fallback"))
    }

    @Test
    fun safeErrorMessageRejectsInternalDatabaseDetail() {
        assertEquals(
            "fallback",
            safeErrorMessage("duplicate key value violates unique constraint \"users_phone_number_key\"", "fallback"),
        )
        assertEquals(
            "Something went wrong. Please try again.",
            readableError(IllegalStateException(), "Something went wrong. Please try again."),
        )
    }
}

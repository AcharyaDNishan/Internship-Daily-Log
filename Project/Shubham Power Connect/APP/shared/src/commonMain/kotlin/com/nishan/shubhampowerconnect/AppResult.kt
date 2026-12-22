package com.nishan.shubhampowerconnect

import kotlinx.coroutines.CancellationException

/**
 * Shared failure handling for every screen.
 *
 * Repositories return [AppResult] instead of throwing raw exceptions. A failure
 * carries an [AppError] with a kind the UI can check and a message it can show.
 * Screens read the message the same way for every failure:
 *
 * ```
 * when (val result = SomeRepository.load()) {
 *     is AppResult.Success -> use(result.value)
 *     is AppResult.Failure -> errorMessage = result.error.message
 * }
 * ```
 */

/** What kind of failure happened, so screens can react the same way. */
enum class AppErrorKind {
    /** A form value or input is not valid. */
    VALIDATION,

    /** The user must sign in again. */
    AUTH,

    /** The account is not allowed to do this. */
    PERMISSION,

    /** The requested row does not exist. */
    NOT_FOUND,

    /** The change conflicts with the current data. */
    CONFLICT,

    /** The device could not reach the server. */
    NETWORK,

    /** The server failed while handling the call. */
    SERVER,

    /** Anything else. */
    UNKNOWN,
}

/** One failure, with a [message] that is safe to show on a screen. */
data class AppError(
    val kind: AppErrorKind,
    val message: String,
    val cause: Throwable? = null,
) {
    companion object {
        /** Builds an error from any thrown exception. [fallback] is used when it has no message. */
        fun from(error: Throwable, fallback: String): AppError {
            if (error is AppException) return error.error
            val message = readableError(error, fallback)
            return AppError(kind = classifyAppError(message), message = message, cause = error)
        }

        /** A local check failure, for example a blank form field. */
        fun validation(message: String): AppError =
            AppError(kind = AppErrorKind.VALIDATION, message = message)
    }
}

/** Thrown by calls that still throw instead of returning [AppResult]. */
class AppException(val error: AppError) : Exception(error.message)

/** The result of a call that can fail: data on success, one [AppError] on failure. */
sealed interface AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>

    val isSuccess: Boolean get() = this is Success
    val isFailure: Boolean get() = this is Failure
}

/** The error of a failed result, or null on success. */
val AppResult<*>.errorOrNull: AppError?
    get() = (this as? AppResult.Failure)?.error

/** The readable message of a failed result, or null on success. */
val AppResult<*>.errorMessageOrNull: String?
    get() = errorOrNull?.message

/** The value of a successful result, or null on failure. */
fun <T> AppResult<T>.getOrNull(): T? = (this as? AppResult.Success)?.value

/** The value on success, or [default] on failure. */
fun <T> AppResult<T>.getOrDefault(default: T): T =
    (this as? AppResult.Success)?.value ?: default

/** Changes the value of a successful result; a failure passes through unchanged. */
inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(value))
    is AppResult.Failure -> this
}

inline fun <T> AppResult<T>.onSuccess(block: (T) -> Unit): AppResult<T> {
    if (this is AppResult.Success) block(value)
    return this
}

inline fun <T> AppResult<T>.onFailure(block: (AppError) -> Unit): AppResult<T> {
    if (this is AppResult.Failure) block(error)
    return this
}

/** Runs [block] and turns any failure into an [AppResult.Failure]. */
suspend fun <T> appResultOf(fallback: String, block: suspend () -> T): AppResult<T> =
    try {
        AppResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppResult.Failure(AppError.from(e, fallback))
    }

/** Classifies a readable error message into one [AppErrorKind]. */
internal fun classifyAppError(message: String): AppErrorKind {
    val text = message.lowercase()
    return when {
        text.contains("not allowed") ||
            text.contains("permission") ||
            text.contains("forbidden") ||
            text.contains("denied") ||
            text.contains("only an active admin") ||
            text.contains("admin only") ||
            text.contains("unauthorized role") -> AppErrorKind.PERMISSION

        text.contains("password") ||
            text.contains("login") ||
            text.contains("log in") ||
            text.contains("sign in") ||
            text.contains("session") ||
            text.contains("credentials") ||
            text.contains("token") ||
            text.contains("unauthorized") -> AppErrorKind.AUTH

        text.contains("already") ||
            text.contains("duplicate") ||
            text.contains("exists") ||
            text.contains("already used") -> AppErrorKind.CONFLICT

        text.contains("not found") ||
            text.contains("does not exist") ||
            text.contains("no longer available") ||
            text.contains("unknown") -> AppErrorKind.NOT_FOUND

        text.contains("connect") ||
            text.contains("network") ||
            text.contains("timeout") ||
            text.contains("timed out") ||
            text.contains("unreachable") ||
            text.contains("offline") ||
            text.contains("internet") ||
            text.contains("could not reach") ||
            text.contains("failed to reach") -> AppErrorKind.NETWORK

        text.contains("valid") ||
            text.contains("must be") ||
            text.contains("please enter") ||
            text.contains("required") ||
            text.contains("cannot be empty") ||
            text.contains("at least") ||
            text.contains("exactly") ||
            text.contains("enter a") ||
            text.contains("enter the") ||
            text.contains("enter your") ||
            text.contains("select a") -> AppErrorKind.VALIDATION

        text.contains("server") ||
            text.contains("internal") ||
            text.contains("database") ||
            text.contains("exception") ||
            text.contains(" 500") ||
            text.contains(" 502") ||
            text.contains(" 503") -> AppErrorKind.SERVER

        else -> AppErrorKind.UNKNOWN
    }
}

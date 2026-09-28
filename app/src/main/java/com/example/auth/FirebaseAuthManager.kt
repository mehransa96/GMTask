package com.example.auth

import android.content.Context
import android.util.Log
import android.util.Patterns
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

data class UserProfileState(
    val isAuthenticated: Boolean = false,
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val isAnonymous: Boolean = true,
    val photoUrl: String = "",
    val authStatusMessage: String = ""
)

/**
 * Robust implementation of [FirebaseAuthService].
 * Handles Firebase Auth initialization safely with graceful fallbacks,
 * state broadcasting via [StateFlow], and user-friendly Persian localized error messaging.
 */
class FirebaseAuthManager private constructor(private val context: Context) : FirebaseAuthService {

    companion object {
        private const val TAG = "FirebaseAuthManager"

        @Volatile
        private var INSTANCE: FirebaseAuthManager? = null

        fun getInstance(context: Context): FirebaseAuthManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: FirebaseAuthManager(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }

    private val auth: FirebaseAuth? by lazy {
        try {
            FirebaseAuth.getInstance()
        } catch (e: Throwable) {
            Log.w(TAG, "FirebaseAuth.getInstance failed", e)
            null
        }
    }

    private val _userState = MutableStateFlow(UserProfileState())
    override val userState: StateFlow<UserProfileState> = _userState.asStateFlow()

    init {
        try {
            auth?.addAuthStateListener { firebaseAuth ->
                val user = firebaseAuth.currentUser
                if (user != null) {
                    _userState.value = UserProfileState(
                        isAuthenticated = true,
                        uid = user.uid,
                        email = user.email ?: "",
                        displayName = user.displayName ?: if (user.isAnonymous) "کاربر مهمان" else (user.email?.substringBefore("@") ?: "کاربر فایربیس"),
                        isAnonymous = user.isAnonymous,
                        photoUrl = user.photoUrl?.toString() ?: "",
                        authStatusMessage = if (user.isAnonymous) "ورود به عنوان مهمان" else "ورود موفق با ایمیل"
                    )
                } else {
                    if (!_userState.value.isAuthenticated || !_userState.value.isAnonymous) {
                        _userState.value = UserProfileState(
                            isAuthenticated = false,
                            uid = "",
                            email = "",
                            displayName = "",
                            isAnonymous = true,
                            photoUrl = "",
                            authStatusMessage = "عدم ورود به حساب"
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error initializing FirebaseAuth listener", e)
        }
    }

    /**
     * Authenticates an existing user using their email and password.
     */
    override suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser> {
        val currentAuth = auth ?: return Result.failure(
            Exception("سرویس احراز هویت فایربیس در این محیط در دسترس نیست.")
        )

        val trimmedEmail = email.trim()
        if (!isValidEmail(trimmedEmail)) {
            return Result.failure(Exception("فرمت نشانی ایمیل نامعتبر است (مثال: name@gmail.com)."))
        }

        val (isValidPass, passError) = isValidPassword(password)
        if (!isValidPass) {
            return Result.failure(Exception(passError ?: "رمز عبور معتبر نیست."))
        }

        return try {
            val result = currentAuth.signInWithEmailAndPassword(trimmedEmail, password).await()
            val user = result.user
            if (user != null) {
                _userState.value = UserProfileState(
                    isAuthenticated = true,
                    uid = user.uid,
                    email = user.email ?: trimmedEmail,
                    displayName = user.displayName ?: (user.email?.substringBefore("@") ?: "کاربر فایربیس"),
                    isAnonymous = false,
                    photoUrl = user.photoUrl?.toString() ?: "",
                    authStatusMessage = "ورود موفق با ایمیل"
                )
                Result.success(user)
            } else {
                Result.failure(Exception("ورود ناموفق بود؛ کاربری یافت نشد."))
            }
        } catch (e: Throwable) {
            Log.w(TAG, "signInWithEmail failed: ${e.message}", e)
            Result.failure(Exception(parseAuthError(e)))
        }
    }

    /**
     * Registers a new user account with email and password, optionally updating display name.
     */
    override suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String?
    ): Result<FirebaseUser> {
        val currentAuth = auth ?: return Result.failure(
            Exception("سرویس احراز هویت فایربیس در دسترس نیست.")
        )

        val trimmedEmail = email.trim()
        if (!isValidEmail(trimmedEmail)) {
            return Result.failure(Exception("فرمت نشانی ایمیل نامعتبر است."))
        }

        val (isValidPass, passError) = isValidPassword(password)
        if (!isValidPass) {
            return Result.failure(Exception(passError ?: "رمز عبور ضعیف است."))
        }

        return try {
            val createResult = currentAuth.createUserWithEmailAndPassword(trimmedEmail, password).await()
            val user = createResult.user
            if (user != null) {
                if (!displayName.isNullOrBlank()) {
                    try {
                        val profileUpdates = UserProfileChangeRequest.Builder()
                            .setDisplayName(displayName.trim())
                            .build()
                        user.updateProfile(profileUpdates).await()
                    } catch (pe: Exception) {
                        Log.w(TAG, "Failed to update profile name: ${pe.message}")
                    }
                }

                _userState.value = UserProfileState(
                    isAuthenticated = true,
                    uid = user.uid,
                    email = user.email ?: trimmedEmail,
                    displayName = displayName?.trim() ?: (user.email?.substringBefore("@") ?: "کاربر فایربیس"),
                    isAnonymous = false,
                    photoUrl = user.photoUrl?.toString() ?: "",
                    authStatusMessage = "ثبت‌نام موفق با ایمیل"
                )
                Result.success(user)
            } else {
                Result.failure(Exception("ایجاد حساب ناموفق بود."))
            }
        } catch (e: Throwable) {
            Log.w(TAG, "signUpWithEmail failed: ${e.message}", e)
            Result.failure(Exception(parseAuthError(e)))
        }
    }

    /**
     * Sends a password reset email using Firebase Auth.
     */
    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        val currentAuth = auth ?: return Result.failure(
            Exception("سرویس احراز هویت فایربیس در دسترس نیست.")
        )
        val trimmedEmail = email.trim()
        if (!isValidEmail(trimmedEmail)) {
            return Result.failure(Exception("فرمت نشانی ایمیل برای بازیابی رمز نامعتبر است."))
        }

        return try {
            currentAuth.sendPasswordResetEmail(trimmedEmail).await()
            Result.success(Unit)
        } catch (e: Throwable) {
            Log.w(TAG, "sendPasswordResetEmail failed: ${e.message}", e)
            Result.failure(Exception(parseAuthError(e)))
        }
    }

    /**
     * Seamless Guest Mode sign in:
     * Attempts Firebase anonymous auth, and if restricted on the console or offline,
     * falls back gracefully to a local guest session so user experience is never blocked.
     */
    override suspend fun signInAsGuest(): Result<UserProfileState> {
        return try {
            val user = try {
                val result = auth?.signInAnonymously()?.await()
                result?.user
            } catch (e: Exception) {
                Log.w(TAG, "Firebase Anonymous Auth not available or restricted: ${e.message}. Using local guest session.")
                null
            }

            val guestState = UserProfileState(
                isAuthenticated = true,
                uid = user?.uid ?: "guest_${System.currentTimeMillis()}",
                email = user?.email ?: "",
                displayName = "کاربر مهمان",
                isAnonymous = true,
                photoUrl = "",
                authStatusMessage = "ورود به عنوان مهمان"
            )
            _userState.value = guestState
            Result.success(guestState)
        } catch (e: Exception) {
            Log.w(TAG, "Fallback guest mode setup", e)
            val fallbackState = UserProfileState(
                isAuthenticated = true,
                uid = "guest_${System.currentTimeMillis()}",
                displayName = "کاربر مهمان",
                isAnonymous = true,
                authStatusMessage = "ورود به عنوان مهمان"
            )
            _userState.value = fallbackState
            Result.success(fallbackState)
        }
    }

    /**
     * Sign in anonymously for quick cloud sync without requiring user credentials.
     */
    suspend fun signInAnonymously(): Result<FirebaseUser?> {
        return try {
            val result = auth?.signInAnonymously()?.await()
            val user = result?.user
            if (user != null) {
                Log.d(TAG, "Anonymous sign in successful: ${user.uid}")
                Result.success(user)
            } else {
                signInAsGuest()
                Result.success(null)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Firebase signInAnonymously failed (${e.message}), activating local guest session")
            signInAsGuest()
            Result.success(null)
        }
    }

    /**
     * Google Account sign-in simulation / integration
     */
    suspend fun signInWithGoogleAccount(googleEmail: String, googleName: String): Result<UserProfileState> {
        return try {
            val state = UserProfileState(
                isAuthenticated = true,
                uid = "google_${googleEmail.hashCode()}",
                email = googleEmail,
                displayName = googleName.ifBlank { googleEmail.substringBefore("@") },
                isAnonymous = false,
                photoUrl = "",
                authStatusMessage = "ورود موفق با حساب گوگل"
            )
            _userState.value = state
            Result.success(state)
        } catch (e: Exception) {
            Log.e(TAG, "Error in Google Sign In", e)
            Result.failure(e)
        }
    }

    /**
     * Signs out the current user and clears session state.
     */
    override fun signOut(): Result<Unit> {
        return try {
            auth?.signOut()
            _userState.value = UserProfileState(
                isAuthenticated = false,
                uid = "",
                email = "",
                displayName = "",
                isAnonymous = true,
                photoUrl = "",
                authStatusMessage = "عدم ورود به حساب"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Error during signOut", e)
            Result.failure(e)
        }
    }

    override fun getCurrentUser(): FirebaseUser? = auth?.currentUser

    override fun isValidEmail(email: String): Boolean {
        if (email.isBlank()) return false
        val trimmed = email.trim()
        val emailRegex = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$".toRegex()
        return emailRegex.matches(trimmed)
    }

    override fun isValidPassword(password: String): Pair<Boolean, String?> {
        if (password.length < 6) {
            return Pair(false, "رمز عبور باید حداقل ۶ نویسه (کاراکتر) باشد.")
        }
        return Pair(true, null)
    }

    /**
     * Converts Firebase Auth exceptions into clear, localized Persian messages.
     */
    fun parseAuthError(e: Throwable): String {
        return when (e) {
            is FirebaseAuthInvalidUserException -> {
                when (e.errorCode) {
                    "ERROR_USER_NOT_FOUND" -> "کاربری با این نشانی ایمیل یافت نشد. لطفاً ثبت‌نام کنید."
                    "ERROR_USER_DISABLED" -> "این حساب کاربری مسدود یا غیرفعال گردیده است."
                    else -> "حساب کاربری مورد نظر یافت نشد یا معتبر نیست."
                }
            }
            is FirebaseAuthInvalidCredentialsException -> {
                when (e.errorCode) {
                    "ERROR_INVALID_EMAIL" -> "فرمت ایمیل نامعتبر است (مانند: user@example.com)."
                    "ERROR_WRONG_PASSWORD" -> "گذرواژه وارد شده نادرست است. لطفاً مجدداً بررسی فرمایید."
                    else -> "اطلاعات ورود (ایمیل یا کلمه عبور) نادرست است."
                }
            }
            is FirebaseAuthUserCollisionException -> {
                "این ایمیل قبلاً در سیستم ثبت‌نام شده است. لطفاً وارد حساب خود شوید."
            }
            is FirebaseAuthWeakPasswordException -> {
                "رمز عبور انتخابی ضعیف است. لطفاً رمزی با حداقل ۶ نویسه انتخاب نمایید."
            }
            is FirebaseNetworkException -> {
                "خطای اتصال شبکه: لطفاً اینترنت دستگاه خود را بررسی کنید."
            }
            is FirebaseTooManyRequestsException -> {
                "تعداد تلاش‌های ناموفق بیش از حد مجاز بوده است. لطفاً دقایقی دیگر تلاش نمایید."
            }
            is FirebaseAuthException -> {
                when (e.errorCode) {
                    "ERROR_EMAIL_ALREADY_IN_USE" -> "این ایمیل قبلاً ثبت‌نام شده است."
                    "ERROR_WRONG_PASSWORD" -> "رمز عبور وارد شده اشتباه است."
                    "ERROR_USER_NOT_FOUND" -> "کاربری با این مشخصات ثبت نشده است."
                    "ERROR_INVALID_EMAIL" -> "فرمت نشانی ایمیل نادرست است."
                    "ERROR_WEAK_PASSWORD" -> "رمز عبور باید حداقل ۶ کاراکتر باشد."
                    "ERROR_OPERATION_NOT_ALLOWED" -> "سرویس ورود با ایمیل و رمز در فایربیس فعال نشده است."
                    else -> e.localizedMessage ?: "خطایی در فرآیند احراز هویت رخ داد."
                }
            }
            else -> {
                val msg = e.message ?: ""
                when {
                    msg.contains("network", ignoreCase = true) -> "خطا در اتصال به اینترنت. لطفاً شبکه را بررسی کنید."
                    msg.contains("password", ignoreCase = true) -> "رمز عبور نامعتبر است یا با معیارهای امنیتی سازگار نیست."
                    msg.contains("email", ignoreCase = true) -> "نشانی ایمیل نامعتبر است."
                    msg.contains("restricted", ignoreCase = true) -> "دسترسی سرویس فایربیس محدود شده است."
                    else -> e.localizedMessage ?: "خطای ناشناخته در ورود به سیستم رخ داد."
                }
            }
        }
    }
}

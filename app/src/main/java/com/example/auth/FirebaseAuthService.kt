package com.example.auth

import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.StateFlow

/**
 * Service contract for Firebase Authentication operations.
 * Provides clean, robust methods for Email/Password sign-in, registration,
 * password reset, session management, and state observation.
 */
interface FirebaseAuthService {

    /**
     * Observable flow of the current authenticated user's profile state.
     */
    val userState: StateFlow<UserProfileState>

    /**
     * Helper function to retrieve the current FirebaseUser, or null if unauthenticated.
     */
    fun getCurrentUser(): FirebaseUser?

    /**
     * Signs in an existing user with email and password.
     */
    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser>

    /**
     * Registers a new user with email and password, and optionally sets display name.
     */
    suspend fun signUpWithEmail(email: String, password: String, displayName: String? = null): Result<FirebaseUser>

    /**
     * Sends a password reset email to the specified address.
     */
    suspend fun sendPasswordResetEmail(email: String): Result<Unit>

    /**
     * Signs in anonymously or falls back to guest mode for offline/restricted environments.
     */
    suspend fun signInAsGuest(): Result<UserProfileState>

    /**
     * Signs out the current user and clears session state.
     */
    fun signOut(): Result<Unit>

    /**
     * Validates an email address format.
     */
    fun isValidEmail(email: String): Boolean

    /**
     * Validates password criteria (minimum 6 characters).
     */
    fun isValidPassword(password: String): Pair<Boolean, String?>
}

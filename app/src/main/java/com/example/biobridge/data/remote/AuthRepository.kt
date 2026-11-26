package com.example.biobridge.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

class AuthRepository {
    private val tag = "AuthRepository"
    private val auth: FirebaseAuth = Firebase.auth

    companion object {
        const val GOOGLE_SERVER_CLIENT_ID = "96540946149-tnentn9dsi79c4tmdol7qinl5sr3nnbe.apps.googleusercontent.com"
    }

    private val _currentUser = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    init {
        auth.addAuthStateListener { firebaseAuth ->
            _currentUser.value = firebaseAuth.currentUser
        }
    }

    val currentUid: String
        get() = auth.currentUser?.uid ?: "guest_athlete_${android.os.Build.DEVICE.take(6)}"

    val isAnonymous: Boolean
        get() = auth.currentUser?.isAnonymous ?: true

    val email: String?
        get() = auth.currentUser?.email

    val displayName: String?
        get() = auth.currentUser?.displayName

    suspend fun ensureAuthenticated(): FirebaseUser? {
        val current = auth.currentUser
        if (current != null) {
            _currentUser.value = current
            return current
        }
        return try {
            val result = auth.signInAnonymously().await()
            _currentUser.value = result.user
            Log.d(tag, "Signed in anonymously in Guest Mode: ${result.user?.uid}")
            result.user
        } catch (e: Exception) {
            Log.w(tag, "Anonymous sign in deferred (offline or simulator): ${e.message}")
            null
        }
    }

    private fun findActivity(context: Context): Activity? {
        var current = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    suspend fun signInWithGoogle(context: Context): Result<FirebaseUser> {
        val activity = findActivity(context)
            ?: return Result.failure(IllegalStateException("No valid Activity context found"))

        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(GOOGLE_SERVER_CLIENT_ID)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(request = request, context = activity)

            val credential = result.credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val idToken = googleIdTokenCredential.idToken
                val authCredential = GoogleAuthProvider.getCredential(idToken, null)

                val user = linkOrSignInWithCredential(authCredential)
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Unsupported credential type: ${credential.type}"))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.d(tag, "User cancelled Google Sign-In")
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(tag, "Google Sign-In failed", e)
            Result.failure(e)
        }
    }

    suspend fun linkOrSignInWithCredential(credential: com.google.firebase.auth.AuthCredential): FirebaseUser {
        val current = auth.currentUser
        return if (current != null && current.isAnonymous) {
            try {
                // Link current anonymous guest session to preserve Firestore constraint vectors & plans
                val linkResult = current.linkWithCredential(credential).await()
                Log.d(tag, "Guest account successfully linked: ${linkResult.user?.uid}")
                _currentUser.value = linkResult.user
                linkResult.user ?: current
            } catch (collision: FirebaseAuthUserCollisionException) {
                // Existing account already exists; cleanly fallback to direct sign-in
                Log.w(tag, "Account collision detected; falling back cleanly to sign in: ${collision.message}")
                val signInResult = auth.signInWithCredential(credential).await()
                _currentUser.value = signInResult.user
                signInResult.user ?: current
            }
        } else {
            val signInResult = auth.signInWithCredential(credential).await()
            _currentUser.value = signInResult.user
            signInResult.user ?: auth.currentUser!!
        }
    }

    suspend fun createAccountWithEmail(email: String, pass: String): Result<FirebaseUser> {
        return try {
            val current = auth.currentUser
            val user = if (current != null && current.isAnonymous) {
                try {
                    val credential = EmailAuthProvider.getCredential(email, pass)
                    val linkResult = current.linkWithCredential(credential).await()
                    Log.d(tag, "Guest linked to email account: ${linkResult.user?.uid}")
                    linkResult.user ?: current
                } catch (collision: FirebaseAuthUserCollisionException) {
                    return Result.failure(IllegalStateException("Account already exists with this email. Please tap 'Log In'."))
                }
            } else {
                val createResult = auth.createUserWithEmailAndPassword(email, pass).await()
                createResult.user ?: auth.currentUser!!
            }
            _currentUser.value = user
            Result.success(user)
        } catch (e: Exception) {
            Log.e(tag, "Email account creation failed", e)
            Result.failure(e)
        }
    }

    suspend fun signInWithEmail(email: String, pass: String): Result<FirebaseUser> {
        return try {
            val result = auth.signInWithEmailAndPassword(email, pass).await()
            _currentUser.value = result.user
            Result.success(result.user ?: auth.currentUser!!)
        } catch (e: Exception) {
            Log.e(tag, "Email log in failed", e)
            Result.failure(e)
        }
    }

    suspend fun signOut(): Boolean {
        return try {
            auth.signOut()
            _currentUser.value = null
            ensureAuthenticated()
            true
        } catch (e: Exception) {
            Log.e(tag, "Sign out exception", e)
            false
        }
    }
}

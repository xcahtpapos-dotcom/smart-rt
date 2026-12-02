package com.example.data.auth

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.remote.FirestoreDesaRepository
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Helper for Firebase authentication operations:
 * - Email / Name / Phone + Password sign-in (with exact-key login_aliases lookup)
 * - Phone + Password registration
 * - Session inspection and sign-out
 */
object AuthService {
    private const val TAG = "AuthService"
    private const val SYNTHETIC_EMAIL_DOMAIN = "warga.desaukir.id"

    fun currentUid(): String? = try {
        Firebase.auth.currentUser?.uid
    } catch (e: Exception) {
        Log.w(TAG, "Unable to read Firebase current user: ${e.message}")
        null
    }

    fun buildSyntheticEmail(phone: String): String {
        val digits = FirestoreDesaRepository.normalizePhoneDigits(phone)
        return "$digits@$SYNTHETIC_EMAIL_DOMAIN"
    }

    suspend fun registerWithPhoneAndPassword(
        fullName: String,
        phone: String,
        password: String
    ): Result<Unit> {
        val cleanName = fullName.trim().take(120)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Nama lengkap wajib diisi."))
        }
        val phoneDigits = FirestoreDesaRepository.normalizePhoneDigits(phone)
        if (phoneDigits.length < 8) {
            return Result.failure(IllegalArgumentException("Nomor HP tidak valid (minimal 8 digit)."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Kata sandi minimal 6 karakter."))
        }

        val syntheticEmail = "$phoneDigits@$SYNTHETIC_EMAIL_DOMAIN"
        return try {
            val authResult = Firebase.auth
                .createUserWithEmailAndPassword(syntheticEmail, password)
                .await()

            authResult.user?.let { user ->
                try {
                    user.updateProfile(
                        userProfileChangeRequest {
                            displayName = cleanName
                        }
                    ).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Non-fatal displayName update error: ${e.message}")
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapAuthExceptionToIndonesian(e, isRegistration = true), e))
        }
    }

    suspend fun signInWithIdentifierAndPassword(
        context: Context,
        identifier: String,
        password: String
    ): Result<Unit> {
        val rawId = identifier.trim()
        if (rawId.isBlank()) {
            return Result.failure(IllegalArgumentException("Masukkan email, nama lengkap, atau no. telepon."))
        }
        if (password.isBlank()) {
            return Result.failure(IllegalArgumentException("Kata sandi wajib diisi."))
        }

        val db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )

        val resolvedEmail: String = try {
            when {
                rawId.contains("@") -> rawId.lowercase()
                isPhoneIdentifier(rawId) -> {
                    val digits = FirestoreDesaRepository.normalizePhoneDigits(rawId)
                    if (digits.length < 6) {
                        return Result.failure(IllegalArgumentException("Format nomor telepon tidak valid."))
                    }
                    val aliasSnap = try {
                        db.collection("login_aliases").document("phone_$digits".take(128)).get().await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Phone alias lookup error: ${e.message}")
                        null
                    }
                    val aliasEmail = aliasSnap?.getString("authEmail")?.trim().orEmpty()
                    if (aliasEmail.isNotBlank()) aliasEmail else "$digits@$SYNTHETIC_EMAIL_DOMAIN"
                }
                else -> {
                    val slug = FirestoreDesaRepository.normalizeNameSlug(rawId)
                    if (slug.isBlank()) {
                        return Result.failure(IllegalArgumentException("Masukkan email, nama, atau nomor telepon yang valid."))
                    }
                    val aliasSnap = db.collection("login_aliases").document("name_$slug".take(128)).get().await()
                    val aliasEmail = aliasSnap.getString("authEmail")?.trim().orEmpty()
                    if (!aliasSnap.exists() || aliasEmail.isBlank()) {
                        return Result.failure(
                            IllegalStateException("Akun dengan nama \"$rawId\" tidak ditemukan. Coba gunakan No. HP atau email.")
                        )
                    }
                    aliasEmail
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed resolving login identifier", e)
            return Result.failure(
                IllegalStateException("Gagal memeriksa data akun. Periksa koneksi internet Anda.", e)
            )
        }

        return try {
            Firebase.auth.signInWithEmailAndPassword(resolvedEmail, password).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapAuthExceptionToIndonesian(e, isRegistration = false), e))
        }
    }

    private fun isPhoneIdentifier(raw: String): Boolean {
        val digits = raw.filter { it.isDigit() }
        return digits.length >= 6 && raw.matches(Regex("^[+0-9\\s()\\-]+$"))
    }

    private fun mapAuthExceptionToIndonesian(e: Exception, isRegistration: Boolean): String {
        return when (e) {
            is FirebaseAuthUserCollisionException ->
                "Nomor HP tersebut sudah terdaftar. Silakan masuk menggunakan kata sandi atau akun Google."
            is FirebaseAuthWeakPasswordException ->
                "Kata sandi terlalu lemah. Gunakan minimal 6 karakter."
            is FirebaseAuthInvalidUserException ->
                "Akun belum terdaftar. Silakan daftar terlebih dahulu atau masuk dengan Google."
            is FirebaseAuthInvalidCredentialsException -> {
                if (isRegistration) {
                    "Format nomor HP atau kata sandi tidak valid."
                } else {
                    "Kata sandi salah atau akun ini terdaftar via Google. Periksa sandi atau klik Masuk dengan Google."
                }
            }
            is FirebaseTooManyRequestsException ->
                "Terlalu banyak percobaan login. Silakan tunggu beberapa menit sebelum mencoba lagi."
            is FirebaseNetworkException ->
                "Koneksi internet bermasalah. Pastikan perangkat terhubung ke internet."
            is FirebaseAuthException -> when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Login Email/Password belum aktif di Firebase Console."
                else -> e.localizedMessage ?: "Autentikasi gagal (${e.errorCode})."
            }
            else -> e.localizedMessage ?: if (isRegistration) "Pendaftaran gagal." else "Gagal masuk ke akun."
        }
    }

    fun logout() {
        try {
            Firebase.auth.signOut()
        } catch (e: Exception) {
            Log.w(TAG, "Firebase signOut error: ${e.message}")
        }
    }
}

package com.tzerone.tznotes.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

sealed interface GoogleSignInResult {
    data class Success(val user: FirebaseUser) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data class Error(val message: String) : GoogleSignInResult
}

object GoogleAuthHelper {

    suspend fun signInWithGoogle(
        activity: Activity,
        firebaseAuth: FirebaseAuth?
    ): GoogleSignInResult {
        if (firebaseAuth == null) {
            return GoogleSignInResult.Error(
                "Firebase চালু করা যায়নি। অনুগ্রহ করে অ্যাপটি রিস্টার্ট করে আবার চেষ্টা করুন।"
            )
        }

        val webClientId = resolveWebClientId(activity)
        if (webClientId.isNullOrBlank()) {
            return GoogleSignInResult.Error(
                "Google Sign-In কনফিগার করা নেই (default_web_client_id পাওয়া যায়নি)।"
            )
        }

        val credentialManager = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val result = credentialManager.getCredential(
                context = activity,
                request = request
            )
            val credential = result.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return GoogleSignInResult.Error(
                    "Google থেকে সঠিক লগইন তথ্য পাওয়া যায়নি। আবার চেষ্টা করুন।"
                )
            }

            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val idToken = googleIdTokenCredential.idToken
            if (idToken.isBlank()) {
                return GoogleSignInResult.Error(
                    "Google ID token খালি পাওয়া গেছে। আবার চেষ্টা করুন।"
                )
            }

            val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user
            if (user != null) {
                GoogleSignInResult.Success(user)
            } else {
                GoogleSignInResult.Error("সাইন-ইন সম্পন্ন হয়নি। অনুগ্রহ করে আবার চেষ্টা করুন।")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInResult.Cancelled
        } catch (_: NoCredentialException) {
            GoogleSignInResult.Error(
                "এই ডিভাইসে কোনো Google account পাওয়া যায়নি। ফোনের Settings > Accounts-এ একটি Google account যোগ করে আবার চেষ্টা করুন।"
            )
        } catch (_: GetCredentialUnsupportedException) {
            GoogleSignInResult.Error(
                "এই ডিভাইসে Google Credential Manager সাপোর্ট করছে না বা Google Play Services আপডেট করা নেই।"
            )
        } catch (_: GetCredentialProviderConfigurationException) {
            GoogleSignInResult.Error(
                "Google Sign-In কনফিগারেশনে সমস্যা হয়েছে (SHA-1/SHA-256 বা Web client ID যাচাই করুন)।"
            )
        } catch (_: GetCredentialInterruptedException) {
            GoogleSignInResult.Error(
                "সাইন-ইন প্রক্রিয়া মাঝপথে থেমে গেছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
            )
        } catch (e: GoogleIdTokenParsingException) {
            GoogleSignInResult.Error(
                "Google লগইন ডেটা পড়া যায়নি। অনুগ্রহ করে আবার চেষ্টা করুন।"
            )
        } catch (e: GetCredentialException) {
            GoogleSignInResult.Error(mapCredentialExceptionMessage(e))
        } catch (_: FirebaseNetworkException) {
            GoogleSignInResult.Error(
                "ইন্টারনেট সংযোগের সমস্যার কারণে সাইন-ইন করা যায়নি। নেটওয়ার্ক পরীক্ষা করে আবার চেষ্টা করুন।"
            )
        } catch (e: FirebaseAuthException) {
            GoogleSignInResult.Error(
                "Firebase সাইন-ইন ব্যর্থ হয়েছে (${e.errorCode})। আবার চেষ্টা করুন।"
            )
        } catch (_: Exception) {
            GoogleSignInResult.Error(
                "সাইন-ইন করতে সমস্যা হয়েছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
            )
        }
    }

    suspend fun clearCredentialState(context: Context) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Best-effort credential cache reset
        }
    }

    @SuppressLint("DiscouragedApi")
    private fun resolveWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId == 0) return null
        return runCatching { context.getString(resId) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    private fun mapCredentialExceptionMessage(e: GetCredentialException): String {
        val raw = e.message.orEmpty().lowercase()
        return when {
            "network" in raw || "connection" in raw || "timeout" in raw || "16:" in raw || "7:" in raw ->
                "ইন্টারনেট সংযোগ নেই বা নেটওয়ার্ক ধীর। ইন্টারনেট পরীক্ষা করে আবার চেষ্টা করুন।"
            "developer_error" in raw || "10:" in raw || "28444" in raw ->
                "অ্যাপের SHA-1/SHA-256 বা Web client ID সঠিক নয়। Firebase কনফিগারেশন যাচাই করুন।"
            "canceled" in raw || "cancelled" in raw ->
                "সাইন-ইন বাতিল করা হয়েছে।"
            else ->
                "Google সাইন-ইন ব্যর্থ হয়েছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

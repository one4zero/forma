package com.trenapp.data.sync

import com.trenapp.i18n.t
import android.app.Activity
import android.content.Context
import android.util.Base64
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.trenapp.BuildConfig
import kotlinx.coroutines.CancellationException

/** Системное окно «Войти через Google». Пароль видит только Google. */
object GoogleSignIn {
    sealed interface Result {
        data class Token(val value: String) : Result
        data object Cancelled : Result
        data class Failed(val message: String) : Result
    }

    suspend fun ask(activity: Activity, webClientId: String): Result {
        if (BuildConfig.CLOUD_TEST.isNotEmpty()) return Result.Token(testToken())
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
            .build()
        return try {
            val c = CredentialManager.create(activity).getCredential(activity, request).credential
            if (c is CustomCredential && c.type in TYPES) {
                Result.Token(GoogleIdTokenCredential.createFrom(c.data).idToken)
            } else {
                Result.Failed(t("Google не передал вход. Попробуйте ещё раз"))
            }
        } catch (_: GetCredentialCancellationException) {
            Result.Cancelled
        } catch (_: NoCredentialException) {
            Result.Failed(t("На телефоне нет аккаунта Google. Добавьте его в настройках телефона"))
        } catch (_: GetCredentialException) {
            Result.Failed(t("Вход через Google не открылся. Проверьте интернет и сервисы Google Play"))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Битый ответ сервисов Google: библиотека бросает его мимо своих исключений.
            Result.Failed(t("Вход через Google не открылся. Проверьте интернет и сервисы Google Play"))
        }
    }

    /** Чтобы в следующий раз Google снова спросил, какой аккаунт взять. */
    suspend fun forget(context: Context) {
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
    }

    private val TYPES = setOf(
        GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
        GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL,
    )

    /** Вход для эмулятора Firebase: он принимает токены без подписи, настоящий сервер — нет. */
    private fun testToken(): String {
        fun part(s: String) = Base64.encodeToString(s.toByteArray(), Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        return part("""{"alg":"none","typ":"JWT"}""") + "." +
            part("""{"iss":"https://accounts.google.com","aud":"test","sub":"test","email":"test@example.com","email_verified":true,"iat":1700000000,"exp":4000000000}""") + "."
    }
}

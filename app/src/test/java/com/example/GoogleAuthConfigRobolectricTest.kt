package com.example

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.os.CancellationSignal
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CreateCredentialRequest
import androidx.credentials.CreateCredentialResponse
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.PrepareGetCredentialResponse
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialException
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.configuredGoogleClientId
import com.example.data.firebase.currentFirebaseUserOrNull
import com.example.data.firebase.hasDefaultFirebaseApp
import com.example.data.firebase.isGoogleSignInConfigured
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.signOutGoogle
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleAuthConfigRobolectricTest {

    @Before
    fun clearFirebaseAppsBefore() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        FirebaseApp.getApps(context).toList().forEach { it.delete() }
    }

    @After
    fun clearFirebaseAppsAfter() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        FirebaseApp.getApps(context).toList().forEach { it.delete() }
    }

    @Suppress("DEPRECATION")
    private fun wrapWithMissingClientId(base: Context): Context {
        val missingRes = object : Resources(
            base.resources.assets,
            base.resources.displayMetrics,
            base.resources.configuration
        ) {
            override fun getIdentifier(name: String?, defType: String?, defPackage: String?): Int {
                return if (name == "default_web_client_id" && defType == "string") 0
                else super.getIdentifier(name, defType, defPackage)
            }
        }
        return object : ContextWrapper(base) {
            override fun getResources(): Resources = missingRes
        }
    }

    private fun failIfInvokedCredentialManager(): CredentialManager = object : CredentialManager {
        override fun getCredentialAsync(
            context: Context,
            request: GetCredentialRequest,
            cancellationSignal: CancellationSignal?,
            executor: Executor,
            callback: CredentialManagerCallback<GetCredentialResponse, GetCredentialException>
        ) = fail("getCredentialAsync must not be invoked when unconfigured")

        override fun getCredentialAsync(
            context: Context,
            pendingGetCredentialHandle: PrepareGetCredentialResponse.PendingGetCredentialHandle,
            cancellationSignal: CancellationSignal?,
            executor: Executor,
            callback: CredentialManagerCallback<GetCredentialResponse, GetCredentialException>
        ) = fail("getCredentialAsync must not be invoked when unconfigured")

        override fun prepareGetCredentialAsync(
            request: GetCredentialRequest,
            cancellationSignal: CancellationSignal?,
            executor: Executor,
            callback: CredentialManagerCallback<PrepareGetCredentialResponse, GetCredentialException>
        ) = fail("prepareGetCredentialAsync must not be invoked when unconfigured")

        override fun createCredentialAsync(
            context: Context,
            request: CreateCredentialRequest,
            cancellationSignal: CancellationSignal?,
            executor: Executor,
            callback: CredentialManagerCallback<CreateCredentialResponse, CreateCredentialException>
        ) = fail("createCredentialAsync must not be invoked when unconfigured")

        override fun clearCredentialStateAsync(
            request: ClearCredentialStateRequest,
            cancellationSignal: CancellationSignal?,
            executor: Executor,
            callback: CredentialManagerCallback<Void?, ClearCredentialException>
        ) {
            callback.onResult(null)
        }

        override fun createSettingsPendingIntent(): PendingIntent {
            error("Not used in unit test")
        }
    }

    @Test
    fun missingFirebaseAppAndClientIdDisablesGoogleSignInSafely() {
        val context = wrapWithMissingClientId(ApplicationProvider.getApplicationContext())
        assertFalse(hasDefaultFirebaseApp(context))
        assertNull(currentFirebaseUserOrNull(context))
        assertNull(configuredGoogleClientId(context))
        assertFalse(isGoogleSignInConfigured(context))
    }

    @Test
    fun manualGoogleSignInFailsClosedWithoutConfiguration() = runTest {
        val activity = Robolectric.buildActivity(Activity::class.java).get()
        val wrapped = wrapWithMissingClientId(activity)

        var errorMessage: String? = null
        var succeeded = false
        var cancelled = false

        onGoogleSignInClicked(
            context = wrapped,
            credentialManager = failIfInvokedCredentialManager(),
            onAuthSuccess = { succeeded = true },
            onAuthError = { errorMessage = it },
            scope = this,
            onAuthCancelled = { cancelled = true }
        )

        assertFalse(succeeded)
        assertFalse(cancelled)
        assertEquals("Google Sign-In ist nicht konfiguriert.", errorMessage)
    }

    @Test
    fun autoSignInFailsClosedWithoutConfiguration() = runTest {
        val activity = Robolectric.buildActivity(Activity::class.java).get()
        val wrapped = wrapWithMissingClientId(activity)

        var unauthenticated = false
        var succeeded = false

        attemptAutoSignIn(
            context = wrapped,
            credentialManager = failIfInvokedCredentialManager(),
            onAuthSuccess = { succeeded = true },
            onUnauthenticated = { unauthenticated = true },
            scope = this
        )

        assertFalse(succeeded)
        assertTrue(unauthenticated)
    }

    @Test
    fun signOutCompletesSafelyWhenFirebaseAppIsAbsent() = runTest {
        var completed = false

        signOutGoogle(
            credentialManager = failIfInvokedCredentialManager(),
            scope = this,
            onSignOutComplete = { completed = true }
        )
        testScheduler.advanceUntilIdle()

        assertTrue(completed)
    }
}

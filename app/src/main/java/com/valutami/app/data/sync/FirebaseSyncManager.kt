package com.valutami.app.data.sync

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.valutami.app.BuildConfig
import com.valutami.app.data.local.UserPreferencesRepository
import com.valutami.app.data.local.ValutaMiDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

data class CloudSyncState(
    val isFirebaseConfigured: Boolean = false,
    val isSignedIn: Boolean = false,
    val userDisplayName: String? = null,
    val userEmail: String? = null,
    val isSyncing: Boolean = false,
    val lastSyncMillis: Long = 0L,
    /** The data on this phone was synced with a different account: the student decides whether to merge. */
    val needsAccountConfirmation: Boolean = false,
    val statusMessage: String = OFFLINE_MESSAGE
)

private const val OFFLINE_MESSAGE = "Non ancora disponibile in questa versione. I tuoi dati restano sul telefono."

data class SyncResult(
    val success: Boolean,
    val pushedCount: Int = 0,
    val pulledCount: Int = 0,
    val message: String,
    /** False when trying again later cannot help, for instance without signing in. */
    val canRetry: Boolean = true
)

class FirebaseSyncManager(
    private val context: Context,
    private val dao: ValutaMiDao,
    private val prefs: UserPreferencesRepository,
    /** Called after records arrived from another device: reminders and widgets must follow. */
    private val onRemoteChanges: suspend () -> Unit = {}
) {
    private val syncMutex = Mutex()
    private val _state = MutableStateFlow(CloudSyncState())
    val state: StateFlow<CloudSyncState> = _state.asStateFlow()

    val isAvailable: Boolean
        get() = BuildConfig.FIREBASE_ENABLED && runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    init {
        refreshAuthState()
    }

    private fun auth(): FirebaseAuth? = if (isAvailable) FirebaseAuth.getInstance() else null
    private fun firestore(): FirebaseFirestore? =
        if (isAvailable) FirebaseFirestore.getInstance() else null

    fun refreshAuthState(lastSyncMillis: Long = _state.value.lastSyncMillis) {
        val user = runCatching { auth()?.currentUser }.getOrNull()
        _state.value = CloudSyncState(
            isFirebaseConfigured = isAvailable,
            isSignedIn = user != null,
            userDisplayName = user?.displayName,
            userEmail = user?.email,
            lastSyncMillis = lastSyncMillis,
            statusMessage = when {
                !isAvailable -> OFFLINE_MESSAGE
                user == null -> "Accedi con Google per ritrovare i tuoi dati su ogni telefono."
                else -> "Connesso come ${user.displayName ?: user.email ?: "utente Google"}"
            }
        )
    }

    suspend fun signInWithGoogle(activity: Activity): Result<FirebaseUser> {
        val firebaseAuth = auth()
        if (firebaseAuth == null || BuildConfig.GOOGLE_WEB_CLIENT_ID.isEmpty()) return Result.failure(IllegalStateException(OFFLINE_MESSAGE))
        return try {
            val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val credential = CredentialManager.create(activity).getCredential(activity, request).credential
            check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) { "unexpected credential" }
            val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
            val user = firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await().user
                ?: return Result.failure(IllegalStateException("Accesso non riuscito. Riprova."))
            refreshAuthState()
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(friendlyError(e), e))
        }
    }

    suspend fun signOut() {
        auth()?.signOut()
        // Next time Google asks again which account to use.
        if (isAvailable) runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
        refreshAuthState()
    }

    /** [mergeAccounts] is the student's answer when the phone holds data of another account. */
    suspend fun syncNow(mergeAccounts: Boolean = false): SyncResult = syncMutex.withLock {
        val db = firestore() ?: return SyncResult(false, message = OFFLINE_MESSAGE, canRetry = false)
        val user = auth()?.currentUser
            ?: return SyncResult(false, message = "Accedi con Google per sincronizzare.", canRetry = false)

        val saved = prefs.syncCursor()
        val otherAccount = saved.accountId != null && saved.accountId != user.uid
        if (otherAccount && !mergeAccounts) {
            val message = "Su questo telefono ci sono dati sincronizzati con un altro account."
            _state.value = _state.value.copy(needsAccountConfirmation = true, statusMessage = message)
            return SyncResult(false, message = message, canRetry = false)
        }
        _state.value = _state.value.copy(isSyncing = true, needsAccountConfirmation = false, statusMessage = "Sincronizzo…")
        try {
            if (otherAccount) dao.requeueEverything()
            val startCursor = if (saved.accountId == user.uid) saved.cursor else 0L
            prefs.setSyncCursor(user.uid, startCursor)
            val outcome = SyncEngine(dao, FirestoreRecordStore(db, user.uid)).sync(startCursor)
            prefs.setSyncCursor(user.uid, outcome.cursor)
            val now = System.currentTimeMillis()
            prefs.setLastCloudSync(now)
            if (outcome.pulled > 0) onRemoteChanges()
            val message = when {
                outcome.unreadable > 0 -> "Alcuni dati arrivano da una versione più recente: aggiorna ValutaMi per vederli."
                outcome.tooLarge > 0 -> "Sincronizzato, tranne ${outcome.tooLarge} elementi con note troppo lunghe."
                outcome.pushed + outcome.pulled == 0 -> "Tutto già aggiornato."
                else -> "Sincronizzato: ${outcome.pushed} inviati, ${outcome.pulled} ricevuti."
            }
            _state.value = _state.value.copy(isSyncing = false, lastSyncMillis = now, statusMessage = message)
            SyncResult(true, outcome.pushed, outcome.pulled, message)
        } catch (e: CancellationException) {
            _state.value = _state.value.copy(isSyncing = false)
            throw e
        } catch (e: Exception) {
            val message = friendlyError(e)
            _state.value = _state.value.copy(isSyncing = false, statusMessage = message)
            SyncResult(false, message = message, canRetry = !isPermanent(e))
        }
    }

    /** Deletes the cloud copy and the account. The data on this phone stays. */
    suspend fun deleteCloudAccount(): SyncResult = syncMutex.withLock {
        val db = firestore() ?: return SyncResult(false, message = OFFLINE_MESSAGE, canRetry = false)
        val user = auth()?.currentUser ?: return SyncResult(false, message = "Accedi prima con Google.", canRetry = false)
        try {
            FirestoreRecordStore(db, user.uid).deleteEverything()
            dao.requeueEverything()
            prefs.clearSyncCursor()
            user.delete().await()
            signOut()
            SyncResult(true, message = "Copia online e account eliminati. I dati sul telefono sono rimasti.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            signOut()
            SyncResult(false, message = "Copia online eliminata. Per eliminare anche l'account, accedi di nuovo e ripeti.", canRetry = false)
        } catch (e: Exception) {
            SyncResult(false, message = friendlyError(e))
        }
    }

    private fun isPermanent(e: Exception) = e is FirebaseFirestoreException &&
        e.code in setOf(FirebaseFirestoreException.Code.PERMISSION_DENIED, FirebaseFirestoreException.Code.INVALID_ARGUMENT, FirebaseFirestoreException.Code.UNAUTHENTICATED)

    private fun friendlyError(e: Exception): String = when {
        e is FirebaseNetworkException ||
            (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE) ->
            "Sei offline: riprovo appena torna la connessione."
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAUTHENTICATED -> "Accesso scaduto: accedi di nuovo con Google."
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> "Servizio pieno per oggi: riprovo più tardi."
        e is GetCredentialCancellationException -> "Accesso annullato."
        e is NoCredentialException -> "Aggiungi prima un account Google nelle impostazioni del telefono."
        e is GetCredentialProviderConfigurationException -> "Su questo telefono mancano i servizi Google, necessari per l'accesso."
        else -> "Qualcosa non ha funzionato. I tuoi dati sul telefono sono al sicuro, riprova più tardi."
    }
}

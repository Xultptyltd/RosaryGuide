package app.rosaryguide.android.di

import app.rosaryguide.core.data.auth.AuthBackend
import app.rosaryguide.core.data.auth.AuthResult
import app.rosaryguide.core.data.auth.AuthUser
import app.rosaryguide.core.data.sync.AccountRemote
import app.rosaryguide.core.data.sync.MetaDocument
import app.rosaryguide.core.data.sync.Registration
import app.rosaryguide.core.data.sync.RemoteDocument
import app.rosaryguide.core.data.sync.RemoteError
import app.rosaryguide.core.data.sync.RemoteIntentions

/** In-memory AuthBackend for instrumented tests. Never talks to Google or Firebase. */
class FakeAuthBackend : AuthBackend {
    override val isConfigured: Boolean = true
    override var currentUser: AuthUser? = null
    var nextSignIn: AuthResult = AuthResult.Success(AuthUser("uid-test", "google.com", "Test User"))
    var nextReauth: AuthResult? = null
    var nextDelete: AuthResult? = null
    var signOuts = 0
    private val listeners = mutableListOf<(AuthUser?) -> Unit>()

    override fun addAuthStateListener(onChange: (AuthUser?) -> Unit): () -> Unit {
        listeners += onChange
        return { listeners.remove(onChange) }
    }

    private fun publish(user: AuthUser?) {
        currentUser = user
        listeners.toList().forEach { it(user) }
    }

    override suspend fun signInWithGoogle(): AuthResult {
        val result = nextSignIn
        if (result is AuthResult.Success) publish(result.user)
        return result
    }

    override suspend fun reauthenticateWithGoogle(): AuthResult =
        nextReauth ?: currentUser?.let { AuthResult.Success(it) } ?: AuthResult.Failure("No account is signed in")

    override suspend fun deleteCurrentUser(): AuthResult {
        nextDelete?.let { return it }
        val user = currentUser ?: return AuthResult.Failure("No account is signed in")
        publish(null)
        return AuthResult.Success(user)
    }

    override suspend fun signOut() {
        signOuts += 1
        publish(null)
    }

    fun reset() {
        nextSignIn = AuthResult.Success(AuthUser("uid-test", "google.com", "Test User"))
        nextReauth = null
        nextDelete = null
        signOuts = 0
        publish(null)
    }
}

/** In-memory Firestore stand-in. Documents stay on the test process; no network. */
class FakeAccountRemote : AccountRemote {
    val docs = mutableMapOf<String, Map<String, Any?>>()
    private val docListeners = mutableMapOf<String, MutableList<(Result<RemoteDocument>) -> Unit>>()
    private val intentionListeners = mutableMapOf<String, MutableList<(Result<RemoteIntentions>) -> Unit>>()

    fun metaPath(uid: String, d: MetaDocument) = "users/$uid/meta/${d.id}"
    fun intentionPath(uid: String, id: String) = "users/$uid/intentions/$id"

    override fun listen(uid: String, document: MetaDocument, onResult: (Result<RemoteDocument>) -> Unit): Registration {
        val path = metaPath(uid, document)
        docListeners.getOrPut(path) { mutableListOf() } += onResult
        onResult(Result.success(RemoteDocument(docs[path], isFromCache = false)))
        return Registration { docListeners[path]?.remove(onResult) }
    }

    override fun write(uid: String, document: MetaDocument, data: Map<String, Any>, onError: (RemoteError) -> Unit) {
        val path = metaPath(uid, document)
        docs[path] = data
    }

    override suspend fun delete(uid: String, document: MetaDocument) {
        docs.remove(metaPath(uid, document))
    }

    override fun listenIntentions(uid: String, onResult: (Result<RemoteIntentions>) -> Unit): Registration {
        intentionListeners.getOrPut(uid) { mutableListOf() } += onResult
        onResult(Result.success(intentionSnapshot(uid)))
        return Registration { intentionListeners[uid]?.remove(onResult) }
    }

    private fun intentionSnapshot(uid: String): RemoteIntentions {
        val prefix = "users/$uid/intentions/"
        val items = docs.filterKeys { it.startsWith(prefix) }.map { (k, v) -> k.removePrefix(prefix) to v }
        return RemoteIntentions(items, items.map { it.first }.toSet(), isFromCache = false)
    }

    override suspend fun upsertIntention(uid: String, id: String, data: Map<String, Any>) {
        docs[intentionPath(uid, id)] = data
    }

    override suspend fun deleteIntention(uid: String, id: String) {
        docs.remove(intentionPath(uid, id))
    }

    override suspend fun deleteAllIntentions(uid: String) {
        docs.keys.filter { it.startsWith("users/$uid/intentions/") }.forEach { docs.remove(it) }
    }

    override suspend fun clearLocalCache() {
        docs.clear()
    }

    fun reset() {
        docs.clear()
        docListeners.clear()
        intentionListeners.clear()
    }
}

package com.example.firebase

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ToolBoxCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    fun observeProfile(userId: String): Flow<UserWorkspaceProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for profile stream." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserWorkspaceProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    fun observeSavedResults(userId: String): Flow<List<SavedToolResult>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for saved results stream." }
        val path = "users/$uid/savedResults"
        emitAll(
            db.collection("users").document(uid).collection("savedResults")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedToolResult::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        darkModeEnabled: Boolean,
        recentToolIds: List<String>,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user profile write." }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().ifBlank { "ToolBoxHub User" }.take(100)
                val safeRecent = recentToolIds
                    .map { it.trim().take(80) }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(12)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "darkModeEnabled" to darkModeEnabled,
                    "recentToolIds" to safeRecent,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDarkMode(userId: String, darkModeEnabled: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user update." }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "darkModeEnabled" to darkModeEnabled,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRecentTools(userId: String, recentToolIds: List<String>): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user update." }
            val bounded = recentToolIds
                .map { it.trim().take(80) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(12)
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "recentToolIds" to bounded,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveToolResult(
        userId: String,
        toolRouteId: String,
        toolTitle: String,
        title: String,
        content: String,
    ): Result<String> {
        var docPath = "users/$userId/savedResults"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanRouteId = toolRouteId.trim().take(80)
            val cleanToolTitle = toolTitle.trim().take(100)
            val cleanTitle = title.trim().ifBlank { cleanToolTitle }.take(140)
            val cleanContent = content.trim().take(20_000)

            require(cleanRouteId.isNotEmpty()) { "Tool ID is required." }
            require(cleanToolTitle.isNotEmpty()) { "Tool name is required." }
            require(cleanTitle.isNotEmpty()) { "Title is required." }
            require(cleanContent.isNotEmpty()) { "Cannot save empty content." }

            val docRef = db.collection("users").document(uid)
                .collection("savedResults").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "toolRouteId" to cleanRouteId,
                "toolTitle" to cleanToolTitle,
                "title" to cleanTitle,
                "content" to cleanContent,
                "pinned" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePinned(
        userId: String,
        resultId: String,
        pinned: Boolean,
    ): Result<Unit> {
        val path = "users/$userId/savedResults/$resultId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user update." }
            require(resultId.isNotBlank()) { "Result ID must not be blank." }
            db.collection("users").document(uid)
                .collection("savedResults").document(resultId)
                .update(
                    mapOf(
                        "pinned" to pinned,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedResult(userId: String, resultId: String): Result<Unit> {
        val path = "users/$userId/savedResults/$resultId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(resultId.isNotBlank()) { "Result ID must not be blank." }
            db.collection("users").document(uid)
                .collection("savedResults").document(resultId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

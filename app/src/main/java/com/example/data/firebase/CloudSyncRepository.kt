package com.example.data.firebase

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class CloudSquadSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val formation: String = "",
    val teamOvr: Long = 0L,
    val chemistryNote: String? = null,
    val playerCount: Long = 11L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudTrainingLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val drillKey: String = "",
    val title: String = "",
    val focusArea: String = "",
    val minutes: Long = 0L,
    val confidenceScore: Double = 0.0,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMatchNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val opponentLabel: String = "",
    val mode: String = "H2H",
    val scoreline: String = "",
    val tacticalTakeaway: String = "",
    val verificationStatus: String = "MANUAL",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class CloudSyncRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Für Cloud-Sync ist eine Google-Anmeldung erforderlich.")
        }
        return uid
    }

    fun observeSquads(uid: String): Flow<List<CloudSquadSnapshot>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/squads"
        emitAll(
            db.collection("users").document(uid).collection("squads")
                .snapshots()
                .map { snap -> snap.toObjects(CloudSquadSnapshot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun uploadSquadSnapshot(
        name: String,
        formation: String,
        teamOvr: Int,
        playerCount: Int,
        chemistryNote: String?
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/squads"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Squad-Name darf nicht leer sein." }
            val cleanFormation = formation.trim().take(32)
            require(cleanFormation.length >= 3) { "Ungültige Formation." }
            val docRef = db.collection("users").document(uid).collection("squads").document()
            path = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "name" to cleanName,
                "formation" to cleanFormation,
                "teamOvr" to teamOvr.coerceIn(50, 140),
                "playerCount" to playerCount.coerceIn(1, 18),
                "chemistryNote" to chemistryNote?.trim()?.take(400)?.ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun uploadTrainingLog(
        drillKey: String,
        title: String,
        focusArea: String,
        minutes: Int,
        confidenceScore: Double,
        completed: Boolean
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/training_logs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("training_logs").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "drillKey" to drillKey.trim().take(64).ifBlank { "drill" },
                "title" to title.trim().take(100).ifBlank { "Training" },
                "focusArea" to focusArea.trim().take(64).ifBlank { "Taktik" },
                "minutes" to minutes.coerceIn(1, 180),
                "confidenceScore" to confidenceScore.coerceIn(0.0, 100.0),
                "completed" to completed,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun uploadMatchNote(
        opponentLabel: String,
        mode: String,
        scoreline: String,
        tacticalTakeaway: String,
        verificationStatus: String = "MANUAL"
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/match_notes"
        return try {
            val uid = requireUserId()
            val validMode = if (mode in setOf("H2H", "VSA", "MM")) mode else "H2H"
            val validStatus = if (verificationStatus in setOf("MANUAL", "IMPORTED", "INFERRED")) verificationStatus else "MANUAL"
            val docRef = db.collection("users").document(uid).collection("match_notes").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "opponentLabel" to opponentLabel.trim().take(80).ifBlank { "Gegner" },
                "mode" to validMode,
                "scoreline" to scoreline.trim().take(16).ifBlank { "0:0" },
                "tacticalTakeaway" to tacticalTakeaway.trim().take(1000).ifBlank { "Notiz" },
                "verificationStatus" to validStatus,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}

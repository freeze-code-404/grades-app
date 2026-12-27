package com.valutami.app.data.sync

import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.Date

/** Records of one user under `/users/{uid}/sync_records`. No name, e-mail or photo is stored. */
class FirestoreRecordStore(private val db: FirebaseFirestore, private val uid: String) : RemoteRecordStore {
    private val records: CollectionReference = db.collection("users").document(uid).collection("sync_records")

    override suspend fun changesAfter(cursor: Long): RemotePage {
        // A small overlap covers writes committed almost together; reading a record twice is harmless.
        val from = Timestamp(Date((cursor - OVERLAP_MILLIS).coerceAtLeast(0L)))
        val found = mutableListOf<RemoteRecord>()
        var last: DocumentSnapshot? = null
        var newest = cursor
        while (true) {
            var query: Query = records.whereGreaterThanOrEqualTo("serverUpdatedAt", from).orderBy("serverUpdatedAt").limit(PAGE)
            last?.let { query = query.startAfter(it) }
            val docs = query.get(Source.SERVER).await().documents
            docs.forEach { doc ->
                doc.toRecord()?.let { found += it }
                doc.getTimestamp("serverUpdatedAt")?.let { newest = maxOf(newest, it.toDate().time) }
            }
            if (docs.size < PAGE) break
            last = docs.last()
        }
        return RemotePage(found, newest, hasMore = false)
    }

    override suspend fun writeIfNewer(record: RemoteRecord): RemoteRecord? {
        val ref = records.document(documentId(record))
        return db.runTransaction { tx ->
            val current = tx.get(ref).takeIf { it.exists() }?.toRecord()
            if (current != null && current.updatedAt > record.updatedAt) {
                current
            } else {
                tx.set(
                    ref,
                    mapOf(
                        "id" to ref.id,
                        "ownerId" to uid,
                        "entityType" to record.entityType,
                        "entityId" to record.entityId,
                        "payloadJson" to record.payloadJson,
                        "updatedAt" to record.updatedAt,
                        "isDeleted" to record.isDeleted,
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }
        }.await()
    }

    suspend fun deleteEverything() {
        while (true) {
            val docs = records.limit(PAGE).get(Source.SERVER).await().documents
            if (docs.isEmpty()) return
            db.batch().apply { docs.forEach { delete(it.reference) } }.commit().await()
        }
    }

    private fun DocumentSnapshot.toRecord(): RemoteRecord? {
        return RemoteRecord(
            entityType = getString("entityType") ?: return null,
            entityId = getString("entityId") ?: return null,
            payloadJson = getString("payloadJson") ?: return null,
            updatedAt = getLong("updatedAt") ?: return null,
            isDeleted = getBoolean("isDeleted") ?: false
        )
    }

    private fun documentId(record: RemoteRecord): String {
        val plain = "${record.entityType}_${record.entityId}"
        if (plain.length <= 128 && '/' !in plain) return plain
        val digest = MessageDigest.getInstance("SHA-256").digest(record.entityId.toByteArray())
        return "${record.entityType}_" + digest.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val PAGE = 300L
        const val OVERLAP_MILLIS = 2 * 60_000L
    }
}

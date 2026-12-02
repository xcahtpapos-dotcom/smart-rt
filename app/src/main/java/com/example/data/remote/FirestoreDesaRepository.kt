package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.*
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

data class PendingRegistration(
    val fullName: String,
    val phone: String,
    val address: String,
    val rt: String,
    val rw: String
)

class FirestoreDesaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    // Maps (collectionName to stableLongId) -> exact Firestore document ID
    private val docIdMap = ConcurrentHashMap<String, String>()

    fun stableId(collection: String, docId: String): Long {
        var hash = -3750763034362895579L // FNV-1a 64-bit offset basis
        for (ch in docId) {
            hash = hash xor ch.code.toLong()
            hash *= 1099511628211L
        }
        val positiveId = (hash and 0x3FFFFFFFFFFFFFFFL).coerceAtLeast(1L)
        docIdMap["$collection:$positiveId"] = docId
        return positiveId
    }

    fun resolveDocId(collection: String, longId: Long): String? =
        docIdMap["$collection:$longId"]

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Pengguna harus masuk terlebih dahulu.")
    }

    private fun <T> Flow<T>.logAndRethrow(operationType: OperationType, path: String, uid: String): Flow<T> {
        return this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, operationType, path)
            }
            throw error
        }
    }

    // --- BOOTSTRAP USER PROFILE ---

    suspend fun ensureUserProfileExists(
        email: String,
        isEmailVerified: Boolean,
        displayName: String,
        photoUrl: String,
        pending: PendingRegistration?
    ): Result<UserEntity> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val userDocRef = db.collection("users").document(uid)
        val dirDocRef = db.collection("user_directory").document(uid)

        return try {
            val existingSnap = userDocRef.get().await()
            if (existingSnap.exists()) {
                val existingUser = snapshotToUser(existingSnap)
                // If registration form had updated info right now, merge allowed fields cleanly
                if (pending != null && pending.fullName.isNotBlank()) {
                    val cleanName = pending.fullName.trim().take(120)
                    val cleanPhone = pending.phone.trim().take(30)
                    val cleanAddress = "${pending.address.trim().ifBlank { "Desa Ukir" }}, RT ${pending.rt.ifBlank { "01" }} / RW ${pending.rw.ifBlank { "04" }}".take(250)
                    val cleanUsername = cleanPhone.ifBlank { existingUser.username }.take(60)
                    val batch = db.batch()
                    batch.update(
                        userDocRef,
                        mapOf(
                            "fullName" to cleanName,
                            "username" to cleanUsername,
                            "phone" to cleanPhone,
                            "address" to cleanAddress,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        dirDocRef,
                        mapOf(
                            "fullName" to cleanName,
                            "username" to cleanUsername,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                    upsertLoginAliases(
                        authEmail = email,
                        fullName = cleanName,
                        phone = cleanPhone
                    )
                    return Result.success(
                        existingUser.copy(
                            fullName = cleanName,
                            username = cleanUsername,
                            phone = cleanPhone,
                            address = cleanAddress
                        )
                    )
                }
                upsertLoginAliases(
                    authEmail = email,
                    fullName = existingUser.fullName,
                    phone = existingUser.phone
                )
                return Result.success(existingUser)
            }

            val isBootstrappedPrimary = email.equals("x.cahtpapos@gmail.com", ignoreCase = true) && isEmailVerified
            val assignedRole = if (isBootstrappedPrimary) "ADMIN" else "WARGA"

            val cleanName = (pending?.fullName?.trim()?.takeIf { it.isNotBlank() }
                ?: displayName.trim().takeIf { it.isNotBlank() }
                ?: email.substringBefore("@").takeIf { it.isNotBlank() }
                ?: "Warga Desa").take(120)

            val cleanPhone = (pending?.phone?.trim() ?: "").take(30)
            val cleanRt = (pending?.rt?.trim()?.ifBlank { "01" } ?: "01").take(10)
            val cleanRw = (pending?.rw?.trim()?.ifBlank { "04" } ?: "04").take(10)
            val rawAddress = pending?.address?.trim()?.ifBlank { "Desa Ukir" } ?: ""
            val cleanAddress = if (rawAddress.isNotBlank()) {
                "$rawAddress, RT $cleanRt / RW $cleanRw".take(250)
            } else {
                ""
            }
            val cleanUsername = cleanPhone.ifBlank {
                email.substringBefore("@").ifBlank { cleanName.lowercase().replace(Regex("[^a-z0-9]"), "") }
            }.take(60)
            val cleanAvatar = photoUrl.trim().take(1000)

            val userMap = mapOf(
                "userId" to uid,
                "username" to cleanUsername,
                "fullName" to cleanName,
                "phone" to cleanPhone,
                "address" to cleanAddress,
                "role" to assignedRole,
                "verified" to true,
                "primaryAdmin" to isBootstrappedPrimary,
                "avatarUrl" to cleanAvatar,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val dirMap = mapOf(
                "userId" to uid,
                "username" to cleanUsername,
                "fullName" to cleanName,
                "role" to assignedRole,
                "verified" to true,
                "primaryAdmin" to isBootstrappedPrimary,
                "avatarUrl" to cleanAvatar,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(userDocRef, userMap)
            batch.set(dirDocRef, dirMap)

            if (isBootstrappedPrimary) {
                batch.set(
                    db.collection("admins").document(uid),
                    mapOf(
                        "uid" to uid,
                        "grantedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()

            upsertLoginAliases(
                authEmail = email,
                fullName = cleanName,
                phone = cleanPhone
            )

            Result.success(
                UserEntity(
                    id = stableId("users", uid),
                    username = cleanUsername,
                    fullName = cleanName,
                    phone = cleanPhone,
                    address = cleanAddress,
                    role = assignedRole,
                    isVerified = true,
                    avatarUrl = cleanAvatar,
                    uid = uid,
                    primaryAdmin = isBootstrappedPrimary
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDocRef.path)
            Result.failure(e)
        }
    }

    // --- REALTIME OBSERVATION STREAMS ---

    fun observeCurrentUser(): Flow<UserEntity?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snap -> if (snap.exists()) snapshotToUser(snap) else null }
                .logAndRethrow(OperationType.GET, docRef.path, uid)
        )
    }

    fun observeUsers(isAdmin: Boolean): Flow<List<UserEntity>> = flow {
        val uid = requireUserId()
        if (isAdmin) {
            emitAll(
                db.collection("users")
                    .snapshots()
                    .map { snap ->
                        snap.documents.map { snapshotToUser(it) }
                            .sortedByDescending { it.primaryAdmin }
                    }
                    .logAndRethrow(OperationType.LIST, "users", uid)
            )
        } else {
            val dirFlow = db.collection("user_directory")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap -> snap.documents.map { snapshotToDirectoryUser(it) } }
                .logAndRethrow(OperationType.LIST, "user_directory", uid)

            val selfFlow = db.collection("users").document(uid)
                .snapshots()
                .map { snap -> if (snap.exists()) snapshotToUser(snap) else null }
                .logAndRethrow(OperationType.GET, "users/$uid", uid)

            emitAll(
                combine(dirFlow, selfFlow) { dirList, selfUser ->
                    if (selfUser == null) dirList
                    else dirList.map { if (it.uid == selfUser.uid) selfUser else it }
                        .let { mapped -> if (mapped.any { it.uid == selfUser.uid }) mapped else listOf(selfUser) + mapped }
                }
            )
        }
    }

    fun observeCitizens(isAdmin: Boolean): Flow<List<CitizenEntity>> = flow {
        val uid = requireUserId()
        val (query, collectionPath) = if (isAdmin) {
            db.collection("citizens") to "citizens"
        } else {
            db.collection("citizen_directory").whereEqualTo("visibility", "PUBLIC") to "citizen_directory"
        }
        emitAll(
            query.snapshots()
                .map { snap -> snap.documents.map { snapshotToCitizen(it) }.sortedBy { it.name.lowercase() } }
                .logAndRethrow(OperationType.LIST, collectionPath, uid)
        )
    }

    fun observeLetters(isAdmin: Boolean): Flow<List<LetterEntity>> = flow {
        val uid = requireUserId()
        val query: Query = if (isAdmin) {
            db.collection("letters")
        } else {
            db.collection("letters").whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.documents
                        .sortedByDescending { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0) }
                        .map { snapshotToLetter(it) }
                }
                .logAndRethrow(OperationType.LIST, "letters", uid)
        )
    }

    fun observeComplaints(): Flow<List<ComplaintEntity>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("complaints")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .sortedByDescending { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0) }
                        .map { snapshotToComplaint(it) }
                }
                .logAndRethrow(OperationType.LIST, "complaints", uid)
        )
    }

    fun observeComplaintReplies(complaintLongId: Long): Flow<List<ComplaintReplyEntity>> = flow {
        val uid = requireUserId()
        val docId = resolveDocId("complaints", complaintLongId)
        if (docId.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "complaints/$docId/replies"
        emitAll(
            db.collection("complaints").document(docId).collection("replies")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .sortedBy { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0) }
                        .map { snapshotToComplaintReply(it, complaintLongId) }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeFinances(): Flow<List<FinanceEntity>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("finances")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .sortedByDescending { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0) }
                        .map { snapshotToFinance(it) }
                }
                .logAndRethrow(OperationType.LIST, "finances", uid)
        )
    }

    fun observeBills(isAdmin: Boolean): Flow<List<BillEntity>> = flow {
        val uid = requireUserId()
        val query: Query = if (isAdmin) {
            db.collection("bills")
        } else {
            db.collection("bills").whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.documents
                        .sortedBy { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0) }
                        .map { snapshotToBill(it) }
                }
                .logAndRethrow(OperationType.LIST, "bills", uid)
        )
    }

    fun observeUmkm(): Flow<List<UmkmEntity>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("umkm_products")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .sortedByDescending { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0) }
                        .map { snapshotToUmkm(it) }
                }
                .logAndRethrow(OperationType.LIST, "umkm_products", uid)
        )
    }

    fun observeOrphans(): Flow<List<OrphanEntity>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("orphans")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap -> snap.documents.map { snapshotToOrphan(it) }.sortedBy { it.name.lowercase() } }
                .logAndRethrow(OperationType.LIST, "orphans", uid)
        )
    }

    fun observeNews(): Flow<List<NewsEntity>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("news")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .sortedByDescending { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0) }
                        .map { snapshotToNews(it) }
                }
                .logAndRethrow(OperationType.LIST, "news", uid)
        )
    }

    fun observeProjects(): Flow<List<DevelopmentProjectEntity>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("development_projects")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .sortedBy { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0) }
                        .map { snapshotToProject(it) }
                }
                .logAndRethrow(OperationType.LIST, "development_projects", uid)
        )
    }

    fun observeChatMessages(): Flow<List<ChatMessageEntity>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("chat_messages")
                .whereArrayContains("participants", uid)
                .snapshots()
                .map { snap ->
                    snap.documents
                        .sortedBy { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0) }
                        .map { snapshotToChatMessage(it, uid) }
                }
                .logAndRethrow(OperationType.LIST, "chat_messages", uid)
        )
    }

    fun observeNotifications(isAdmin: Boolean): Flow<List<NotificationItemEntity>> = flow {
        val uid = requireUserId()
        val personalFlow = db.collection("notifications")
            .whereEqualTo("recipientUid", uid)
            .snapshots()
            .map { snap -> snap.documents }
            .logAndRethrow(OperationType.LIST, "notifications", uid)

        val broadcastFlow = db.collection("notifications")
            .whereEqualTo("targetRole", "ALL")
            .snapshots()
            .map { snap -> snap.documents }
            .logAndRethrow(OperationType.LIST, "notifications", uid)

        if (isAdmin) {
            val adminFlow = db.collection("notifications")
                .whereEqualTo("targetRole", "ADMIN")
                .snapshots()
                .map { snap -> snap.documents }
                .logAndRethrow(OperationType.LIST, "notifications", uid)

            emitAll(
                combine(personalFlow, broadcastFlow, adminFlow) { personal, broadcast, admin ->
                    (personal + broadcast + admin)
                        .distinctBy { it.id }
                        .sortedByDescending { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0) }
                        .map { snapshotToNotification(it) }
                }
            )
        } else {
            emitAll(
                combine(personalFlow, broadcastFlow) { personal, broadcast ->
                    (personal + broadcast)
                        .distinctBy { it.id }
                        .sortedByDescending { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0) }
                        .map { snapshotToNotification(it) }
                }
            )
        }
    }

    fun observeBansosPrograms(): Flow<List<BansosProgramEntity>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("bansos_programs")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .sortedBy { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0) }
                        .map { snapshotToBansosProgram(it) }
                }
                .logAndRethrow(OperationType.LIST, "bansos_programs", uid)
        )
    }

    // --- MUTATIONS (All return Result<T>, rethrow CancellationException, log via handleFirestoreError) ---

    suspend fun updateProfile(
        previousUser: UserEntity,
        name: String,
        username: String,
        phone: String,
        address: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val userDocRef = db.collection("users").document(uid)
        val dirDocRef = db.collection("user_directory").document(uid)

        return try {
            val cleanName = name.trim().take(120)
            require(cleanName.isNotBlank()) { "Nama lengkap tidak boleh kosong." }
            val cleanUsername = username.trim().ifBlank { previousUser.username }.take(60)
            val cleanPhone = phone.trim().take(30)
            val cleanAddress = address.trim().take(250)

            val batch = db.batch()
            batch.update(
                userDocRef,
                mapOf(
                    "fullName" to cleanName,
                    "username" to cleanUsername,
                    "phone" to cleanPhone,
                    "address" to cleanAddress,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                dirDocRef,
                mapOf(
                    "fullName" to cleanName,
                    "username" to cleanUsername,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            val currentAuthEmail = auth.currentUser?.email.orEmpty()
            cleanupChangedAlias(previousUser.fullName, cleanName, "name_", uid, ::normalizeNameSlug)
            cleanupChangedAlias(previousUser.phone, cleanPhone, "phone_", uid, ::normalizePhoneDigits)
            upsertLoginAliases(
                authEmail = currentAuthEmail,
                fullName = cleanName,
                phone = cleanPhone
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userDocRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateAvatar(avatarUrl: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val userDocRef = db.collection("users").document(uid)
        val dirDocRef = db.collection("user_directory").document(uid)
        return try {
            val cleanAvatar = avatarUrl.trim().take(1000)
            val batch = db.batch()
            batch.update(userDocRef, mapOf("avatarUrl" to cleanAvatar, "updatedAt" to FieldValue.serverTimestamp()))
            batch.update(dirDocRef, mapOf("avatarUrl" to cleanAvatar, "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userDocRef.path)
            Result.failure(e)
        }
    }

    suspend fun changeUserRole(targetUser: UserEntity, newRole: String, actorName: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val targetUid = targetUser.uid.ifBlank { resolveDocId("users", targetUser.id) ?: "" }
        if (targetUid.isBlank()) return Result.failure(IllegalArgumentException("UID pengguna tidak ditemukan."))
        val userDocRef = db.collection("users").document(targetUid)
        val dirDocRef = db.collection("user_directory").document(targetUid)
        val adminDocRef = db.collection("admins").document(targetUid)

        return try {
            val batch = db.batch()
            if (newRole == "ADMIN") {
                batch.set(
                    adminDocRef,
                    mapOf(
                        "uid" to targetUid,
                        "grantedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.delete(adminDocRef)
            }
            batch.update(userDocRef, mapOf("role" to newRole, "updatedAt" to FieldValue.serverTimestamp()))
            batch.update(dirDocRef, mapOf("role" to newRole, "updatedAt" to FieldValue.serverTimestamp()))

            // Notify target user and all admins
            val notifTargetRef = db.collection("notifications").document()
            batch.set(
                notifTargetRef,
                buildNotificationMap(
                    userId = uid,
                    recipientUid = targetUid,
                    targetRole = "USER",
                    title = "Hak Akses Diperbarui",
                    message = "Peran untuk ${targetUser.fullName} telah diubah menjadi $newRole oleh $actorName.",
                    type = "ROLE_CHANGE",
                    referenceId = targetUid,
                    senderName = "",
                    targetRecipient = targetUser.fullName
                )
            )
            val notifAdminRef = db.collection("notifications").document()
            batch.set(
                notifAdminRef,
                buildNotificationMap(
                    userId = uid,
                    recipientUid = "",
                    targetRole = "ADMIN",
                    title = "Hak Akses Diperbarui",
                    message = "Peran untuk ${targetUser.fullName} telah diubah menjadi $newRole oleh $actorName.",
                    type = "ROLE_CHANGE",
                    referenceId = targetUid,
                    senderName = "",
                    targetRecipient = "ROLE:ADMIN"
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userDocRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteUser(targetUser: UserEntity): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val targetUid = targetUser.uid.ifBlank { resolveDocId("users", targetUser.id) ?: "" }
        if (targetUid.isBlank()) return Result.failure(IllegalArgumentException("UID pengguna tidak ditemukan."))
        val userDocRef = db.collection("users").document(targetUid)
        return try {
            val batch = db.batch()
            batch.delete(userDocRef)
            batch.delete(db.collection("user_directory").document(targetUid))
            batch.delete(db.collection("admins").document(targetUid))
            val notifRef = db.collection("notifications").document()
            batch.set(
                notifRef,
                buildNotificationMap(
                    userId = uid,
                    recipientUid = "",
                    targetRole = "ADMIN",
                    title = "Pengguna Dihapus",
                    message = "Akun pengguna ${targetUser.fullName} telah dihapus oleh Administrator.",
                    type = "ANNOUNCEMENT",
                    referenceId = "",
                    senderName = "",
                    targetRecipient = "ROLE:ADMIN"
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, userDocRef.path)
            Result.failure(e)
        }
    }

    suspend fun addCitizen(
        name: String,
        nik: String,
        noKk: String,
        address: String,
        rt: String,
        rw: String,
        familyRatio: String,
        gender: String,
        birthInfo: String,
        occupation: String,
        religion: String,
        bansos: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("citizens").document()
        val dirRef = db.collection("citizen_directory").document(docRef.id)
        return try {
            val cleanName = name.trim().take(120)
            require(cleanName.isNotBlank()) { "Nama warga tidak boleh kosong." }
            val cleanAddress = address.trim().ifBlank { "Desa Ukir" }.take(250)
            val cleanRt = rt.trim().ifBlank { "01" }.take(10)
            val cleanRw = rw.trim().ifBlank { "04" }.take(10)
            val cleanRatio = familyRatio.trim().ifBlank { "1 / 4" }.take(20)
            val cleanGender = gender.trim().ifBlank { "Laki-laki" }.take(30)
            val cleanOccupation = occupation.trim().take(100)
            val cleanReligion = religion.trim().ifBlank { "Islam" }.take(50)
            val cleanBansos = bansos.trim().ifBlank { "Non-Bansos" }.take(100)

            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "userId" to uid,
                    "nik" to nik.trim().take(32),
                    "noKk" to noKk.trim().take(32),
                    "name" to cleanName,
                    "address" to cleanAddress,
                    "rt" to cleanRt,
                    "rw" to cleanRw,
                    "familyRatio" to cleanRatio,
                    "gender" to cleanGender,
                    "birthInfo" to birthInfo.trim().take(120),
                    "occupation" to cleanOccupation,
                    "religion" to cleanReligion,
                    "bansosStatus" to cleanBansos,
                    "verified" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                dirRef,
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "address" to cleanAddress,
                    "rt" to cleanRt,
                    "rw" to cleanRw,
                    "familyRatio" to cleanRatio,
                    "gender" to cleanGender,
                    "occupation" to cleanOccupation,
                    "religion" to cleanReligion,
                    "bansosStatus" to cleanBansos,
                    "verified" to true,
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateCitizen(
        citizen: CitizenEntity,
        name: String,
        nik: String,
        noKk: String,
        address: String,
        rt: String,
        rw: String,
        familyRatio: String,
        gender: String,
        birthInfo: String,
        occupation: String,
        religion: String,
        bansos: String
    ): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("citizens", citizen.id)
            ?: return Result.failure(IllegalArgumentException("ID warga tidak ditemukan."))
        val docRef = db.collection("citizens").document(docId)
        val dirRef = db.collection("citizen_directory").document(docId)
        return try {
            val cleanName = name.trim().take(120)
            require(cleanName.isNotBlank()) { "Nama warga tidak boleh kosong." }
            val cleanAddress = address.trim().ifBlank { "Desa Ukir" }.take(250)
            val cleanRt = rt.trim().ifBlank { "01" }.take(10)
            val cleanRw = rw.trim().ifBlank { "04" }.take(10)
            val cleanRatio = familyRatio.trim().ifBlank { "1 / 4" }.take(20)
            val cleanGender = gender.trim().ifBlank { "Laki-laki" }.take(30)
            val cleanOccupation = occupation.trim().take(100)
            val cleanReligion = religion.trim().ifBlank { "Islam" }.take(50)
            val cleanBansos = bansos.trim().ifBlank { "Non-Bansos" }.take(100)

            val batch = db.batch()
            batch.update(
                docRef,
                mapOf(
                    "nik" to nik.trim().take(32),
                    "noKk" to noKk.trim().take(32),
                    "name" to cleanName,
                    "address" to cleanAddress,
                    "rt" to cleanRt,
                    "rw" to cleanRw,
                    "familyRatio" to cleanRatio,
                    "gender" to cleanGender,
                    "birthInfo" to birthInfo.trim().take(120),
                    "occupation" to cleanOccupation,
                    "religion" to cleanReligion,
                    "bansosStatus" to cleanBansos,
                    "verified" to citizen.isVerified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                dirRef,
                mapOf(
                    "name" to cleanName,
                    "address" to cleanAddress,
                    "rt" to cleanRt,
                    "rw" to cleanRw,
                    "familyRatio" to cleanRatio,
                    "gender" to cleanGender,
                    "occupation" to cleanOccupation,
                    "religion" to cleanReligion,
                    "bansosStatus" to cleanBansos,
                    "verified" to citizen.isVerified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCitizen(citizen: CitizenEntity): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("citizens", citizen.id) ?: return Result.failure(IllegalArgumentException("ID warga tidak ditemukan."))
        val docRef = db.collection("citizens").document(docId)
        val dirRef = db.collection("citizen_directory").document(docId)
        return try {
            val batch = db.batch()
            batch.delete(docRef)
            batch.delete(dirRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitLetter(
        letterType: String,
        purpose: String,
        citizenName: String,
        citizenNik: String,
        citizenAddress: String,
        requestDate: String,
        letterNumber: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("letters").document()
        return try {
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "userId" to uid,
                    "letterType" to letterType.trim().take(120),
                    "purpose" to purpose.trim().take(500),
                    "citizenName" to citizenName.trim().take(120),
                    "citizenNik" to citizenNik.trim().take(32),
                    "citizenAddress" to citizenAddress.trim().take(250),
                    "status" to "MENUNGGU",
                    "requestDate" to requestDate.take(40),
                    "letterNumber" to letterNumber.take(80),
                    "adminNotes" to "Menunggu verifikasi berkas oleh pengurus desa",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("notifications").document()
            batch.set(
                notifRef,
                buildNotificationMap(
                    userId = uid,
                    recipientUid = uid,
                    targetRole = "USER",
                    title = "Pengajuan Surat Terkirim",
                    message = "Pengajuan $letterType Anda sedang menunggu verifikasi pengurus.",
                    type = "LETTER",
                    referenceId = docRef.id,
                    senderName = "",
                    targetRecipient = citizenName
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateLetterStatus(letter: LetterEntity, newStatus: String, notes: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("letters", letter.id) ?: return Result.failure(IllegalArgumentException("ID surat tidak ditemukan."))
        val docRef = db.collection("letters").document(docId)
        return try {
            val resolvedNotes = notes.ifEmpty {
                when (newStatus) {
                    "SELESAI" -> "Surat telah ditandatangani secara digital oleh Kepala Desa dan siap dicetak/diunduh."
                    "DIPROSES" -> "Berkas sedang diperiksa oleh Kaur Pemerintahan."
                    else -> "Pengajuan ditolak. Silakan hubungi pengurus RT."
                }
            }.take(500)
            val batch = db.batch()
            batch.update(
                docRef,
                mapOf(
                    "status" to newStatus,
                    "adminNotes" to resolvedNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (letter.ownerUid.isNotBlank()) {
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    buildNotificationMap(
                        userId = uid,
                        recipientUid = letter.ownerUid,
                        targetRole = "USER",
                        title = "Pembaruan Status Surat",
                        message = "Surat ${letter.letterType} status: $newStatus",
                        type = "LETTER",
                        referenceId = docId,
                        senderName = "",
                        targetRecipient = letter.citizenName
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteLetter(id: Long): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("letters", id) ?: return Result.failure(IllegalArgumentException("ID surat tidak ditemukan."))
        val docRef = db.collection("letters").document(docId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitComplaint(
        title: String,
        description: String,
        category: String,
        imageUrl: String,
        authorName: String,
        authorAvatarUrl: String,
        dateStr: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("complaints").document()
        return try {
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(200),
                    "description" to description.trim().take(2000),
                    "authorName" to authorName.trim().take(120),
                    "date" to dateStr.take(40),
                    "status" to "DIPROSES",
                    "category" to category.trim().ifBlank { "Umum" }.take(80),
                    "repliesCount" to 0,
                    "imageUrl" to imageUrl.trim().take(1000),
                    "authorAvatarUrl" to authorAvatarUrl.trim().take(1000),
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("notifications").document()
            batch.set(
                notifRef,
                buildNotificationMap(
                    userId = uid,
                    recipientUid = "",
                    targetRole = "ADMIN",
                    title = "Pengaduan Baru Diterima",
                    message = "Pengaduan \"$title\" dari $authorName telah masuk dan menunggu tindak lanjut.",
                    type = "COMPLAINT",
                    referenceId = docRef.id,
                    senderName = authorName,
                    targetRecipient = "ROLE:ADMIN"
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateComplaintStatus(
        complaint: ComplaintEntity,
        newStatus: String,
        actorName: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("complaints", complaint.id) ?: return Result.failure(IllegalArgumentException("ID pengaduan tidak ditemukan."))
        val docRef = db.collection("complaints").document(docId)
        return try {
            val batch = db.batch()
            batch.update(
                docRef,
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (complaint.ownerUid.isNotBlank() && complaint.ownerUid != uid) {
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    buildNotificationMap(
                        userId = uid,
                        recipientUid = complaint.ownerUid,
                        targetRole = "USER",
                        title = "Status Pengaduan Diperbarui",
                        message = "$actorName memperbarui status laporan \"${complaint.title}\" menjadi $newStatus",
                        type = "COMPLAINT",
                        referenceId = docId,
                        senderName = actorName,
                        targetRecipient = complaint.authorName
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addComplaintReply(
        complaint: ComplaintEntity,
        senderName: String,
        senderRole: String,
        senderAvatarUrl: String,
        message: String,
        imageUrl: String,
        replyToSender: String,
        replyToMessage: String,
        timestamp: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("complaints", complaint.id) ?: return Result.failure(IllegalArgumentException("ID pengaduan tidak ditemukan."))
        val complaintRef = db.collection("complaints").document(docId)
        val replyRef = complaintRef.collection("replies").document()
        return try {
            val batch = db.batch()
            batch.set(
                replyRef,
                mapOf(
                    "userId" to uid,
                    "senderName" to senderName.trim().take(120),
                    "senderRole" to if (senderRole.equals("ADMIN", ignoreCase = true)) "ADMIN" else "WARGA",
                    "message" to message.trim().take(2000),
                    "timestamp" to timestamp.take(50),
                    "imageUrl" to imageUrl.trim().take(1000),
                    "senderAvatarUrl" to senderAvatarUrl.trim().take(1000),
                    "replyToSender" to replyToSender.trim().take(120),
                    "replyToMessage" to replyToMessage.trim().take(500),
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                complaintRef,
                mapOf(
                    "repliesCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val notifMsg = when {
                imageUrl.isNotBlank() && message.isBlank() -> "$senderName mengirim gambar di forum pengaduan."
                imageUrl.isNotBlank() -> "$senderName menanggapi pengaduan dengan gambar: \"$message\""
                else -> "$senderName menanggapi laporan \"${complaint.title}\"."
            }
            if (complaint.ownerUid.isNotBlank() && complaint.ownerUid != uid) {
                val notifAuthorRef = db.collection("notifications").document()
                batch.set(
                    notifAuthorRef,
                    buildNotificationMap(
                        userId = uid,
                        recipientUid = complaint.ownerUid,
                        targetRole = "USER",
                        title = "Tanggapan Laporan",
                        message = notifMsg,
                        type = "COMPLAINT",
                        referenceId = docId,
                        senderName = senderName,
                        targetRecipient = complaint.authorName
                    )
                )
            }
            if (!senderRole.equals("ADMIN", ignoreCase = true)) {
                val notifAdminRef = db.collection("notifications").document()
                batch.set(
                    notifAdminRef,
                    buildNotificationMap(
                        userId = uid,
                        recipientUid = "",
                        targetRole = "ADMIN",
                        title = "Tanggapan Warga Baru",
                        message = notifMsg,
                        type = "COMPLAINT",
                        referenceId = docId,
                        senderName = senderName,
                        targetRecipient = "ROLE:ADMIN"
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, replyRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteComplaint(id: Long): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("complaints", id) ?: return Result.failure(IllegalArgumentException("ID pengaduan tidak ditemukan."))
        val docRef = db.collection("complaints").document(docId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addFinanceTransaction(
        title: String,
        type: String,
        amount: Long,
        category: String,
        date: String,
        period: String,
        notes: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("finances").document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(200),
                    "type" to if (type == "PENGELUARAN") "PENGELUARAN" else "PEMASUKAN",
                    "amount" to amount.coerceAtLeast(0L),
                    "category" to category.trim().ifBlank { "Kas Desa" }.take(100),
                    "date" to date.take(40),
                    "period" to period.take(60),
                    "notes" to notes.trim().take(500),
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteFinance(id: Long): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("finances", id) ?: return Result.failure(IllegalArgumentException("ID transaksi tidak ditemukan."))
        val docRef = db.collection("finances").document(docId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun payBill(
        bill: BillEntity,
        payerName: String,
        dateStr: String,
        periodStr: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("bills", bill.id) ?: return Result.failure(IllegalArgumentException("ID tagihan tidak ditemukan."))
        val billRef = db.collection("bills").document(docId)
        val financeRef = db.collection("finances").document()
        val notifRef = db.collection("notifications").document()
        return try {
            val batch = db.batch()
            batch.update(
                billRef,
                mapOf(
                    "status" to "LUNAS",
                    "paymentDate" to dateStr.take(40),
                    "paymentMethod" to bill.paymentMethod.ifBlank { "Transfer Bank / QRIS" }.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                financeRef,
                mapOf(
                    "userId" to uid,
                    "title" to "Iuran Bulanan (${bill.monthYear}) - $payerName".take(200),
                    "type" to "PEMASUKAN",
                    "amount" to bill.amount.coerceAtLeast(0L),
                    "category" to "Iuran Warga",
                    "date" to dateStr.take(40),
                    "period" to periodStr.take(60),
                    "notes" to "Pembayaran iuran digital",
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                notifRef,
                buildNotificationMap(
                    userId = uid,
                    recipientUid = uid,
                    targetRole = "USER",
                    title = "Pembayaran Iuran Berhasil",
                    message = "Pembayaran iuran ${bill.monthYear} sebesar Rp ${bill.amount} telah dikonfirmasi LUNAS.",
                    type = "FINANCE",
                    referenceId = docId,
                    senderName = "",
                    targetRecipient = payerName
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, billRef.path)
            Result.failure(e)
        }
    }

    suspend fun addUmkmProduct(
        title: String,
        category: String,
        seller: String,
        desc: String,
        price: Long,
        phone: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("umkm_products").document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(150),
                    "category" to category.trim().ifBlank { "UMUM" }.take(60),
                    "sellerName" to seller.trim().take(120),
                    "description" to desc.trim().take(1000),
                    "price" to price.coerceAtLeast(0L),
                    "status" to "READY STOK",
                    "phone" to phone.trim().take(30),
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteUmkm(id: Long): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("umkm_products", id) ?: return Result.failure(IllegalArgumentException("ID produk tidak ditemukan."))
        val docRef = db.collection("umkm_products").document(docId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addOrphan(
        name: String,
        age: String,
        education: String,
        schoolStatus: String,
        guardian: String,
        bansos: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("orphans").document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to name.trim().take(120),
                    "age" to age.trim().take(40),
                    "education" to education.trim().take(80),
                    "schoolStatus" to if (schoolStatus == "BELUM SEKOLAH") "BELUM SEKOLAH" else "SEKOLAH",
                    "guardianName" to guardian.trim().take(120),
                    "bansosType" to bansos.trim().take(200),
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteOrphan(id: Long): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("orphans", id) ?: return Result.failure(IllegalArgumentException("ID data tidak ditemukan."))
        val docRef = db.collection("orphans").document(docId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addNews(title: String, content: String, category: String, dateStr: String, publisher: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("news").document()
        val notifRef = db.collection("notifications").document()
        return try {
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(200),
                    "content" to content.trim().take(4000),
                    "category" to category.trim().ifBlank { "Umum" }.take(60),
                    "date" to dateStr.take(40),
                    "publisher" to publisher.trim().take(150),
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                notifRef,
                buildNotificationMap(
                    userId = uid,
                    recipientUid = "",
                    targetRole = "ALL",
                    title = "Pengumuman Baru",
                    message = title.trim().take(1000),
                    type = "ANNOUNCEMENT",
                    referenceId = docRef.id,
                    senderName = "",
                    targetRecipient = ""
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteNews(id: Long): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("news", id) ?: return Result.failure(IllegalArgumentException("ID pengumuman tidak ditemukan."))
        val docRef = db.collection("news").document(docId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addProject(
        title: String,
        location: String,
        budget: Long,
        progress: Int,
        status: String,
        startDate: String,
        targetDate: String,
        funds: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("development_projects").document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(200),
                    "location" to location.trim().take(200),
                    "budget" to budget.coerceAtLeast(0L),
                    "progressPercent" to progress.coerceIn(0, 100),
                    "status" to if (status in listOf("PERENCANAAN", "BERJALAN", "SELESAI")) status else "BERJALAN",
                    "startDate" to startDate.take(40),
                    "targetDate" to targetDate.take(40),
                    "sourceOfFunds" to funds.trim().take(150),
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateProjectProgress(project: DevelopmentProjectEntity, newProgress: Int, newStatus: String): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("development_projects", project.id) ?: return Result.failure(IllegalArgumentException("ID proyek tidak ditemukan."))
        val docRef = db.collection("development_projects").document(docId)
        return try {
            docRef.update(
                mapOf(
                    "progressPercent" to newProgress.coerceIn(0, 100),
                    "status" to if (newStatus in listOf("PERENCANAAN", "BERJALAN", "SELESAI")) newStatus else "BERJALAN",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        senderName: String,
        recipientUid: String,
        recipientName: String,
        messageText: String,
        imageUrl: String,
        timeStr: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (recipientUid.isBlank() || recipientUid == uid) {
            return Result.failure(IllegalArgumentException("Penerima pesan tidak valid."))
        }
        val docRef = db.collection("chat_messages").document()
        return try {
            docRef.set(
                mapOf(
                    "senderId" to uid,
                    "recipientId" to recipientUid,
                    "participants" to listOf(uid, recipientUid),
                    "senderName" to senderName.trim().take(120),
                    "recipientName" to recipientName.trim().take(120),
                    "message" to messageText.trim().take(2000),
                    "timestamp" to timeStr.take(50),
                    "read" to true,
                    "imageUrl" to imageUrl.trim().take(1000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(partnerName: String, allUsers: List<UserEntity>): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val snapshot = db.collection("chat_messages")
                .whereArrayContains("participants", uid)
                .get()
                .await()
            val batch = db.batch()
            snapshot.documents.forEach { doc ->
                val senderId = doc.getString("senderId") ?: ""
                val senderName = doc.getString("senderName") ?: ""
                val recipientName = doc.getString("recipientName") ?: ""
                val convPartner = if (senderId == uid) recipientName else senderName
                if (com.example.isSameChatPartner(convPartner, partnerName, allUsers)) {
                    batch.delete(doc.reference)
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "chat_messages")
            Result.failure(e)
        }
    }

    suspend fun markNotificationAsRead(id: Long): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("notifications", id) ?: return Result.success(Unit)
        val docRef = db.collection("notifications").document(docId)
        return try {
            docRef.update(mapOf("read" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addBansosProgram(
        name: String,
        category: String,
        benefitAmount: String,
        schedule: String,
        distributionLocation: String,
        status: String,
        quota: Int,
        criteria: String,
        requiredDocuments: String,
        description: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("bansos_programs").document()
        val notifRef = db.collection("notifications").document()
        return try {
            val cleanStatus = if (status in listOf("DISALURKAN", "TERJADWAL", "SELESAI", "DIBUKA")) status else "DIBUKA"
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "userId" to uid,
                    "name" to name.trim().take(200),
                    "category" to category.trim().take(100),
                    "benefitAmount" to benefitAmount.trim().take(120),
                    "schedule" to schedule.trim().take(120),
                    "distributionLocation" to distributionLocation.trim().take(200),
                    "status" to cleanStatus,
                    "quota" to quota.coerceIn(0, 100000),
                    "disbursedCount" to 0,
                    "criteria" to criteria.trim().take(2000),
                    "requiredDocuments" to requiredDocuments.trim().take(500),
                    "description" to description.trim().take(2000),
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                notifRef,
                buildNotificationMap(
                    userId = uid,
                    recipientUid = "",
                    targetRole = "ALL",
                    title = "Program Bansos Baru",
                    message = "Program $name ($benefitAmount) telah ditambahkan ke daftar bantuan sosial desa.",
                    type = "ANNOUNCEMENT",
                    referenceId = docRef.id,
                    senderName = "",
                    targetRecipient = ""
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateBansosProgramStatus(
        program: BansosProgramEntity,
        newStatus: String,
        newDisbursedCount: Int
    ): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("bansos_programs", program.id) ?: return Result.failure(IllegalArgumentException("ID program tidak ditemukan."))
        val docRef = db.collection("bansos_programs").document(docId)
        return try {
            val cleanStatus = if (newStatus in listOf("DISALURKAN", "TERJADWAL", "SELESAI", "DIBUKA")) newStatus else "DIBUKA"
            docRef.update(
                mapOf(
                    "status" to cleanStatus,
                    "disbursedCount" to newDisbursedCount.coerceIn(0, program.quota.coerceAtLeast(1)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteBansosProgram(id: Long): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docId = resolveDocId("bansos_programs", id) ?: return Result.failure(IllegalArgumentException("ID program tidak ditemukan."))
        val docRef = db.collection("bansos_programs").document(docId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- SNAPSHOT MAPPERS (Type-Safe & Crash-Safe) ---

    private fun buildNotificationMap(
        userId: String,
        recipientUid: String,
        targetRole: String,
        title: String,
        message: String,
        type: String,
        referenceId: String,
        senderName: String,
        targetRecipient: String
    ): Map<String, Any> = mapOf(
        "userId" to userId,
        "recipientUid" to recipientUid.take(128),
        "targetRole" to targetRole,
        "title" to title.take(200),
        "message" to message.take(1000),
        "timeAgo" to "Baru saja",
        "read" to false,
        "type" to type.take(40),
        "referenceId" to referenceId.take(128),
        "senderName" to senderName.take(120),
        "targetRecipient" to targetRecipient.take(300),
        "createdAt" to FieldValue.serverTimestamp()
    )

    private fun snapshotToUser(doc: DocumentSnapshot): UserEntity {
        val uid = doc.getString("userId") ?: doc.id
        return UserEntity(
            id = stableId("users", uid),
            username = doc.getString("username") ?: "",
            fullName = doc.getString("fullName") ?: "",
            phone = doc.getString("phone") ?: "",
            address = doc.getString("address") ?: "",
            role = doc.getString("role") ?: "WARGA",
            isVerified = doc.getBoolean("verified") ?: true,
            avatarUrl = doc.getString("avatarUrl") ?: "",
            uid = uid,
            primaryAdmin = doc.getBoolean("primaryAdmin") ?: false
        )
    }

    private fun snapshotToDirectoryUser(doc: DocumentSnapshot): UserEntity {
        val uid = doc.getString("userId") ?: doc.id
        return UserEntity(
            id = stableId("users", uid),
            username = doc.getString("username") ?: "",
            fullName = doc.getString("fullName") ?: "",
            phone = "",
            address = "",
            role = doc.getString("role") ?: "WARGA",
            isVerified = doc.getBoolean("verified") ?: true,
            avatarUrl = doc.getString("avatarUrl") ?: "",
            uid = uid,
            primaryAdmin = doc.getBoolean("primaryAdmin") ?: false
        )
    }

    private fun snapshotToCitizen(doc: DocumentSnapshot): CitizenEntity {
        return CitizenEntity(
            id = stableId("citizens", doc.id),
            nik = doc.getString("nik") ?: "",
            noKk = doc.getString("noKk") ?: "",
            name = doc.getString("name") ?: "",
            address = doc.getString("address") ?: "",
            rt = doc.getString("rt") ?: "01",
            rw = doc.getString("rw") ?: "04",
            familyRatio = doc.getString("familyRatio") ?: "1 / 4",
            gender = doc.getString("gender") ?: "Laki-laki",
            birthInfo = doc.getString("birthInfo") ?: "",
            occupation = doc.getString("occupation") ?: "",
            religion = doc.getString("religion") ?: "Islam",
            bansosStatus = doc.getString("bansosStatus") ?: "Non-Bansos",
            isVerified = doc.getBoolean("verified") ?: true,
            ownerUid = doc.getString("userId") ?: ""
        )
    }

    private fun snapshotToLetter(doc: DocumentSnapshot): LetterEntity {
        return LetterEntity(
            id = stableId("letters", doc.id),
            letterType = doc.getString("letterType") ?: "",
            purpose = doc.getString("purpose") ?: "",
            citizenName = doc.getString("citizenName") ?: "",
            citizenNik = doc.getString("citizenNik") ?: "",
            citizenAddress = doc.getString("citizenAddress") ?: "",
            status = doc.getString("status") ?: "MENUNGGU",
            requestDate = doc.getString("requestDate") ?: "",
            letterNumber = doc.getString("letterNumber") ?: "",
            adminNotes = doc.getString("adminNotes") ?: "",
            ownerUid = doc.getString("userId") ?: ""
        )
    }

    private fun snapshotToComplaint(doc: DocumentSnapshot): ComplaintEntity {
        return ComplaintEntity(
            id = stableId("complaints", doc.id),
            title = doc.getString("title") ?: "",
            description = doc.getString("description") ?: "",
            authorName = doc.getString("authorName") ?: "",
            date = doc.getString("date") ?: "",
            status = doc.getString("status") ?: "DIPROSES",
            category = doc.getString("category") ?: "Umum",
            repliesCount = (doc.getLong("repliesCount") ?: 0L).toInt(),
            imageUrl = doc.getString("imageUrl") ?: "",
            authorAvatarUrl = doc.getString("authorAvatarUrl") ?: "",
            ownerUid = doc.getString("userId") ?: ""
        )
    }

    private fun snapshotToComplaintReply(doc: DocumentSnapshot, complaintId: Long): ComplaintReplyEntity {
        return ComplaintReplyEntity(
            id = stableId("complaint_replies", doc.id),
            complaintId = complaintId,
            senderName = doc.getString("senderName") ?: "",
            senderRole = doc.getString("senderRole") ?: "WARGA",
            message = doc.getString("message") ?: "",
            timestamp = doc.getString("timestamp") ?: "",
            imageUrl = doc.getString("imageUrl") ?: "",
            senderAvatarUrl = doc.getString("senderAvatarUrl") ?: "",
            replyToSender = doc.getString("replyToSender") ?: "",
            replyToMessage = doc.getString("replyToMessage") ?: ""
        )
    }

    private fun snapshotToFinance(doc: DocumentSnapshot): FinanceEntity {
        return FinanceEntity(
            id = stableId("finances", doc.id),
            title = doc.getString("title") ?: "",
            type = doc.getString("type") ?: "PEMASUKAN",
            amount = doc.getLong("amount") ?: 0L,
            category = doc.getString("category") ?: "",
            date = doc.getString("date") ?: "",
            period = doc.getString("period") ?: "",
            notes = doc.getString("notes") ?: ""
        )
    }

    private fun snapshotToBill(doc: DocumentSnapshot): BillEntity {
        return BillEntity(
            id = stableId("bills", doc.id),
            monthYear = doc.getString("monthYear") ?: "",
            amount = doc.getLong("amount") ?: 50000L,
            status = doc.getString("status") ?: "PENDING",
            paymentDate = doc.getString("paymentDate") ?: "",
            paymentMethod = doc.getString("paymentMethod") ?: "Transfer Bank / QRIS",
            ownerUid = doc.getString("userId") ?: ""
        )
    }

    private fun snapshotToUmkm(doc: DocumentSnapshot): UmkmEntity {
        return UmkmEntity(
            id = stableId("umkm_products", doc.id),
            title = doc.getString("title") ?: "",
            category = doc.getString("category") ?: "",
            sellerName = doc.getString("sellerName") ?: "",
            description = doc.getString("description") ?: "",
            price = doc.getLong("price") ?: 0L,
            status = doc.getString("status") ?: "READY STOK",
            phone = doc.getString("phone") ?: "",
            ownerUid = doc.getString("userId") ?: ""
        )
    }

    private fun snapshotToOrphan(doc: DocumentSnapshot): OrphanEntity {
        return OrphanEntity(
            id = stableId("orphans", doc.id),
            name = doc.getString("name") ?: "",
            age = doc.getString("age") ?: "",
            education = doc.getString("education") ?: "",
            schoolStatus = doc.getString("schoolStatus") ?: "SEKOLAH",
            guardianName = doc.getString("guardianName") ?: "",
            bansosType = doc.getString("bansosType") ?: ""
        )
    }

    private fun snapshotToNews(doc: DocumentSnapshot): NewsEntity {
        return NewsEntity(
            id = stableId("news", doc.id),
            title = doc.getString("title") ?: "",
            content = doc.getString("content") ?: "",
            category = doc.getString("category") ?: "Umum",
            date = doc.getString("date") ?: "",
            publisher = doc.getString("publisher") ?: ""
        )
    }

    private fun snapshotToProject(doc: DocumentSnapshot): DevelopmentProjectEntity {
        return DevelopmentProjectEntity(
            id = stableId("development_projects", doc.id),
            title = doc.getString("title") ?: "",
            location = doc.getString("location") ?: "",
            budget = doc.getLong("budget") ?: 0L,
            progressPercent = (doc.getLong("progressPercent") ?: 0L).toInt(),
            status = doc.getString("status") ?: "BERJALAN",
            startDate = doc.getString("startDate") ?: "",
            targetDate = doc.getString("targetDate") ?: "",
            sourceOfFunds = doc.getString("sourceOfFunds") ?: "Dana Desa (DDS)"
        )
    }

    private fun snapshotToChatMessage(doc: DocumentSnapshot, myUid: String): ChatMessageEntity {
        val senderId = doc.getString("senderId") ?: ""
        val senderName = doc.getString("senderName") ?: ""
        val recipientName = doc.getString("recipientName") ?: ""
        val isFromMe = senderId == myUid
        return ChatMessageEntity(
            id = stableId("chat_messages", doc.id),
            conversationWith = if (isFromMe) recipientName else senderName,
            senderName = senderName,
            isFromMe = isFromMe,
            message = doc.getString("message") ?: "",
            timestamp = doc.getString("timestamp") ?: "",
            isRead = doc.getBoolean("read") ?: true,
            imageUrl = doc.getString("imageUrl") ?: ""
        )
    }

    private fun snapshotToNotification(doc: DocumentSnapshot): NotificationItemEntity {
        val remoteRef = doc.getString("referenceId") ?: ""
        val notifType = doc.getString("type") ?: "COMPLAINT"
        val mappedRefId = when {
            remoteRef.isBlank() -> 0L
            notifType == "ROLE_CHANGE" -> stableId("users", remoteRef)
            notifType == "COMPLAINT" -> stableId("complaints", remoteRef)
            else -> 0L
        }
        return NotificationItemEntity(
            id = stableId("notifications", doc.id),
            title = doc.getString("title") ?: "",
            message = doc.getString("message") ?: "",
            timeAgo = doc.getString("timeAgo") ?: "Baru saja",
            isRead = doc.getBoolean("read") ?: false,
            type = notifType,
            referenceId = mappedRefId,
            senderName = doc.getString("senderName") ?: "",
            targetRecipient = doc.getString("targetRecipient") ?: "",
            remoteReferenceId = remoteRef
        )
    }

    private fun snapshotToBansosProgram(doc: DocumentSnapshot): BansosProgramEntity {
        return BansosProgramEntity(
            id = stableId("bansos_programs", doc.id),
            name = doc.getString("name") ?: "",
            category = doc.getString("category") ?: "",
            benefitAmount = doc.getString("benefitAmount") ?: "",
            schedule = doc.getString("schedule") ?: "",
            distributionLocation = doc.getString("distributionLocation") ?: "",
            status = doc.getString("status") ?: "DIBUKA",
            quota = (doc.getLong("quota") ?: 0L).toInt(),
            disbursedCount = (doc.getLong("disbursedCount") ?: 0L).toInt(),
            criteria = doc.getString("criteria") ?: "",
            requiredDocuments = doc.getString("requiredDocuments") ?: "",
            description = doc.getString("description") ?: ""
        )
    }

    private suspend fun upsertLoginAliases(
        authEmail: String,
        fullName: String,
        phone: String
    ) {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return
        val resolvedEmail = authEmail.trim().ifBlank { auth.currentUser?.email?.trim().orEmpty() }
        if (resolvedEmail.length < 3 || resolvedEmail.length > 200) return

        val phoneDigits = normalizePhoneDigits(phone)
        if (phoneDigits.length >= 6) {
            upsertSingleAlias("phone_$phoneDigits".take(128), uid, resolvedEmail)
        }

        val nameSlug = normalizeNameSlug(fullName)
        if (nameSlug.isNotBlank()) {
            upsertSingleAlias("name_$nameSlug".take(128), uid, resolvedEmail)
        }
    }

    private suspend fun upsertSingleAlias(aliasId: String, uid: String, authEmail: String) {
        if (aliasId.isBlank() || aliasId.length > 128) return
        val docRef = db.collection("login_aliases").document(aliasId)
        try {
            val existing = docRef.get().await()
            val existingUid = existing.getString("userId")
            if (!existing.exists() || existingUid == uid) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "authEmail" to authEmail.take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("FirestoreDesaRepository", "Alias upsert skipped for $aliasId: ${e.message}")
        }
    }

    private suspend fun cleanupChangedAlias(
        previousRaw: String,
        newRaw: String,
        prefix: String,
        uid: String,
        normalizer: (String) -> String
    ) {
        val oldNorm = normalizer(previousRaw)
        val newNorm = normalizer(newRaw)
        if (oldNorm.isBlank() || oldNorm == newNorm) return
        val oldAliasId = "$prefix$oldNorm".take(128)
        val docRef = db.collection("login_aliases").document(oldAliasId)
        try {
            val snap = docRef.get().await()
            if (snap.exists() && snap.getString("userId") == uid) {
                docRef.delete().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("FirestoreDesaRepository", "Old alias cleanup skipped for $oldAliasId: ${e.message}")
        }
    }

    companion object {
        fun normalizePhoneDigits(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            return if (digits.startsWith("62") && digits.length >= 10) {
                "0" + digits.drop(2)
            } else {
                digits
            }
        }

        fun normalizeNameSlug(raw: String): String {
            return raw.trim()
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(100)
        }
    }
}

package com.example

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.remote.FirestoreDesaRepository
import com.example.data.remote.PendingRegistration
import com.example.data.remote.unwrapFirestoreError
import com.example.data.sync.SyncStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val firestoreRepo: FirestoreDesaRepository,
    private val authUid: String,
    private val authEmail: String,
    private val authEmailVerified: Boolean,
    private val authDisplayName: String,
    private val authPhotoUrl: String,
    private val pendingRegistration: PendingRegistration?,
    private val onNotify: (title: String, message: String) -> Unit = { _, _ -> }
) : ViewModel() {

    private val isBootstrappedEmail =
        authEmail.equals("x.cahtpapos@gmail.com", ignoreCase = true) && authEmailVerified

    private val initialUser = UserEntity(
        id = firestoreRepo.stableId("users", authUid),
        username = pendingRegistration?.phone?.takeIf { it.isNotBlank() }
            ?: authEmail.substringBefore("@").ifBlank { authUid.take(8) },
        fullName = pendingRegistration?.fullName?.trim()?.takeIf { it.isNotBlank() }
            ?: authDisplayName.trim().takeIf { it.isNotBlank() }
            ?: authEmail.substringBefore("@").takeIf { it.isNotBlank() }
            ?: "Warga Desa",
        phone = pendingRegistration?.phone?.trim() ?: "",
        address = pendingRegistration?.let {
            val baseAddr = it.address.trim().ifBlank { "Desa Ukir" }
            "$baseAddr, RT ${it.rt.trim().ifBlank { "01" }} / RW ${it.rw.trim().ifBlank { "04" }}"
        } ?: "",
        role = if (isBootstrappedEmail) "ADMIN" else "WARGA",
        isVerified = true,
        avatarUrl = authPhotoUrl,
        uid = authUid,
        primaryAdmin = isBootstrappedEmail
    )

    private val _uiError = MutableStateFlow<String?>(null)
    val uiError: StateFlow<String?> = _uiError.asStateFlow()

    fun clearUiError() {
        _uiError.value = null
    }

    private fun <T> Flow<T>.toSafeStateFlow(initialValue: T): StateFlow<T> {
        return this
            .catch { err ->
                val root = unwrapFirestoreError(err)
                _uiError.value = root.message ?: "Gagal menyinkronkan data dari Firebase."
                emit(initialValue)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initialValue)
    }

    val currentUser: StateFlow<UserEntity> = firestoreRepo.observeCurrentUser()
        .map { it ?: initialUser }
        .toSafeStateFlow(initialUser)

    private val isAdminFlow: Flow<Boolean> = currentUser
        .map { it.role.equals("ADMIN", ignoreCase = true) }
        .distinctUntilChanged()

    private val _activeScreen = MutableStateFlow("beranda")
    val activeScreen: StateFlow<String> = _activeScreen.asStateFlow()

    private val _selectedComplaint = MutableStateFlow<ComplaintEntity?>(null)
    val selectedComplaint: StateFlow<ComplaintEntity?> = _selectedComplaint.asStateFlow()

    private val _selectedChatUser = MutableStateFlow<String?>(null)
    val selectedChatUser: StateFlow<String?> = _selectedChatUser.asStateFlow()

    private val _selectedUser = MutableStateFlow<UserEntity?>(null)
    val selectedUser: StateFlow<UserEntity?> = _selectedUser.asStateFlow()

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    val citizens: StateFlow<List<CitizenEntity>> = isAdminFlow
        .flatMapLatest { isAdmin -> firestoreRepo.observeCitizens(isAdmin) }
        .toSafeStateFlow(emptyList())

    val letters: StateFlow<List<LetterEntity>> = isAdminFlow
        .flatMapLatest { isAdmin -> firestoreRepo.observeLetters(isAdmin) }
        .toSafeStateFlow(emptyList())

    val complaints: StateFlow<List<ComplaintEntity>> = firestoreRepo.observeComplaints()
        .toSafeStateFlow(emptyList())

    val finances: StateFlow<List<FinanceEntity>> = firestoreRepo.observeFinances()
        .toSafeStateFlow(emptyList())

    val bills: StateFlow<List<BillEntity>> = isAdminFlow
        .flatMapLatest { isAdmin -> firestoreRepo.observeBills(isAdmin) }
        .toSafeStateFlow(emptyList())

    val umkmList: StateFlow<List<UmkmEntity>> = firestoreRepo.observeUmkm()
        .toSafeStateFlow(emptyList())

    val orphans: StateFlow<List<OrphanEntity>> = firestoreRepo.observeOrphans()
        .toSafeStateFlow(emptyList())

    val newsList: StateFlow<List<NewsEntity>> = firestoreRepo.observeNews()
        .toSafeStateFlow(emptyList())

    val projects: StateFlow<List<DevelopmentProjectEntity>> = firestoreRepo.observeProjects()
        .toSafeStateFlow(emptyList())

    val users: StateFlow<List<UserEntity>> = isAdminFlow
        .flatMapLatest { isAdmin -> firestoreRepo.observeUsers(isAdmin) }
        .toSafeStateFlow(emptyList())

    val allMessages: StateFlow<List<ChatMessageEntity>> = firestoreRepo.observeChatMessages()
        .toSafeStateFlow(emptyList())

    val bansosPrograms: StateFlow<List<BansosProgramEntity>> = firestoreRepo.observeBansosPrograms()
        .toSafeStateFlow(emptyList())

    val notifications: StateFlow<List<NotificationItemEntity>> = combine(
        isAdminFlow.flatMapLatest { isAdmin -> firestoreRepo.observeNotifications(isAdmin) },
        currentUser
    ) { all, user ->
        all.filter { notif ->
            val isOwnAction = notif.senderName.isNotBlank() &&
                notif.senderName.equals(user.fullName, ignoreCase = true)
            val targets = notif.targetRecipient
                .split("|")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val matchesTarget = targets.isEmpty() || targets.any { token ->
                when {
                    token.startsWith("ROLE:") -> user.role.equals(token.removePrefix("ROLE:"), ignoreCase = true)
                    token.startsWith("USER:") -> {
                        val targetId = token.removePrefix("USER:")
                        targetId == user.uid || targetId == user.id.toString()
                    }
                    else -> token.equals(user.fullName, ignoreCase = true)
                }
            }
            !isOwnAction && matchesTarget
        }
    }.toSafeStateFlow(emptyList())

    val unreadNotifCount: StateFlow<Int> = notifications
        .map { list -> list.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    private val _complaintReturnScreen = MutableStateFlow<String?>(null)
    private val _userDetailReturnScreen = MutableStateFlow<String?>(null)
    private val _profileReturnScreen = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            val result = firestoreRepo.ensureUserProfileExists(
                email = authEmail,
                isEmailVerified = authEmailVerified,
                displayName = authDisplayName,
                photoUrl = authPhotoUrl,
                pending = pendingRegistration
            )
            result.onFailure { err ->
                _uiError.value = err.message ?: "Gagal menyiapkan profil pengguna di Firebase."
            }
        }
    }

    private fun handleMutationResult(result: Result<Unit>, fallbackMsg: String) {
        result.onFailure { err ->
            _uiError.value = err.message ?: fallbackMsg
        }
    }

    fun navigateTo(screen: String) {
        _profileReturnScreen.value = null
        _activeScreen.value = screen
    }

    fun closeProfile() {
        val returnScreen = _profileReturnScreen.value
        _profileReturnScreen.value = null
        if (!returnScreen.isNullOrBlank() && returnScreen != "profil") {
            _activeScreen.value = returnScreen
        } else {
            _activeScreen.value = "beranda"
        }
    }

    fun selectComplaint(complaint: ComplaintEntity?) {
        _complaintReturnScreen.value = null
        _selectedComplaint.value = complaint
    }

    fun openComplaintFromNotification(notif: NotificationItemEntity) {
        viewModelScope.launch {
            firestoreRepo.markNotificationAsRead(notif.id)
        }
        val list = complaints.value
        val target = (if (notif.referenceId > 0L) list.firstOrNull { it.id == notif.referenceId } else null)
            ?: list.firstOrNull { notif.message.contains(it.title, ignoreCase = true) }
            ?: list.firstOrNull()
        if (target != null) {
            _complaintReturnScreen.value = "notifikasi"
            _selectedComplaint.value = target
        } else {
            _complaintReturnScreen.value = null
        }
        _activeScreen.value = "pengaduan"
    }

    fun openUserFromNotification(notif: NotificationItemEntity) {
        viewModelScope.launch {
            firestoreRepo.markNotificationAsRead(notif.id)
        }
        val allUsers = users.value
        val cur = currentUser.value
        val byUid = if (notif.remoteReferenceId.isNotBlank()) {
            allUsers.firstOrNull { it.uid == notif.remoteReferenceId }
                ?: if (cur.uid == notif.remoteReferenceId) cur else null
        } else null

        val byId = byUid ?: if (notif.referenceId > 0L) {
            allUsers.firstOrNull { it.id == notif.referenceId }
                ?: if (cur.id == notif.referenceId) cur else null
        } else {
            null
        }
        val target = byId ?: run {
            val regex = Regex("Peran untuk (.+?) telah diubah", RegexOption.IGNORE_CASE)
            val extractedName = regex.find(notif.message)?.groupValues?.getOrNull(1)?.trim()
            if (!extractedName.isNullOrBlank()) {
                findUserByName(extractedName)
            } else {
                allUsers.firstOrNull { notif.message.contains(it.fullName, ignoreCase = true) }
            }
        }
        if (target != null) {
            openUserDetail(target)
        } else {
            _activeScreen.value = "pengguna"
        }
    }

    fun closeComplaintDetail() {
        val returnScreen = _complaintReturnScreen.value
        _complaintReturnScreen.value = null
        _selectedComplaint.value = null
        if (!returnScreen.isNullOrBlank()) {
            _activeScreen.value = returnScreen
        }
    }

    fun markNotificationAsRead(id: Long) {
        viewModelScope.launch {
            firestoreRepo.markNotificationAsRead(id)
        }
    }

    fun selectChatUser(userName: String?) {
        _selectedChatUser.value = userName?.let { resolveCanonicalChatPartner(it, users.value) }
    }

    fun selectUser(user: UserEntity?) {
        _userDetailReturnScreen.value = null
        _selectedUser.value = user
    }

    private fun isCurrentUserTarget(user: UserEntity): Boolean {
        val cur = currentUser.value
        return (user.uid.isNotBlank() && user.uid == cur.uid) ||
            (user.id != 0L && user.id == cur.id) ||
            user.fullName.equals(cur.fullName, ignoreCase = true) ||
            (user.username.isNotBlank() && user.username.equals(cur.username, ignoreCase = true))
    }

    fun openUserDetail(user: UserEntity) {
        val current = _activeScreen.value
        if (isCurrentUserTarget(user)) {
            if (current != "profil" && current != "detail_pengguna") {
                _profileReturnScreen.value = current
            }
            _selectedUser.value = null
            _userDetailReturnScreen.value = null
            _activeScreen.value = "profil"
            return
        }
        if (current != "detail_pengguna") {
            _userDetailReturnScreen.value = current
        }
        _selectedUser.value = user
        _activeScreen.value = "detail_pengguna"
    }

    fun openUserDetailByName(rawName: String) {
        val cleaned = rawName
            .trim()
            .removePrefix("Diterbitkan oleh ")
            .removePrefix("Halo, ")
            .removePrefix("Pemohon: ")
            .removePrefix("@")
            .trim()
        if (cleaned.isEmpty()) return

        val matchedUser = findUserByName(cleaned)
        if (matchedUser != null) {
            openUserDetail(matchedUser)
            return
        }

        val matchedCitizen = citizens.value.firstOrNull {
            it.name.equals(cleaned, ignoreCase = true)
        }
        val fallbackUser = UserEntity(
            id = 0L,
            username = cleaned.lowercase().replace(" ", ""),
            fullName = matchedCitizen?.name ?: cleaned,
            phone = "-",
            address = if (matchedCitizen != null) {
                "${matchedCitizen.address} (RT ${matchedCitizen.rt}/RW ${matchedCitizen.rw})"
            } else {
                "Desa Ukir"
            },
            role = if (cleaned.contains("admin", ignoreCase = true)) "ADMIN" else "WARGA",
            isVerified = matchedCitizen?.isVerified ?: false
        )
        openUserDetail(fallbackUser)
    }

    private fun findUserByName(cleanedName: String): UserEntity? {
        val all = users.value
        val cur = currentUser.value

        if (cur.fullName.equals(cleanedName, ignoreCase = true) ||
            cur.username.equals(cleanedName, ignoreCase = true) ||
            (cleanedName.endsWith("...") && cur.fullName.startsWith(cleanedName.removeSuffix("...").trim(), ignoreCase = true))
        ) {
            return cur
        }

        val candidates = if (all.any { it.uid == cur.uid || it.id == cur.id }) all else all + cur

        candidates.firstOrNull {
            it.fullName.equals(cleanedName, ignoreCase = true) ||
                it.username.equals(cleanedName, ignoreCase = true)
        }?.let { return it }

        if (cleanedName.endsWith("...")) {
            val prefix = cleanedName.removeSuffix("...").trim()
            if (prefix.isNotEmpty()) {
                candidates.firstOrNull {
                    it.fullName.startsWith(prefix, ignoreCase = true)
                }?.let { return it }
            }
        }

        if (cleanedName.contains("admin", ignoreCase = true)) {
            candidates.firstOrNull { it.role.equals("ADMIN", ignoreCase = true) }?.let { return it }
        }

        return null
    }

    fun closeUserDetail() {
        val returnScreen = _userDetailReturnScreen.value
        _userDetailReturnScreen.value = null
        _selectedUser.value = null
        if (!returnScreen.isNullOrBlank() && returnScreen != "detail_pengguna") {
            _activeScreen.value = returnScreen
        } else {
            _activeScreen.value = "beranda"
        }
    }

    fun getRepliesForComplaint(complaintId: Long): Flow<List<ComplaintReplyEntity>> {
        return firestoreRepo.observeComplaintReplies(complaintId)
            .catch { err ->
                val root = unwrapFirestoreError(err)
                _uiError.value = root.message ?: "Gagal memuat tanggapan pengaduan."
                emit(emptyList())
            }
    }

    fun getMessagesWith(userName: String): Flow<List<ChatMessageEntity>> {
        return combine(allMessages, users) { messages, userList ->
            messages.filter { msg ->
                isSameChatPartner(msg.conversationWith, userName, userList)
            }
        }
    }

    fun updateProfile(
        name: String,
        username: String,
        phone: String,
        address: String
    ) {
        val previousUser = currentUser.value
        val cleanedName = name.trim()
        if (cleanedName.isBlank()) return

        viewModelScope.launch {
            val result = firestoreRepo.updateProfile(
                previousUser = previousUser,
                name = cleanedName,
                username = username,
                phone = phone,
                address = address
            )
            handleMutationResult(result, "Gagal memperbarui profil.")
        }
    }

    fun updateAvatar(avatarUri: String) {
        viewModelScope.launch {
            val result = firestoreRepo.updateAvatar(avatarUri)
            handleMutationResult(result, "Gagal memperbarui foto profil.")
        }
    }

    fun changeUserRole(targetUser: UserEntity, newRole: String) {
        if (!isCurrentUserAdmin() || isPrimaryAdmin(targetUser)) return
        viewModelScope.launch {
            val actor = currentUser.value
            val result = firestoreRepo.changeUserRole(targetUser, newRole, actor.fullName)
            result.onSuccess {
                if (_selectedUser.value?.id == targetUser.id || _selectedUser.value?.uid == targetUser.uid) {
                    _selectedUser.value = targetUser.copy(role = newRole)
                }
            }
            handleMutationResult(result, "Gagal mengubah peran pengguna.")
        }
    }

    fun deleteUser(targetUser: UserEntity) {
        if (!isCurrentUserAdmin() || isPrimaryAdmin(targetUser)) return
        if (targetUser.uid == authUid || targetUser.id == currentUser.value.id) return
        viewModelScope.launch {
            val result = firestoreRepo.deleteUser(targetUser)
            result.onSuccess {
                if (_selectedUser.value?.id == targetUser.id || _selectedUser.value?.uid == targetUser.uid) {
                    _selectedUser.value = null
                }
            }
            handleMutationResult(result, "Gagal menghapus pengguna.")
        }
    }

    private fun isCurrentUserAdmin(): Boolean =
        currentUser.value.role.equals("ADMIN", ignoreCase = true)

    fun addCitizen(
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
    ) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val result = firestoreRepo.addCitizen(
                name = name,
                nik = nik,
                noKk = noKk,
                address = address,
                rt = rt,
                rw = rw,
                familyRatio = familyRatio,
                gender = gender,
                birthInfo = birthInfo,
                occupation = occupation,
                religion = religion,
                bansos = bansos
            )
            handleMutationResult(result, "Gagal menambahkan data warga.")
        }
    }

    fun updateCitizen(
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
    ) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val result = firestoreRepo.updateCitizen(
                citizen = citizen,
                name = name,
                nik = nik,
                noKk = noKk,
                address = address,
                rt = rt,
                rw = rw,
                familyRatio = familyRatio,
                gender = gender,
                birthInfo = birthInfo,
                occupation = occupation,
                religion = religion,
                bansos = bansos
            )
            handleMutationResult(result, "Gagal memperbarui data warga.")
        }
    }

    fun deleteCitizen(citizen: CitizenEntity) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val result = firestoreRepo.deleteCitizen(citizen)
            handleMutationResult(result, "Gagal menghapus data warga.")
        }
    }

    fun submitLetter(letterType: String, purpose: String) {
        viewModelScope.launch {
            val user = currentUser.value
            val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
            val letterNumber = "470/" + (100..999).random() + "/DS-UKR/" +
                SimpleDateFormat("MM/yyyy", Locale.getDefault()).format(Date())
            val ownCitizen = citizens.value.firstOrNull {
                it.ownerUid == authUid || it.name.equals(user.fullName, ignoreCase = true)
            }
            val result = firestoreRepo.submitLetter(
                letterType = letterType,
                purpose = purpose,
                citizenName = user.fullName,
                citizenNik = ownCitizen?.nik ?: "",
                citizenAddress = user.address.ifBlank { ownCitizen?.address ?: "Desa Ukir" },
                requestDate = dateStr,
                letterNumber = letterNumber
            )
            result.onSuccess {
                onNotify(
                    "Pengajuan Surat Terkirim",
                    "Pengajuan $letterType Anda telah diterima oleh sistem pelayanan desa."
                )
            }
            handleMutationResult(result, "Gagal mengirim pengajuan surat.")
        }
    }

    fun updateLetterStatus(letter: LetterEntity, newStatus: String, notes: String = "") {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val result = firestoreRepo.updateLetterStatus(letter, newStatus, notes)
            result.onSuccess {
                onNotify(
                    "Pembaruan Status Surat",
                    "Status ${letter.letterType} (${letter.citizenName}) kini menjadi $newStatus."
                )
            }
            handleMutationResult(result, "Gagal memperbarui status surat.")
        }
    }

    fun deleteLetter(id: Long) {
        viewModelScope.launch {
            val result = firestoreRepo.deleteLetter(id)
            handleMutationResult(result, "Gagal menghapus pengajuan surat.")
        }
    }

    fun submitComplaint(
        title: String,
        description: String,
        category: String,
        imageUrl: String = ""
    ) {
        viewModelScope.launch {
            val user = currentUser.value
            val dateStr = SimpleDateFormat("d/M/yyyy", Locale.getDefault()).format(Date())
            val result = firestoreRepo.submitComplaint(
                title = title,
                description = description,
                category = category,
                imageUrl = imageUrl,
                authorName = user.fullName,
                authorAvatarUrl = user.avatarUrl,
                dateStr = dateStr
            )
            result.onSuccess {
                onNotify(
                    "Pengaduan Diterima",
                    "Laporan \"$title\" telah dicatat di server Firebase."
                )
            }
            handleMutationResult(result, "Gagal mengirim pengaduan.")
        }
    }

    fun updateComplaintStatus(complaint: ComplaintEntity, newStatus: String) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val actor = currentUser.value
            val result = firestoreRepo.updateComplaintStatus(complaint, newStatus, actor.fullName)
            handleMutationResult(result, "Gagal memperbarui status pengaduan.")
        }
    }

    fun triggerCloudSync() {
        val timeStr = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        _syncStatus.value = SyncStatus.Success(
            "Terhubung langsung ke Firebase Firestore secara real-time.",
            timeStr
        )
    }

    fun addComplaintReply(
        complaintId: Long,
        message: String,
        imageUrl: String = "",
        replyToSender: String = "",
        replyToMessage: String = ""
    ) {
        val complaint = _selectedComplaint.value?.takeIf { it.id == complaintId }
            ?: complaints.value.firstOrNull { it.id == complaintId }
            ?: return
        viewModelScope.launch {
            val user = currentUser.value
            val timeStr = SimpleDateFormat("d/M/yyyy HH:mm", Locale.getDefault()).format(Date())
            val result = firestoreRepo.addComplaintReply(
                complaint = complaint,
                senderName = user.fullName,
                senderRole = user.role,
                senderAvatarUrl = user.avatarUrl,
                message = message,
                imageUrl = imageUrl,
                replyToSender = replyToSender,
                replyToMessage = replyToMessage,
                timestamp = timeStr
            )
            handleMutationResult(result, "Gagal mengirim tanggapan.")
        }
    }

    fun deleteComplaint(id: Long) {
        viewModelScope.launch {
            val result = firestoreRepo.deleteComplaint(id)
            result.onSuccess {
                if (_selectedComplaint.value?.id == id) {
                    _selectedComplaint.value = null
                }
            }
            handleMutationResult(result, "Gagal menghapus pengaduan.")
        }
    }

    fun addFinanceTransaction(title: String, type: String, amount: Long, category: String, notes: String) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
            val periodStr = SimpleDateFormat("MMMM yyyy", Locale("id", "ID")).format(Date())
            val result = firestoreRepo.addFinanceTransaction(title, type, amount, category, dateStr, periodStr, notes)
            handleMutationResult(result, "Gagal menyimpan transaksi keuangan.")
        }
    }

    fun deleteFinance(id: Long) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val result = firestoreRepo.deleteFinance(id)
            handleMutationResult(result, "Gagal menghapus transaksi.")
        }
    }

    fun payBill(bill: BillEntity) {
        viewModelScope.launch {
            val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
            val periodStr = SimpleDateFormat("MMMM yyyy", Locale("id", "ID")).format(Date())
            val result = firestoreRepo.payBill(bill, currentUser.value.fullName, dateStr, periodStr)
            result.onSuccess {
                onNotify(
                    "Pembayaran Iuran Lunas",
                    "Iuran ${bill.monthYear} telah berhasil dibayarkan."
                )
            }
            handleMutationResult(result, "Gagal memproses pembayaran iuran.")
        }
    }

    fun addUmkmProduct(title: String, category: String, seller: String, desc: String, price: Long, phone: String) {
        viewModelScope.launch {
            val result = firestoreRepo.addUmkmProduct(title, category, seller, desc, price, phone)
            handleMutationResult(result, "Gagal menambahkan produk UMKM.")
        }
    }

    fun deleteUmkm(id: Long) {
        viewModelScope.launch {
            val result = firestoreRepo.deleteUmkm(id)
            handleMutationResult(result, "Gagal menghapus produk UMKM.")
        }
    }

    fun addOrphan(name: String, age: String, education: String, schoolStatus: String, guardian: String, bansos: String) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val result = firestoreRepo.addOrphan(name, age, education, schoolStatus, guardian, bansos)
            handleMutationResult(result, "Gagal menambahkan data anak yatim.")
        }
    }

    fun deleteOrphan(id: Long) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val result = firestoreRepo.deleteOrphan(id)
            handleMutationResult(result, "Gagal menghapus data anak yatim.")
        }
    }

    fun addNews(title: String, content: String, category: String) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val dateStr = SimpleDateFormat("d MMMM yyyy", Locale("id", "ID")).format(Date())
            val result = firestoreRepo.addNews(
                title = title,
                content = content,
                category = category,
                dateStr = dateStr,
                publisher = "Diterbitkan oleh ${currentUser.value.fullName}"
            )
            result.onSuccess {
                onNotify("Pengumuman Desa Baru", title)
            }
            handleMutationResult(result, "Gagal menerbitkan pengumuman.")
        }
    }

    fun deleteNews(id: Long) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val result = firestoreRepo.deleteNews(id)
            handleMutationResult(result, "Gagal menghapus pengumuman.")
        }
    }

    fun addProject(title: String, location: String, budget: Long, progress: Int, status: String, targetDate: String, funds: String) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val startDate = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID")).format(Date())
            val result = firestoreRepo.addProject(title, location, budget, progress, status, startDate, targetDate, funds)
            handleMutationResult(result, "Gagal menambahkan proyek pembangunan.")
        }
    }

    fun updateProjectProgress(project: DevelopmentProjectEntity, newProgress: Int, newStatus: String) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val result = firestoreRepo.updateProjectProgress(project, newProgress, newStatus)
            handleMutationResult(result, "Gagal memperbarui progres proyek.")
        }
    }

    fun sendMessage(toUser: String, messageText: String, imageUrl: String = "") {
        viewModelScope.launch {
            val user = currentUser.value
            val userList = users.value
            val canonicalRecipient = resolveCanonicalChatPartner(toUser, userList)

            val recipientUser = userList.firstOrNull { candidate ->
                candidate.uid != authUid && (
                    candidate.fullName.equals(canonicalRecipient, ignoreCase = true) ||
                        (candidate.username.isNotBlank() && candidate.username.equals(canonicalRecipient, ignoreCase = true)) ||
                        candidate.fullName.equals(toUser.trim(), ignoreCase = true)
                    )
            } ?: if (canonicalRecipient.contains("admin", ignoreCase = true) || toUser.contains("admin", ignoreCase = true)) {
                userList.firstOrNull { it.uid != authUid && isPrimaryAdmin(it) }
                    ?: userList.firstOrNull { it.uid != authUid && it.role.equals("ADMIN", ignoreCase = true) }
            } else {
                null
            }

            val recipientUid = recipientUser?.uid?.takeIf { it.isNotBlank() }
                ?: recipientUser?.let { firestoreRepo.resolveDocId("users", it.id) }
                ?: ""

            if (recipientUid.isBlank()) {
                _uiError.value = "Pengguna tujuan belum ditemukan di Firebase."
                return@launch
            }

            val timeStr = SimpleDateFormat("d MMM HH.mm", Locale("id", "ID")).format(Date())
            val result = firestoreRepo.sendMessage(
                senderName = user.fullName,
                recipientUid = recipientUid,
                recipientName = recipientUser?.fullName?.ifBlank { canonicalRecipient } ?: canonicalRecipient,
                messageText = messageText,
                imageUrl = imageUrl,
                timeStr = timeStr
            )
            handleMutationResult(result, "Gagal mengirim pesan.")
        }
    }

    fun deleteConversation(partnerName: String) {
        viewModelScope.launch {
            val result = firestoreRepo.deleteConversation(partnerName, users.value)
            handleMutationResult(result, "Gagal menghapus percakapan.")
        }
    }

    fun markAllNotificationsAsRead() {
        viewModelScope.launch {
            notifications.value.filter { !it.isRead }.forEach { notif ->
                firestoreRepo.markNotificationAsRead(notif.id)
            }
        }
    }

    fun addBansosProgram(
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
    ) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val result = firestoreRepo.addBansosProgram(
                name,
                category,
                benefitAmount,
                schedule,
                distributionLocation,
                status,
                quota,
                criteria,
                requiredDocuments,
                description
            )
            handleMutationResult(result, "Gagal menambahkan program bansos.")
        }
    }

    fun updateBansosProgramStatus(program: BansosProgramEntity, newStatus: String, newDisbursedCount: Int) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val result = firestoreRepo.updateBansosProgramStatus(program, newStatus, newDisbursedCount)
            handleMutationResult(result, "Gagal memperbarui status bansos.")
        }
    }

    fun deleteBansosProgram(id: Long) {
        if (!isCurrentUserAdmin()) return
        viewModelScope.launch {
            val result = firestoreRepo.deleteBansosProgram(id)
            handleMutationResult(result, "Gagal menghapus program bansos.")
        }
    }
}

fun resolveCanonicalChatPartner(rawName: String, users: List<UserEntity>): String {
    val cleaned = rawName.trim()
    if (cleaned.isEmpty()) return ""

    users.firstOrNull {
        it.fullName.equals(cleaned, ignoreCase = true) ||
            (it.username.isNotBlank() && it.username.equals(cleaned, ignoreCase = true))
    }?.let { return it.fullName }

    if (cleaned.endsWith("...")) {
        val prefix = cleaned.removeSuffix("...").trim()
        if (prefix.length >= 3) {
            users.firstOrNull {
                it.fullName.startsWith(prefix, ignoreCase = true)
            }?.let { return it.fullName }
        }
    }

    if (cleaned.length >= 3) {
        val wordMatches = users.filter {
            it.fullName.startsWith("$cleaned ", ignoreCase = true)
        }
        if (wordMatches.size == 1) {
            return wordMatches.first().fullName
        }
        if (cleaned.equals("Administrator", ignoreCase = true) || cleaned.equals("Admin", ignoreCase = true)) {
            users.firstOrNull { isPrimaryAdmin(it) }?.let { return it.fullName }
            users.firstOrNull { it.role.equals("ADMIN", ignoreCase = true) }?.let { return it.fullName }
        }
    }

    return cleaned
}

fun isSameChatPartner(partnerA: String, partnerB: String, users: List<UserEntity>): Boolean {
    val a = partnerA.trim()
    val b = partnerB.trim()
    if (a.isEmpty() || b.isEmpty()) return false
    if (a.equals(b, ignoreCase = true)) return true

    val canonicalA = resolveCanonicalChatPartner(a, users)
    val canonicalB = resolveCanonicalChatPartner(b, users)
    if (canonicalA.equals(canonicalB, ignoreCase = true)) return true

    if (a.endsWith("...")) {
        val prefix = a.removeSuffix("...").trim()
        if (prefix.length >= 3 && b.startsWith(prefix, ignoreCase = true)) return true
    }
    if (b.endsWith("...")) {
        val prefix = b.removeSuffix("...").trim()
        if (prefix.length >= 3 && a.startsWith(prefix, ignoreCase = true)) return true
    }
    return false
}

fun isPrimaryAdmin(user: UserEntity): Boolean {
    return user.primaryAdmin ||
        user.username.equals("admin", ignoreCase = true)
}

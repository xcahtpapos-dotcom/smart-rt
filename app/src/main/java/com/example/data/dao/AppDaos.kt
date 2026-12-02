package com.example.data.dao

import androidx.room.*
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

@Dao
interface CitizenDao {
    @Query("SELECT * FROM citizens ORDER BY name ASC")
    fun getAllCitizens(): Flow<List<CitizenEntity>>

    @Query("SELECT * FROM citizens ORDER BY name ASC")
    suspend fun getCitizensList(): List<CitizenEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCitizen(citizen: CitizenEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCitizens(citizens: List<CitizenEntity>)

    @Update
    suspend fun updateCitizen(citizen: CitizenEntity)

    @Delete
    suspend fun deleteCitizen(citizen: CitizenEntity)
}

@Dao
interface LetterDao {
    @Query("SELECT * FROM letters ORDER BY id DESC")
    fun getAllLetters(): Flow<List<LetterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLetter(letter: LetterEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllLetters(letters: List<LetterEntity>)

    @Update
    suspend fun updateLetter(letter: LetterEntity)

    @Query("DELETE FROM letters WHERE id = :id")
    suspend fun deleteLetterById(id: Long)
}

@Dao
interface ComplaintDao {
    @Query("SELECT * FROM complaints ORDER BY id DESC")
    fun getAllComplaints(): Flow<List<ComplaintEntity>>

    @Query("SELECT * FROM complaints ORDER BY id DESC")
    suspend fun getComplaintsList(): List<ComplaintEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComplaint(complaint: ComplaintEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllComplaints(complaints: List<ComplaintEntity>)

    @Update
    suspend fun updateComplaint(complaint: ComplaintEntity)

    @Query("DELETE FROM complaints WHERE id = :id")
    suspend fun deleteComplaintById(id: Long)

    @Query("SELECT * FROM complaint_replies WHERE complaintId = :complaintId ORDER BY id ASC")
    fun getRepliesForComplaint(complaintId: Long): Flow<List<ComplaintReplyEntity>>

    @Query("SELECT * FROM complaint_replies WHERE complaintId = :complaintId ORDER BY id ASC")
    suspend fun getRepliesListForComplaint(complaintId: Long): List<ComplaintReplyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReply(reply: ComplaintReplyEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplies(replies: List<ComplaintReplyEntity>)

    @Query("UPDATE complaints SET repliesCount = (SELECT COUNT(*) FROM complaint_replies WHERE complaintId = :complaintId) WHERE id = :complaintId")
    suspend fun syncRepliesCount(complaintId: Long)
}

@Dao
interface FinanceDao {
    @Query("SELECT * FROM finances ORDER BY id DESC")
    fun getAllFinances(): Flow<List<FinanceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinance(finance: FinanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllFinances(finances: List<FinanceEntity>)

    @Query("DELETE FROM finances WHERE id = :id")
    suspend fun deleteFinanceById(id: Long)
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills ORDER BY id ASC")
    fun getAllBills(): Flow<List<BillEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBill(bill: BillEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllBills(bills: List<BillEntity>)

    @Update
    suspend fun updateBill(bill: BillEntity)
}

@Dao
interface UmkmDao {
    @Query("SELECT * FROM umkm_products ORDER BY id DESC")
    fun getAllUmkm(): Flow<List<UmkmEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUmkm(item: UmkmEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllUmkm(items: List<UmkmEntity>)

    @Query("DELETE FROM umkm_products WHERE id = :id")
    suspend fun deleteUmkmById(id: Long)
}

@Dao
interface OrphanDao {
    @Query("SELECT * FROM orphans ORDER BY name ASC")
    fun getAllOrphans(): Flow<List<OrphanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrphan(orphan: OrphanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllOrphans(orphans: List<OrphanEntity>)

    @Query("DELETE FROM orphans WHERE id = :id")
    suspend fun deleteOrphanById(id: Long)
}

@Dao
interface NewsDao {
    @Query("SELECT * FROM news ORDER BY id DESC")
    fun getAllNews(): Flow<List<NewsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNews(news: NewsEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllNews(items: List<NewsEntity>)

    @Query("DELETE FROM news WHERE id = :id")
    suspend fun deleteNewsById(id: Long)
}

@Dao
interface DevelopmentDao {
    @Query("SELECT * FROM development_projects ORDER BY id ASC")
    fun getAllProjects(): Flow<List<DevelopmentProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: DevelopmentProjectEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllProjects(projects: List<DevelopmentProjectEntity>)

    @Update
    suspend fun updateProject(project: DevelopmentProjectEntity)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY id ASC")
    fun getAllMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE conversationWith = :conversationWith ORDER BY id ASC")
    fun getMessagesWith(conversationWith: String): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMessages(messages: List<ChatMessageEntity>)

    @Query("DELETE FROM chat_messages WHERE conversationWith = :conversationWith")
    suspend fun deleteConversation(conversationWith: String)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY id DESC")
    fun getAllNotifications(): Flow<List<NotificationItemEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun getUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notif: NotificationItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllNotifications(notifs: List<NotificationItemEntity>)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllAsRead()

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markAsRead(id: Long)
}

@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY id ASC")
    fun getAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users ORDER BY id ASC")
    suspend fun getAllUsersList(): List<UserEntity>

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: Long): UserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllUsers(users: List<UserEntity>)

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("DELETE FROM users WHERE id = :id")
    suspend fun deleteUserById(id: Long)
}

@Dao
interface BansosDao {
    @Query("SELECT * FROM bansos_programs ORDER BY id ASC")
    fun getAllBansosPrograms(): Flow<List<BansosProgramEntity>>

    @Query("SELECT COUNT(*) FROM bansos_programs")
    suspend fun getBansosCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBansosProgram(program: BansosProgramEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllBansosPrograms(programs: List<BansosProgramEntity>)

    @Update
    suspend fun updateBansosProgram(program: BansosProgramEntity)

    @Query("DELETE FROM bansos_programs WHERE id = :id")
    suspend fun deleteBansosProgramById(id: Long)
}

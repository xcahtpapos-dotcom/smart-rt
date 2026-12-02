package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String = "",
    val fullName: String,
    val phone: String = "",
    val address: String = "",
    val role: String = "WARGA", // "ADMIN" or "WARGA"
    val isVerified: Boolean = true,
    val avatarUrl: String = "",
    val uid: String = "",
    val primaryAdmin: Boolean = false
)

@Entity(tableName = "citizens")
data class CitizenEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nik: String = "",
    val noKk: String = "",
    val name: String,
    val address: String = "",
    val rt: String = "01",
    val rw: String = "04",
    val familyRatio: String = "1 / 4",
    val gender: String = "Laki-laki",
    val birthInfo: String = "",
    val occupation: String = "",
    val religion: String = "Islam",
    val bansosStatus: String = "Non-Bansos",
    val isVerified: Boolean = true,
    val ownerUid: String = ""
)

@Entity(tableName = "letters")
data class LetterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val letterType: String,
    val purpose: String,
    val citizenName: String,
    val citizenNik: String = "",
    val citizenAddress: String = "",
    val status: String = "MENUNGGU", // "MENUNGGU", "DIPROSES", "SELESAI", "DITOLAK"
    val requestDate: String,
    val letterNumber: String = "",
    val adminNotes: String = "",
    val ownerUid: String = ""
)

@Entity(tableName = "complaints")
data class ComplaintEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val authorName: String,
    val date: String,
    val status: String = "DIPROSES", // "MENUNGGU", "DIPROSES", "SELESAI"
    val category: String = "Umum",
    val repliesCount: Int = 0,
    val imageUrl: String = "",
    val authorAvatarUrl: String = "",
    val ownerUid: String = ""
)

@Entity(tableName = "complaint_replies")
data class ComplaintReplyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val complaintId: Long,
    val senderName: String,
    val senderRole: String, // "ADMIN" or "WARGA"
    val message: String,
    val timestamp: String,
    val imageUrl: String = "",
    val senderAvatarUrl: String = "",
    val replyToSender: String = "",
    val replyToMessage: String = ""
)

@Entity(tableName = "finances")
data class FinanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String, // "PEMASUKAN" or "PENGELUARAN"
    val amount: Long,
    val category: String,
    val date: String,
    val period: String = "",
    val notes: String = ""
)

@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val monthYear: String,
    val amount: Long = 50000,
    val status: String, // "LUNAS", "PENDING"
    val paymentDate: String = "",
    val paymentMethod: String = "Transfer Bank / QRIS",
    val ownerUid: String = ""
)

@Entity(tableName = "umkm_products")
data class UmkmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val sellerName: String,
    val description: String,
    val price: Long = 0,
    val status: String = "READY STOK",
    val phone: String = "",
    val ownerUid: String = ""
)

@Entity(tableName = "orphans")
data class OrphanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val age: String = "",
    val education: String = "SD",
    val schoolStatus: String = "SEKOLAH", // "SEKOLAH" or "BELUM SEKOLAH"
    val guardianName: String = "",
    val bansosType: String = "Santunan Yatim & Beasiswa Desa"
)

@Entity(tableName = "news")
data class NewsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val category: String = "Umum",
    val date: String = "",
    val publisher: String = ""
)

@Entity(tableName = "development_projects")
data class DevelopmentProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val location: String,
    val budget: Long,
    val progressPercent: Int,
    val status: String, // "PERENCANAAN", "BERJALAN", "SELESAI"
    val startDate: String,
    val targetDate: String,
    val sourceOfFunds: String = "Dana Desa (DDS)"
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationWith: String,
    val senderName: String,
    val isFromMe: Boolean,
    val message: String,
    val timestamp: String,
    val isRead: Boolean = true,
    val imageUrl: String = ""
)

@Entity(tableName = "notifications")
data class NotificationItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val timeAgo: String = "Baru saja",
    val isRead: Boolean = false,
    val type: String = "COMPLAINT",
    val referenceId: Long = 0L,
    val senderName: String = "",
    val targetRecipient: String = "",
    val remoteReferenceId: String = ""
)

@Entity(tableName = "bansos_programs")
data class BansosProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val benefitAmount: String,
    val schedule: String,
    val distributionLocation: String,
    val status: String, // "DISALURKAN", "TERJADWAL", "SELESAI", "DIBUKA"
    val quota: Int,
    val disbursedCount: Int,
    val criteria: String,
    val requiredDocuments: String,
    val description: String
)

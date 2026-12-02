package com.example.data.sync

sealed class SyncStatus {
    object Idle : SyncStatus()
    data class Syncing(val message: String = "Menyinkronkan data...") : SyncStatus()
    data class Success(val message: String, val timestamp: String) : SyncStatus()
    data class Error(val errorMessage: String) : SyncStatus()
}

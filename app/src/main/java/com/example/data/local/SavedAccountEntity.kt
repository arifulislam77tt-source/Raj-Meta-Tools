package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_accounts")
data class SavedAccountEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val country: String,
    val number: String,
    val password: String,
    val cookies: String,
    val twoFa: String,
    val email: String = "",
    val proxy: String = "",
    val savedAt: String,
    val format: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

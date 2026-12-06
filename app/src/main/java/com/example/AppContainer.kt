package com.example

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.repository.WarehouseRepository

class AppContainer(context: Context) {
    private val database: AppDatabase by lazy { AppDatabase.getInstance(context) }
    val repository: WarehouseRepository by lazy { WarehouseRepository(database) }
}

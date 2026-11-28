package com.silentdt.rovela

import android.app.Application
import com.silentdt.rovela.data.backup.RovelaBackupManager
import com.silentdt.rovela.data.local.RovelaDatabase
import com.silentdt.rovela.data.repository.LocalRovelaRepository
import com.silentdt.rovela.data.repository.RovelaRepository

class RovelaApplication : Application() {
    lateinit var database: RovelaDatabase
        private set

    lateinit var repository: RovelaRepository
        private set

    lateinit var backupManager: RovelaBackupManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = RovelaDatabase.create(this)
        repository = LocalRovelaRepository(database = database)
        backupManager = RovelaBackupManager(backupStore = repository)
    }
}

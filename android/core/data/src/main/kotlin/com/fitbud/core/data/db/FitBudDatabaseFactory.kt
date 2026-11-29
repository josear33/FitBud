package com.fitbud.core.data.db

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.fitbud.core.data.security.KeystorePassphraseManager
import dagger.hilt.android.qualifiers.ApplicationContext
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds the encrypted [FitBudDatabase] configured for low-latency writes and fast reads:
 * - Android Keystore-wrapped 256-bit SQLCipher passphrase
 * - Write-Ahead Logging (WAL)
 * - PRAGMA synchronous = NORMAL for fast non-blocking commits
 * - PRAGMA temp_store = MEMORY and 16 MB page cache
 */
@Singleton
class FitBudDatabaseFactory
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val passphraseManager: KeystorePassphraseManager,
    ) {
        /**
         * Creates and configures the singleton [FitBudDatabase] instance.
         */
        fun create(databaseName: String = DATABASE_NAME): FitBudDatabase {
            System.loadLibrary(SQLCIPHER_LIBRARY_NAME)
            val passphrase = passphraseManager.getOrCreateDatabasePassphrase()
            val openHelperFactory =
                try {
                    SupportOpenHelperFactory(passphrase)
                } finally {
                    passphrase.fill(0)
                }

            return Room
                .databaseBuilder(
                    context,
                    FitBudDatabase::class.java,
                    databaseName,
                ).openHelperFactory(openHelperFactory)
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .fallbackToDestructiveMigration()
                .addCallback(PerformancePragmaCallback())
                .build()
        }

        private class PerformancePragmaCallback : RoomDatabase.Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                db.execSQL("PRAGMA synchronous = NORMAL;")
                db.execSQL("PRAGMA temp_store = MEMORY;")
                db.execSQL("PRAGMA cache_size = $CACHE_SIZE_KIB;")
                db.execSQL("PRAGMA foreign_keys = ON;")
            }
        }

        companion object {
            const val DATABASE_NAME = "fitbud_encrypted.db"
            private const val SQLCIPHER_LIBRARY_NAME = "sqlcipher"
            private const val CACHE_SIZE_KIB = -16000
        }
    }

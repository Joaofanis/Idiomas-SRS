package com.example.data.database

import android.content.Context
import android.database.Cursor
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.WordCardDao
import com.example.data.model.ReviewLog
import com.example.data.model.WordCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(entities = [WordCard::class, ReviewLog::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun wordCardDao(): WordCardDao

    companion object {
        fun safeAddColumn(db: SupportSQLiteDatabase, table: String, column: String, columnDef: String) {
            var cursor: Cursor? = null
            try {
                cursor = db.query("PRAGMA table_info($table)")
                var exists = false
                val nameIndex = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIndex != -1 && cursor.getString(nameIndex).equals(column, ignoreCase = true)) {
                        exists = true
                        break
                    }
                }
                if (!exists) {
                    db.execSQL("ALTER TABLE $table ADD COLUMN $column $columnDef")
                }
            } catch (_: Exception) {
                // Se falhar a inspeção, tenta o comando direto prevenindo crash
                try {
                    db.execSQL("ALTER TABLE $table ADD COLUMN $column $columnDef")
                } catch (_: Exception) {}
            } finally {
                cursor?.close()
            }
        }

        private fun ensureTablesAndColumns(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS word_cards (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    word TEXT NOT NULL,
                    translation TEXT NOT NULL,
                    pronunciation TEXT NOT NULL,
                    category TEXT NOT NULL,
                    origin TEXT NOT NULL,
                    culturalContext TEXT NOT NULL,
                    isUserAdded INTEGER NOT NULL DEFAULT 0,
                    difficulty INTEGER NOT NULL DEFAULT 1,
                    easinessFactor REAL NOT NULL DEFAULT 2.5,
                    intervalDays INTEGER NOT NULL DEFAULT 0,
                    repetitions INTEGER NOT NULL DEFAULT 0,
                    nextReviewTimestamp INTEGER NOT NULL DEFAULT 0,
                    exampleSentence TEXT NOT NULL DEFAULT '',
                    exampleTranslation TEXT NOT NULL DEFAULT ''
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS review_logs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    wordCardId INTEGER NOT NULL,
                    word TEXT NOT NULL,
                    translation TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    isCorrect INTEGER NOT NULL,
                    ratingValue INTEGER NOT NULL,
                    responseTyped TEXT,
                    reviewType TEXT NOT NULL
                )
                """.trimIndent()
            )
            safeAddColumn(db, "word_cards", "exampleSentence", "TEXT NOT NULL DEFAULT ''")
            safeAddColumn(db, "word_cards", "exampleTranslation", "TEXT NOT NULL DEFAULT ''")
            safeAddColumn(db, "word_cards", "difficulty", "INTEGER NOT NULL DEFAULT 1")
            safeAddColumn(db, "word_cards", "isUserAdded", "INTEGER NOT NULL DEFAULT 0")
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureTablesAndColumns(db)
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureTablesAndColumns(db)
            }
        }

        val MIGRATION_1_3 = object : Migration(1, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureTablesAndColumns(db)
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "yvyra_srs_database"
                )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_1_3)
                .addCallback(WordDatabaseCallback(context.applicationContext, scope))
                // REMOVIDO fallbackToDestructiveMigration() para blindar e nunca apagar dados de usuários em atualizações
                .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class WordDatabaseCallback(
        private val appContext: Context,
        private val scope: CoroutineScope
    ) : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                scope.launch(Dispatchers.IO) {
                    VocabularySeedManager.seedInitialVocabularyIfNeeded(appContext, database.wordCardDao())
                }
            }
        }
    }
}

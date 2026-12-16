package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.WordCardDao
import com.example.data.model.ReviewLog
import com.example.data.model.WordCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

import androidx.room.migration.Migration

@Database(entities = [WordCard::class, ReviewLog::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    
    abstract fun wordCardDao(): WordCardDao

    companion object {
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE word_cards ADD COLUMN exampleSentence TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE word_cards ADD COLUMN exampleTranslation TEXT NOT NULL DEFAULT ''")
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
                .addMigrations(MIGRATION_2_3)
                .addCallback(WordDatabaseCallback(scope))
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class WordDatabaseCallback(
        private val scope: CoroutineScope
    ) : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                scope.launch(Dispatchers.IO) {
                    populateInitialData(database.wordCardDao())
                }
            }
        }

        suspend fun populateInitialData(dao: WordCardDao) {
            val initialWords = mutableListOf<WordCard>()

            // Adiciona as 1000+ palavras de Inglês (conforme solicitado pelo usuário)
            initialWords.addAll(EnglishVocabData.getInitialEnglishWords())

            // ---- ESPANHOL ----
            initialWords.addAll(listOf(
                WordCard(
                    word = "Hola",
                    translation = "Olá",
                    pronunciation = "Óla",
                    category = "Saudações",
                    origin = "Espanhol",
                    culturalContext = "Cumprimento universal em língua espanhola, falado em mais de 20 países da América Latina e na própria Espanha.",
                    difficulty = 1
                ),
                WordCard(
                    word = "Mariposa",
                    translation = "Borboleta",
                    pronunciation = "Maripósa",
                    category = "Animais",
                    origin = "Espanhol",
                    culturalContext = "Inseto alado fascinante que representa mutação e beleza lúdica, inspirando canções folclóricas de infância hispano-americanas.",
                    difficulty = 2
                ),
                WordCard(
                    word = "Entender",
                    translation = "Compreender",
                    pronunciation = "Entendér",
                    category = "Ações",
                    origin = "Espanhol",
                    culturalContext = "Significa apreender o sentido de algo com clareza intelectual, verbo essencial em toda comunicação hispânica.",
                    difficulty = 3
                ),
                WordCard(
                    word = "Gracias",
                    translation = "Obrigado",
                    pronunciation = "Grácias",
                    category = "Cultura",
                    origin = "Espanhol",
                    culturalContext = "A palavra mágica de gratidão no mundo de fala espanhola, pilar importante no tom amigável e caloroso das relações sociais.",
                    difficulty = 1
                )
            ))

            // ---- ITALIANO ----
            initialWords.addAll(listOf(
                WordCard(
                    word = "Buongiorno",
                    translation = "Bom dia",
                    pronunciation = "Buondjórno",
                    category = "Saudações",
                    origin = "Italiano",
                    culturalContext = "Expressão clássico-formal de acolhida usada logo pelo início da manhã em todas as belas províncias italianas.",
                    difficulty = 1
                ),
                WordCard(
                    word = "Caffè",
                    translation = "Café",
                    pronunciation = "Café",
                    category = "Alimentos",
                    origin = "Italiano",
                    culturalContext = "O café expresso é um ritual sagrado e social de união na Itália, consumido em pé nos bares locais enquanto os italianos conversam.",
                    difficulty = 1
                ),
                WordCard(
                    word = "Famiglia",
                    translation = "Família",
                    pronunciation = "Família",
                    category = "Pessoas",
                    origin = "Italiano",
                    culturalContext = "Núcleo afetivo fundamental na tradição e cultura cotidiana dos italianos, associada a longos e afetuosos almoços de domingo.",
                    difficulty = 2
                ),
                WordCard(
                    word = "Amore",
                    translation = "Amor",
                    pronunciation = "Amóre",
                    category = "Sentimentos",
                    origin = "Italiano",
                    culturalContext = "Consagrado internacionalmente na ópera e lirismo italiano como símbolo definitivo das grandes paixões humanas.",
                    difficulty = 3
                )
            ))

            dao.insertWordCards(initialWords)
        }
    }
}

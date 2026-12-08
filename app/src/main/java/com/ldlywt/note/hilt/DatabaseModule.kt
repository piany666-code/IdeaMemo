package com.ldlywt.note.hilt

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ldlywt.note.db.AppDatabase
import com.ldlywt.note.db.dao.NoteDao
import com.ldlywt.note.db.dao.SummaryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideRoomDatabase(
        @ApplicationContext context: Context,
    ): AppDatabase {
        return buildDatabase(context)
    }

    @Provides
    @Singleton
    fun provideNoteDao(database: AppDatabase): NoteDao = database.getNoteDao()

    @Provides
    @Singleton
    fun provideSummaryDao(database: AppDatabase): SummaryDao = database.getSummaryDao()

    private const val DATABASE_NAME = "ssndb"

    private fun buildDatabase(context: Context) =
        Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DATABASE_NAME)
            .addMigrations(MIGRATION_3_4)
            .addCallback(CALLBACK)
            .build()

    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `Summary` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `date` TEXT NOT NULL,
                    `content` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `error_message` TEXT,
                    `model` TEXT NOT NULL,
                    `generated_at` INTEGER NOT NULL,
                    `source_max_update_time` INTEGER NOT NULL,
                    `source_note_count` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_Summary_date` ON `Summary` (`date`)")
        }
    }

    private val CALLBACK = object : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
//                db.execSQL(
//                    "CREATE TRIGGER IF NOT EXISTS  Trigger_AfterDelete_Note AFTER DELETE on Note FOR EACH ROW \n" +
//                            "BEGIN  \n" +
//                            "DELETE FROM NoteTagCrossRef WHERE note_id=OLD.note_id;\n" +
//                            "END"
//                )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS  Trigger_AfterDelete_Note_Tag AFTER DELETE on NoteTagCrossRef WHEN (SELECT count(*) FROM NoteTagCrossRef WHERE tag=OLD.tag)=0 \n" + "BEGIN  \n" + "DELETE FROM Tag WHERE tag=OLD.tag;\n" + "END"
            )

            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS  Trigger_AfterDelete_Tag_Note AFTER DELETE on NoteTagCrossRef WHEN (SELECT count(*) FROM NoteTagCrossRef WHERE note_id=OLD.note_id)=0 \n" + "BEGIN  \n" + "DELETE FROM Note WHERE note_id=OLD.note_id;\n" + "END"
            )
        }
    }
}

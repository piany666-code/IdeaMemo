package com.ldlywt.note.hilt

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ldlywt.note.db.AppDatabase
import com.ldlywt.note.db.dao.NoteDao
import com.ldlywt.note.db.dao.PeriodReportDao
import com.ldlywt.note.db.dao.SummaryDao
import com.ldlywt.note.db.dao.SummaryRefDao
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

    @Provides
    @Singleton
    fun provideSummaryRefDao(database: AppDatabase): SummaryRefDao = database.getSummaryRefDao()

    @Provides
    @Singleton
    fun providePeriodReportDao(database: AppDatabase): PeriodReportDao = database.getPeriodReportDao()

    private const val DATABASE_NAME = "ssndb"

    private fun buildDatabase(context: Context) =
        Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DATABASE_NAME)
            .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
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

    private val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `Note` ADD COLUMN `is_summary` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `Summary` ADD COLUMN `summary_note_id` INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `SummaryRef` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `summary_note_id` INTEGER NOT NULL,
                    `source_note_id` INTEGER NOT NULL,
                    `order_index` INTEGER NOT NULL,
                    `source_time` INTEGER NOT NULL,
                    `source_preview` TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_SummaryRef_summary_note_id` ON `SummaryRef` (`summary_note_id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_SummaryRef_source_note_id` ON `SummaryRef` (`source_note_id`)"
            )
        }
    }

    private val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `PeriodReport` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `type` TEXT NOT NULL,
                    `period_key` TEXT NOT NULL,
                    `start_date` TEXT NOT NULL,
                    `end_date` TEXT NOT NULL,
                    `content` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `error_message` TEXT,
                    `model` TEXT NOT NULL,
                    `generated_at` INTEGER NOT NULL,
                    `source_count` INTEGER NOT NULL,
                    `source_max_update_time` INTEGER NOT NULL,
                    `image_paths` TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_PeriodReport_type_period_key` ON `PeriodReport` (`type`, `period_key`)"
            )
        }
    }

    private val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `Summary` ADD COLUMN `prompt_version` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `PeriodReport` ADD COLUMN `prompt_version` INTEGER NOT NULL DEFAULT 0")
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

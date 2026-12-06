package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ALL_MIGRATIONS
import com.example.data.local.AppDatabase
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Проходит цепочку миграций на настоящих схемах из app/schemas: БД создаётся по N.json старой версии,
 * в каждую таблицу кладётся строка, затем Room открывает её с ALL_MIGRATIONS и сам сверяет итоговую схему
 * с текущей. Строки должны пережить миграцию.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MigrationTest {
    private val dbName = "migration_test.db"

    private fun module(path: String): File =
        listOf(path, "app/$path").map { File(it) }.first { it.exists() }

    private fun schema(version: Int): JSONObject =
        JSONObject(File(module("schemas"), "com.example.data.local.AppDatabase/$version.json").readText())
            .getJSONObject("database")

    /** Создаёт файл БД точно такой, какой Room оставил бы на версии [version]. */
    private fun createOldDb(context: Context, version: Int): List<String> {
        val db = schema(version)
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        file.delete()
        val sql = SQLiteDatabase.openOrCreateDatabase(file, null)
        val tables = ArrayList<String>()
        try {
            val entities = db.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val e = entities.getJSONObject(i)
                val name = e.getString("tableName")
                sql.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", name))
                val idx = e.optJSONArray("indices")
                for (j in 0 until (idx?.length() ?: 0)) {
                    sql.execSQL(idx!!.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", name))
                }
                val fields = e.getJSONArray("fields")
                val cols = (0 until fields.length()).map { fields.getJSONObject(it) }
                val values = cols.joinToString(",") { f ->
                    if (f.getString("affinity").equals("TEXT", ignoreCase = true)) "'x'" else "1"
                }
                sql.execSQL("INSERT INTO `$name` (${cols.joinToString(",") { "`" + it.getString("columnName") + "`" }}) VALUES ($values)")
                tables.add(name)
            }
            for (q in db.getJSONArray("setupQueries").let { a -> (0 until a.length()).map { a.getString(it) } }) {
                sql.execSQL(q.replace("\${TABLE_NAME}", "room_master_table"))
            }
            sql.execSQL("PRAGMA user_version = $version")
        } finally {
            sql.close()
        }
        return tables
    }

    @Test
    fun migrationsFromEveryExportedSchemaKeepData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val firstVersion = ALL_MIGRATIONS.minOf { it.startVersion }
        val tables = createOldDb(context, firstVersion)

        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*ALL_MIGRATIONS)
            .build()
        try {
            val db = room.openHelper.writableDatabase // открытие запускает миграции и проверку схемы
            for (t in tables) {
                db.query("SELECT COUNT(*) FROM `$t`").use { c ->
                    assertTrue(c.moveToFirst())
                    assertEquals("строка в $t пропала при миграции", 1, c.getInt(0))
                }
            }
        } finally {
            room.close()
        }
    }

    @Test
    fun migrationChainIsContinuousToCurrentVersion() {
        val src = module("src/main/java/com/example/data/local/AppDatabase.kt").readText()
        val current = Regex("""version\s*=\s*(\d+)""").find(src)!!.groupValues[1].toInt()
        var v = ALL_MIGRATIONS.minOf { it.startVersion }
        for (m in ALL_MIGRATIONS.sortedBy { it.startVersion }) {
            assertEquals("в цепочке миграций дыра перед версией ${m.startVersion}", v, m.startVersion)
            v = m.endVersion
        }
        assertEquals("цепочка миграций не доходит до текущей версии БД", current, v)
    }

    @Test
    fun noBlanketDestructiveFallback() {
        val src = module("src/main/java/com/example/data/local/AppDatabase.kt").readText()
        assertFalse(
            "fallbackToDestructiveMigration() без списка версий сотрёт прогресс при любой пропущенной миграции",
            Regex("""fallbackToDestructiveMigration\s*\(\s*\)""").containsMatchIn(src)
        )
    }
}

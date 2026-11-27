package ar.edu.anden

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

/** Modelo de dominio: solo existe si pasó la validación. */
data class Robot(val id: String, val sector: String, val battery: Int)

/**
 * Lo que llega de la API, tal cual. Todo es nullable porque es una entrada externa:
 * Gson puede dejar null en un campo que falta aunque Kotlin lo declare no-null.
 */
data class RobotDto(val id: String?, val sector: String?, val battery: Int?)

interface FleetApi {
    @GET("fleet") suspend fun read(): List<RobotDto>
}

/** Ronda rechazada por datos inválidos. El mensaje se muestra al operador. */
class InvalidRoundException(reason: String) : Exception(reason)

/**
 * Regla de integridad (función pura, sin Android: se puede probar sola).
 * Rechaza la ronda COMPLETA ante el primer dato inválido. Una lista vacía es válida.
 */
fun validateRound(dtos: List<RobotDto>?): List<Robot> {
    if (dtos == null) throw InvalidRoundException("respuesta vacía o mal formada")
    val seen = mutableSetOf<String>()
    return dtos.mapIndexed { index, dto ->
        val id = dto.id?.trim()
        if (id.isNullOrEmpty()) throw InvalidRoundException("unidad #${index + 1} sin id")
        if (!seen.add(id)) throw InvalidRoundException("id repetido $id")
        val sector = dto.sector ?: throw InvalidRoundException("$id sin sector")
        val battery = dto.battery ?: throw InvalidRoundException("$id sin batería")
        if (battery !in 0..100) throw InvalidRoundException("$id informa batería $battery %, fuera de 0..100")
        Robot(id, sector, battery)
    }
}

class FleetStore(context: Context) : SQLiteOpenHelper(context, "anden.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE fleet(id TEXT PRIMARY KEY, sector TEXT NOT NULL, battery INTEGER NOT NULL)")
        db.execSQL("INSERT INTO fleet VALUES ('DEMO-01','Taller (muestra)',68)")
        createInspected(db)
    }

    // v1 → v2: agrega la tabla de inspecciones sin tocar la copia de la flota.
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createInspected(db)
    }

    // Tabla separada de "fleet": replace() borra fleet, pero las inspecciones sobreviven.
    private fun createInspected(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS inspected(id TEXT PRIMARY KEY)")
    }

    fun read(): List<Robot> = readableDatabase.rawQuery(
        "SELECT id,sector,battery FROM fleet ORDER BY id", null
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add(Robot(cursor.getString(0), cursor.getString(1), cursor.getInt(2)))
        }
    }

    fun replace(rows: List<Robot>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("fleet", null, null)
            rows.forEach { robot ->
                val values = ContentValues().apply {
                    put("id", robot.id)
                    put("sector", robot.sector)
                    put("battery", robot.battery)
                }
                db.insertOrThrow("fleet", null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Idempotente: marcar dos veces deja una sola fila (CONFLICT_IGNORE sobre la PK). */
    fun markInspected(id: String) {
        val values = ContentValues().apply { put("id", id) }
        writableDatabase.insertWithOnConflict("inspected", null, values, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun inspectedIds(): Set<String> = readableDatabase.rawQuery("SELECT id FROM inspected", null)
        .use { cursor -> buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) } }
}

/**
 * Única puerta a los datos. Decide de dónde vienen (API / SQLite), valida la entrada
 * externa antes de persistirla y resuelve el hilo (IO). El ViewModel no sabe de nada de esto.
 */
class FleetRepository(context: Context) {
    private val store = FleetStore(context)
    private val api = Retrofit.Builder().baseUrl("http://localhost:8765/")
        .addConverterFactory(GsonConverterFactory.create()).build().create(FleetApi::class.java)

    suspend fun local(): List<Robot> = withContext(Dispatchers.IO) { store.read() }

    /** Si la ronda es inválida lanza InvalidRoundException ANTES de tocar SQLite: queda la última copia válida. */
    suspend fun refresh(): List<Robot> {
        val valid = validateRound(api.read())
        return withContext(Dispatchers.IO) {
            store.replace(valid)
            store.read()
        }
    }

    suspend fun inspected(): Set<String> = withContext(Dispatchers.IO) { store.inspectedIds() }

    suspend fun markInspected(id: String) = withContext(Dispatchers.IO) { store.markInspected(id) }

    fun close() = store.close()
}

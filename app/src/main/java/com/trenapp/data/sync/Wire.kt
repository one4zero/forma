package com.trenapp.data.sync

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Содержимое документа на сервере: JSON «таблица → общий номер → {t: время, v: столбцы}», сжатый gzip. Без v запись
 * удалена. Дневник сжимается раз в восемь, и бесплатного объёма хватает надолго.
 */
object Wire {
    private const val MAX = 20 * 1024 * 1024

    fun pack(rows: PartRows): ByteArray {
        val root = JSONObject()
        rows.forEach { (table, list) ->
            val o = JSONObject()
            list.forEach { (uid, r) -> o.put(uid, JSONObject().put("t", r.at).apply { if (r.value != null) put("v", r.value) }) }
            root.put(table, o)
        }
        return ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(root.toString().toByteArray()) } }.toByteArray()
    }

    fun unpack(bytes: ByteArray): PartRows {
        val text = GZIPInputStream(ByteArrayInputStream(bytes)).use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                require(out.size() <= MAX) { "слишком большой документ" }
            }
            out.toString("UTF-8")
        }
        val root = JSONObject(text)
        return root.keys().asSequence().associateWith { table ->
            val list = root.getJSONObject(table)
            list.keys().asSequence().associateWith { uid -> list.getJSONObject(uid).let { WireRow(it.getLong("t"), it.optJSONObject("v")) } }
        }
    }
}

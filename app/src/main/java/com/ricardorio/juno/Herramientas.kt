package com.ricardorio.juno

import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object Herramientas {
    private val descargas = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    private val archivoNotas = File(descargas, "notas_cactus.json")

    fun ejecutar(nombre: String, args: JSONObject): String = try {
        when (nombre) {
            "guardar_nota" -> guardarNota(args.optString("titulo", "Nota"), args.optString("contenido", ""), args.optString("etiqueta", "general"))
            "leer_notas" -> leerNotas(args.optString("etiqueta", ""), args.optInt("limite", 10))
            "buscar_archivos" -> buscarArchivos(args.optString("extension", ""), args.optInt("limite", 15))
            else -> "Herramienta no reconocida: $nombre"
        }
    } catch (e: Exception) { "Error: ${e.message}. Toca 'Permisos' arriba." }

    private fun guardarNota(titulo: String, contenido: String, etiqueta: String): String {
        descargas.mkdirs()
        val notas = if (archivoNotas.exists()) JSONArray(archivoNotas.readText()) else JSONArray()
        val fecha = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val nota = JSONObject().put("id", notas.length() + 1).put("fecha", fecha).put("etiqueta", etiqueta).put("titulo", titulo).put("contenido", contenido)
        notas.put(nota)
        archivoNotas.writeText(notas.toString(2))
        return "Nota guardada (#${notas.length()}):\n• Título: $titulo\n• Etiqueta: $etiqueta\n• Contenido: $contenido"
    }

    private fun leerNotas(etiqueta: String, limite: Int): String {
        if (!archivoNotas.exists()) return "Aún no tienes notas guardadas."
        val todas = JSONArray(archivoNotas.readText())
        val lista = mutableListOf<String>()
        for (i in 0 until todas.length()) {
            val n = todas.getJSONObject(i)
            if (etiqueta.isBlank() || n.optString("etiqueta").equals(etiqueta, true))
                lista.add("#${n.optInt("id")} [${n.optString("etiqueta")}] ${n.optString("titulo")}: ${n.optString("contenido")}")
        }
        return if (lista.isEmpty()) "No hay notas con esa etiqueta." else lista.takeLast(limite).joinToString("\n")
    }

    private fun buscarArchivos(ext: String, limite: Int): String {
        val files = descargas.listFiles() ?: return "Sin acceso a Descargas. Toca 'Permisos' arriba."
        val filtro = if (ext.isBlank()) "" else if (ext.startsWith(".")) ext.lowercase() else ".${ext.lowercase()}"
        val encontrados = files.filter { !it.name.startsWith(".") }.filter { filtro.isEmpty() || it.name.lowercase().endsWith(filtro) }.map { it.name }.sorted()
        return if (encontrados.isEmpty()) "No se encontraron archivos." else "Archivos (${encontrados.size}):\n" + encontrados.take(limite).joinToString("\n") { "• $it" }
    }
}

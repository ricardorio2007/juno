package com.ricardorio.juno

import android.Manifest
import android.content.Intent
import android.content.res.AssetManager
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    companion object {
        var loadError: String? = null
        init {
            try {
                System.loadLibrary("c++_shared")
                System.loadLibrary("cactus")
                System.loadLibrary("juno_jni")
            } catch (t: Throwable) { loadError = t.stackTraceToString() }
        }
        const val TOOLS_JSON = """[
          {"type":"function","function":{"name":"guardar_nota","description":"Guarda una nota en Descargas.","parameters":{"type":"object","properties":{"titulo":{"type":"string"},"contenido":{"type":"string"},"etiqueta":{"type":"string"}},"required":["titulo","contenido"]}}},
          {"type":"function","function":{"name":"leer_notas","description":"Lee las notas guardadas.","parameters":{"type":"object","properties":{"etiqueta":{"type":"string"},"limite":{"type":"integer"}},"required":[]}}},
          {"type":"function","function":{"name":"buscar_archivos","description":"Lista archivos en Descargas.","parameters":{"type":"object","properties":{"extension":{"type":"string"},"limite":{"type":"integer"}},"required":[]}}}
        ]"""
    }

    external fun nativeInit(assetMgr: AssetManager, systemPrompt: String, toolsJson: String): String
    external fun nativeComplete(prompt: String): String

    private lateinit var historial: TextView
    private lateinit var scroll: ScrollView
    private lateinit var entrada: EditText
    private lateinit var btnEnviar: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#121212")); setPadding(24, 24, 24, 24) }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val titulo = TextView(this).apply { text = "Juno IA (Offline)"; textSize = 20f; setTextColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        val btnPerm = Button(this).apply { text = "Permisos"; setOnClickListener { pedirPermisos() } }
        top.addView(titulo); top.addView(btnPerm)
        scroll = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        historial = TextView(this).apply { text = "Cargando motor Juno...\n"; textSize = 15f; setTextColor(Color.parseColor("#E0E0E0")); setPadding(8, 16, 8, 16) }
        scroll.addView(historial)
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        entrada = EditText(this).apply { hint = "Escribe una orden..."; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        btnEnviar = Button(this).apply { text = "Enviar"; isEnabled = false }
        bottom.addView(entrada); bottom.addView(btnEnviar)
        root.addView(top); root.addView(scroll); root.addView(bottom)
        setContentView(root)

        loadError?.let { agregar("Error nativo", it); return }

        lifecycleScope.launch(Dispatchers.IO) {
            val estado = try { nativeInit(assets, "Usa herramientas cuando pidan notas o archivos.", TOOLS_JSON) } catch (t: Throwable) { t.stackTraceToString() }
            withContext(Dispatchers.Main) {
                agregar("Sistema", if (estado == "OK") "Motor listo (100 % sin internet)." else "Error: $estado")
                btnEnviar.isEnabled = (estado == "OK")
            }
        }
        btnEnviar.setOnClickListener {
            val txt = entrada.text.toString().trim()
            if (txt.isEmpty()) return@setOnClickListener
            entrada.setText(""); btnEnviar.isEnabled = false
            agregar("Tú", txt)
            lifecycleScope.launch(Dispatchers.IO) {
                val resp = procesar(nativeComplete(txt))
                withContext(Dispatchers.Main) { agregar("Juno", resp); btnEnviar.isEnabled = true }
            }
        }
    }

    private fun procesar(raw: String): String = try {
        val obj = JSONObject(raw)
        val calls = obj.optJSONArray("function_calls")?.takeIf { it.length() > 0 } ?: obj.optJSONArray("suppressed_calls")
        if (calls != null && calls.length() > 0) {
            (0 until calls.length()).joinToString("\n\n") { i ->
                val c = calls.getJSONObject(i)
                Herramientas.ejecutar(c.optString("name"), c.optJSONObject("arguments") ?: JSONObject())
            }
        } else obj.optString("response").ifEmpty { obj.optString("text", raw) }
    } catch (_: Exception) { raw }

    private fun agregar(autor: String, msg: String) {
        historial.append("\n[$autor]\n$msg\n")
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun pedirPermisos() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
        } else {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE), 1)
            Toast.makeText(this, "Permiso de archivos activo", Toast.LENGTH_SHORT).show()
        }
    }
}

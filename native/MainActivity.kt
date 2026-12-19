package com.jona.jona

import android.app.Activity
import android.content.Intent
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    @Volatile private var stage = "file selection"
    private var pending: MethodChannel.Result? = null
    private var backup: String? = null
    private var shareAfterSave = false
    private var exportMime = "application/json"
    private var openFormat: String? = null
    private val openCode = 4101
    private val saveCode = 4102
    private val mediaCode = 4103
    private var mediaKind = "gallery"
    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "jona/files").setMethodCallHandler { call, result ->
            if (call.method != "open" && call.method != "save" && call.method != "media") { result.notImplemented(); return@setMethodCallHandler }
            if (pending != null) { result.error("BUSY", "A file operation is already open", null); return@setMethodCallHandler }
            pending = result
            try {
                if (call.method == "media") {
                    mediaKind = call.argument<String>("kind") ?: "gallery"
                    val mediaIntent = when (mediaKind) {
                        "camera" -> Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
                        "record" -> Intent(android.provider.MediaStore.Audio.Media.RECORD_SOUND_ACTION)
                        "gallery", "audio" -> Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = if (mediaKind == "audio") "audio/*" else "image/*"
                        }
                        else -> error("Unknown media option")
                    }
                    startActivityForResult(mediaIntent, mediaCode)
                    return@setMethodCallHandler
                }
                openFormat = if (call.method == "open") call.argument<String>("format") else null
                val intent = if (call.method == "open") Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                } else Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = call.argument<String>("mime") ?: "application/json"
                    putExtra(Intent.EXTRA_TITLE, call.argument<String>("name") ?: "jona-backup.json")
                }
                shareAfterSave = call.method == "save" && call.argument<Boolean>("share") == true
                exportMime = call.argument<String>("mime") ?: "application/json"
                backup = if (call.method == "save") requireNotNull(call.argument<String>("data")) else null
                startActivityForResult(intent, if (call.method == "open") openCode else saveCode)
            } catch (e: Exception) { pending = null; backup = null; result.error("PICKER", e.message, null) }
        }
    }
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == mediaCode) {
            val result = pending ?: return
            val kind = mediaKind
            if (resultCode != Activity.RESULT_OK) { pending = null; result.success(null); return }
            Thread {
                try {
                    val bytes = java.io.ByteArrayOutputStream()
                    var mime: String
                    var name: String
                    if (kind == "camera" && data?.data == null) {
                        @Suppress("DEPRECATION")
                        val bitmap = data?.extras?.get("data") as? android.graphics.Bitmap ?: error("Camera did not return a photo")
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, bytes)
                        mime = "image/jpeg"; name = "Camera.jpg"
                    } else {
                        val uri = data?.data ?: error("No media returned")
                        mime = contentResolver.getType(uri) ?: error("Unknown media format")
                        require(mime.startsWith(if (kind == "audio" || kind == "record") "audio/" else "image/")) { "Unsupported media type" }
                        name = "Attachment." + (android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin")
                        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) name = it.getString(0) ?: name }
                        contentResolver.openInputStream(uri)?.use { boundedCopy(it, bytes, if (mime.startsWith("audio/")) 3L * 1024 * 1024 else 12L * 1024 * 1024) } ?: error("Cannot read media")
                    }
                    val encoded = "data:$mime;base64," + android.util.Base64.encodeToString(bytes.toByteArray(), android.util.Base64.NO_WRAP)
                    runOnUiThread { pending = null; result.success(mapOf("name" to name, "data" to encoded)) }
                } catch (e: Exception) {
                    runOnUiThread { pending = null; result.error("MEDIA", e.message ?: "Media operation failed", null) }
                }
            }.start()
            return
        }
        if (requestCode != openCode && requestCode != saveCode) return
        val result = pending ?: return
        val payload = backup
        val share = shareAfterSave
        val mime = exportMime
        val format = openFormat
        if (resultCode != Activity.RESULT_OK || data?.data == null) { pending = null; backup = null; result.success(null); return }
        val uri = data.data!!
        Thread {
            try {
                stage = if (requestCode == openCode) "reading selected file" else "writing export"
                val output: Any = if (requestCode == openCode) {
                    val file = java.io.File.createTempFile("jona-import", ".tmp", cacheDir)
                    try {
                        contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { boundedCopy(input, it, 128L * 1024 * 1024) } }
                            ?: throw IllegalStateException("Unable to open file")
                        val zip = file.inputStream().use { it.read() == 80 && it.read() == 75 }
                        if (zip) {
                            require(format == null || format == "apkg") { "Select Anki deck (.apkg) from Import" }
                            importAnki(file)
                        } else {
                            require(format != "apkg") { "Selected file is not an Anki APKG package" }
                            require(file.length() <= 32L * 1024 * 1024) { "Backup exceeds 32 MB" }
                            file.readText(Charsets.UTF_8)
                        }
                    } finally { file.delete() }
                } else {
                    contentResolver.openOutputStream(uri, "wt")?.use { it.write(requireNotNull(payload).toByteArray(Charsets.UTF_8)) }
                        ?: throw IllegalStateException("Unable to write file")
                    true
                }
                runOnUiThread {
                    pending = null; backup = null; result.success(output)
                    if (requestCode == saveCode && share) {
                        try {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = mime
                                putExtra(Intent.EXTRA_STREAM, uri)
                                clipData = android.content.ClipData.newRawUri("Jona export", uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            startActivity(Intent.createChooser(send, "Share Jona export"))
                        } catch (e: Exception) {
                            android.widget.Toast.makeText(this, "File saved. Share it manually from Files.", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                }
            } catch (e: Throwable) {
                if (e is ThreadDeath) throw e
                val message = "$stage: ${e.javaClass.simpleName}: ${e.message ?: "No additional detail"}"
                android.util.Log.e("JonaImport", message, e)
                runOnUiThread { pending = null; backup = null; result.error("FILE", message, null) }
            }
        }.start()
    }
    private fun boundedCopy(input: java.io.InputStream, output: java.io.OutputStream, limit: Long) {
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            require(total <= limit) { "Import exceeds size limit" }
            output.write(buffer, 0, n)
        }
    }
    private fun plain(value: String): String = android.text.Html.fromHtml(value.replace(Regex("(?is)<(script|style)\\b[^>]*>.*?</\\1>"), ""), android.text.Html.FROM_HTML_MODE_LEGACY).toString().trim()
    private fun importAnki(file: java.io.File): String {
        val tmp = java.io.File.createTempFile("anki-collection", ".db", cacheDir)
        try {
            val media = org.json.JSONObject()
            var skippedMedia = 0
            var modern = false
            java.util.zip.ZipFile(file).use { zip ->
                modern = zip.getEntry("collection.anki21b") != null
                val entry = zip.getEntry("collection.anki21b") ?: zip.getEntry("collection.anki21") ?: zip.getEntry("collection.anki2")
                    ?: error("No Anki collection found")
                fun unpack(entry: java.util.zip.ZipEntry, output: java.io.OutputStream, limit: Long) {
                    zip.getInputStream(entry).use { input ->
                        if (modern) com.github.luben.zstd.ZstdInputStream(input).use { boundedCopy(it, output, limit) }
                        else boundedCopy(input, output, limit)
                    }
                }
                stage = "decompressing Anki database"
                tmp.outputStream().use { unpack(entry, it, 128L * 1024 * 1024) }
                stage = "reading Anki media"
                val manifest = zip.getEntry("media")
                if (manifest != null) {
                    val raw = java.io.ByteArrayOutputStream().also { unpack(manifest, it, 4L * 1024 * 1024) }.toByteArray()
                    val names = mutableMapOf<String, String>()
                    if (modern) AnkiProto.bytesFields(raw, 1).forEachIndexed { i, item -> names[i.toString()] = AnkiProto.string(item, 1) }
                    else {
                        val mapping = org.json.JSONObject(raw.toString(Charsets.UTF_8))
                        mapping.keys().forEach { names[it] = mapping.getString(it) }
                    }
                    var total = 0L
                    for ((key, name) in names) {
                        val mime = when (name.substringAfterLast('.').lowercase()) { "jpg", "jpeg" -> "image/jpeg"; "png" -> "image/png"; "gif" -> "image/gif"; "webp" -> "image/webp"; else -> { skippedMedia++; continue } }
                        val e = zip.getEntry(key)
                        if (e == null) { skippedMedia++; continue }
                        val bytes = try {
                            java.io.ByteArrayOutputStream().also { unpack(e, it, 2L * 1024 * 1024) }.toByteArray()
                        } catch (_: IllegalArgumentException) {
                            skippedMedia++; continue
                        }
                        if (total + bytes.size > 2L * 1024 * 1024) { skippedMedia++; continue }
                        total += bytes.size
                        media.put(name, "data:$mime;base64," + android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP))
                    }
                }
            }
            val cards = org.json.JSONArray()
            var skipped = 0
            stage = "reading Anki SQLite database"
            android.database.sqlite.SQLiteDatabase.openDatabase(tmp.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY or android.database.sqlite.SQLiteDatabase.NO_LOCALIZED_COLLATORS).use { sql ->
                val names = mutableMapOf<Long, String>()
                val fields = mutableMapOf<Long, MutableMap<Int, String>>()
                val templates = mutableMapOf<Pair<Long, Int>, String>()
                val normalized = sql.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN ('decks','fields','templates')", null).use {
                    it.moveToFirst() && it.getInt(0) == 3
                }
                if (normalized) {
                    sql.rawQuery("SELECT id,name FROM decks", null).use { while(it.moveToNext()) names[it.getLong(0)] = it.getString(1).replace("\u001f", "::") }
                    sql.rawQuery("SELECT ntid,ord,name FROM fields", null).use { while(it.moveToNext()) fields.getOrPut(it.getLong(0)){mutableMapOf()}[it.getInt(1)] = it.getString(2) }
                    sql.rawQuery("SELECT ntid,ord,config FROM templates", null).use { while(it.moveToNext()) templates[Pair(it.getLong(0),it.getInt(1))] = AnkiProto.string(it.getBlob(2),1) }
                } else {
                    sql.rawQuery("SELECT decks,models FROM col LIMIT 1", null).use { c ->
                        require(c.moveToFirst())
                        val ds = org.json.JSONObject(c.getString(0)); ds.keys().forEach { names[it.toLong()] = ds.getJSONObject(it).getString("name") }
                        val ms = org.json.JSONObject(c.getString(1)); ms.keys().forEach { k ->
                            val m = ms.getJSONObject(k); if(m.optInt("type") == 0) {
                                val fs=m.getJSONArray("flds"); val ts=m.getJSONArray("tmpls")
                                for(i in 0 until fs.length()) fields.getOrPut(k.toLong()){mutableMapOf()}[i]=fs.getJSONObject(i).getString("name")
                                for(i in 0 until ts.length()) templates[Pair(k.toLong(),i)]=ts.getJSONObject(i).getString("qfmt")
                            }
                        }
                    }
                }
                stage = "extracting Anki cards"
                sql.rawQuery("SELECT c.id,c.did,c.ord,n.mid,n.flds,n.guid FROM cards c JOIN notes n ON c.nid=n.id ORDER BY c.id", null).use { c ->
                    while(c.moveToNext()) {
                        require(cards.length()+skipped < 20000) { "Maximum 20,000 cards per import" }
                        val fs=fields[c.getLong(3)]; val q=templates[Pair(c.getLong(3),c.getInt(2))]?.replace(Regex("(?is)</?(?:div|span|p|br)\\b[^>]*>"), "")?.trim(); val values=c.getString(4).split('\u001f')
                        val forward=fs?.get(0)?.let { "{{$it}}" }; val reverse=fs?.get(1)?.let { "{{$it}}" }
                        if(values.size<2 || q==null || forward==null || reverse==null || (q!=forward && q!=reverse) || values.any { Regex("(?i)\\[sound:|<audio|<video|<svg|<math").containsMatchIn(it) }) { skipped++; continue }
                        val a=values[if(q==reverse) 1 else 0]; val b=values[if(q==reverse) 0 else 1]
                        if(a.isBlank() || b.isBlank()) { skipped++; continue }
                        val path=names[c.getLong(1)] ?: error("Missing deck metadata")
                        cards.put(org.json.JSONObject().put("source", c.getString(5)+":"+c.getInt(2)).put("path",path).put("front",a).put("back",b))
                    }
                }
            }
            stage = "preparing import result"
            return org.json.JSONObject().put("ankiImport",true).put("cards",cards).put("media",media).put("skipped",skipped).put("skippedMedia",skippedMedia).toString()
        } finally { tmp.delete() }
    }
}

package com.jona.jona

// Minimal protobuf wire reader for Anki template and media metadata.
object AnkiProto {
    fun bytesFields(data: ByteArray, wanted: Int): List<ByteArray> {
        var pos = 0
        fun varint(): Long {
            var value = 0L
            for (shift in 0..63 step 7) {
                require(pos < data.size) { "Truncated Anki metadata" }
                val b = data[pos++].toInt() and 255
                value = value or ((b and 127).toLong() shl shift)
                if (b and 128 == 0) return value
            }
            error("Invalid Anki metadata")
        }
        val found = mutableListOf<ByteArray>()
        while (pos < data.size) {
            val tag = varint(); require(tag > 0)
            when ((tag and 7).toInt()) {
                0 -> varint()
                1 -> { require(data.size - pos >= 8); pos += 8 }
                2 -> {
                    val len = varint(); require(len >= 0 && len <= data.size - pos)
                    val end = pos + len.toInt()
                    if (tag ushr 3 == wanted.toLong()) found.add(data.copyOfRange(pos, end))
                    pos = end
                }
                5 -> { require(data.size - pos >= 4); pos += 4 }
                else -> error("Unsupported Anki metadata wire type")
            }
        }
        return found
    }
    fun string(data: ByteArray, field: Int): String = bytesFields(data, field).firstOrNull()?.toString(Charsets.UTF_8) ?: ""
}

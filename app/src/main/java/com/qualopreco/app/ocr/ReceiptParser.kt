package com.qualopreco.app.ocr

/**
 * Parser heurístico de texto OCR de nota fiscal/recibo (cupom fiscal brasileiro).
 * Extrai linhas no formato "DESCRICAO ... 12,34" — layout varia por
 * emissor, então isto é ponto de partida, não solução geral.
 */
data class ParsedLine(val productName: String, val price: Double)

object ReceiptParser {

    private val PRICE_REGEX = Regex("""(\d{1,3}(?:\.\d{3})*,\d{2})\s*$""")

    fun parse(ocrText: String): List<ParsedLine> {
        return ocrText.lines()
            .mapNotNull { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty()) return@mapNotNull null

                val match = PRICE_REGEX.find(line) ?: return@mapNotNull null
                val priceText = match.groupValues[1]
                val price = priceText.replace(".", "").replace(",", ".").toDoubleOrNull()
                    ?: return@mapNotNull null

                val name = line.removeRange(match.range).trim()
                if (name.isEmpty()) return@mapNotNull null

                ParsedLine(productName = name, price = price)
            }
    }
}

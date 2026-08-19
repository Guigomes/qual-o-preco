package com.qualopreco.app.ocr

/**
 * Parser heurístico de texto OCR de nota fiscal/recibo (cupom fiscal / NFC-e brasileiro).
 * Layout varia por emissor, então isto é ponto de partida, não solução geral.
 */
data class ParsedLine(val productName: String, val price: Double)

object ReceiptParser {

    private const val MONEY = """\d{1,3}(?:\.\d{3})*,\d{2}"""

    // Linha de item padrão NFC-e: "CODIGO DESCRICAO QTDE UN VL.UNIT VL.TOTAL"
    // ex: "7896221400049 Batata Palha Jumb 1 Un 8,99 8,99"
    private val ITEM_LINE_REGEX = Regex("""^(\d{6,14})\s+(.+?)\s+($MONEY)\s+($MONEY)\s*$""")

    // remove "qtde un" no fim da descrição, ex: "Batata Palha Jumb 1 Un" -> "Batata Palha Jumb"
    private val QTY_UNIT_SUFFIX = Regex("""\s+\d+(?:[.,]\d+)?\s+\S{1,4}$""")

    private val TRAILING_PRICE = Regex("""($MONEY)\s*$""")

    // linhas que têm valor em R$ mas não são item comprado (fallback)
    private val BLOCKED_KEYWORDS = listOf(
        "SUBTOTAL", "TOTAL", "TROCO", "DESCONTO", "ACRESCIMO",
        "FORMA DE PAGAMENTO", "CARTAO", "DEBITO", "CREDITO", "DINHEIRO", "PIX",
        "CNPJ", "TRIBUTO", "PROTOCOLO", "CONTROLE", "CHAVE DE ACESSO", "CONSULTE",
        "NFC-E", "NOTA FISCAL", "DATA EMIS", "DATA AUTO", "QTDE", "IMPOSTO",
        "REDE", "SITEF", "ATENDIDO", "VALOR PAGO", "VALOR TOTAL", "VALOR:"
    )

    fun parse(ocrText: String): List<ParsedLine> {
        val lines = ocrText.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val itemLines = lines.mapNotNull(::parseItemLine)
        if (itemLines.isNotEmpty()) return itemLines

        return lines.mapNotNull(::parseFallbackLine)
    }

    private fun parseItemLine(line: String): ParsedLine? {
        val match = ITEM_LINE_REGEX.find(line) ?: return null
        val rawDescription = match.groupValues[2]
        val totalPriceText = match.groupValues[4]

        val name = rawDescription.replace(QTY_UNIT_SUFFIX, "").trim()
        if (name.isEmpty()) return null

        val price = totalPriceText.replace(".", "").replace(",", ".").toDoubleOrNull()
            ?: return null

        return ParsedLine(productName = name, price = price)
    }

    private fun parseFallbackLine(line: String): ParsedLine? {
        val upper = line.uppercase()
        if (BLOCKED_KEYWORDS.any { upper.contains(it) }) return null

        val match = TRAILING_PRICE.find(line) ?: return null
        val price = match.groupValues[1].replace(".", "").replace(",", ".").toDoubleOrNull()
            ?: return null

        val name = line.removeRange(match.range).trim()
        if (name.isEmpty()) return null

        return ParsedLine(productName = name, price = price)
    }
}

package com.qualopreco.app.ocr

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.models.messages.Base64ImageSource
import com.anthropic.models.messages.ContentBlockParam
import com.anthropic.models.messages.ImageBlockParam
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.TextBlockParam
import com.qualopreco.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

data class ClaudeReceiptResult(val store: String?, val items: List<ParsedLine>)

/**
 * Fallback via IA (Claude) pra quando o parser heurístico local (ReceiptParser)
 * não reconhece nenhum item — layout de nota fora do padrão esperado.
 * Custa fração de centavo por chamada (Haiku); só é usado quando o parser local falha.
 */
object ClaudeReceiptScanner {

    private const val PROMPT = """
        Esta é uma foto de nota fiscal/recibo de compra. Extraia o nome do mercado/loja
        e todos os itens comprados (produto e preço pago por aquele item).

        Responda APENAS com um JSON no formato:
        {"mercado": "nome do mercado ou loja", "itens": [{"produto": "nome do produto", "preco": 12.34}, ...]}

        Se não conseguir identificar o nome do mercado, use null nesse campo.
        Não inclua como item: total, subtotal, troco, desconto, forma de pagamento,
        impostos ou qualquer linha que não seja um produto comprado.
    """

    private val client: AnthropicClient by lazy {
        AnthropicOkHttpClient.builder()
            .apiKey(BuildConfig.ANTHROPIC_API_KEY)
            .build()
    }

    suspend fun extractItems(jpegBytes: ByteArray): ClaudeReceiptResult = withContext(Dispatchers.IO) {
        val base64Image = Base64.getEncoder().encodeToString(jpegBytes)

        val imageBlock = ImageBlockParam.builder()
            .source(
                Base64ImageSource.builder()
                    .mediaType(Base64ImageSource.MediaType.IMAGE_JPEG)
                    .data(base64Image)
                    .build()
            )
            .build()

        val textBlock = TextBlockParam.builder().text(PROMPT).build()

        val params = MessageCreateParams.builder()
            .model("claude-haiku-4-5")
            .maxTokens(2048L)
            .addUserMessageOfBlockParams(
                listOf(
                    ContentBlockParam.ofImage(imageBlock),
                    ContentBlockParam.ofText(textBlock)
                )
            )
            .build()

        val response = client.messages().create(params)

        val rawText = response.content()
            .stream()
            .flatMap { it.text().stream() }
            .map { it.text() }
            .reduce("") { a, b -> a + b }

        parseJsonResult(rawText)
    }

    private fun parseJsonResult(rawText: String): ClaudeReceiptResult {
        val jsonStart = rawText.indexOf('{')
        val jsonEnd = rawText.lastIndexOf('}')
        if (jsonStart == -1 || jsonEnd == -1 || jsonEnd < jsonStart) {
            return ClaudeReceiptResult(store = null, items = emptyList())
        }

        val root = JSONObject(rawText.substring(jsonStart, jsonEnd + 1))
        val store = root.optString("mercado").trim().ifBlank { null }

        val array: JSONArray = root.optJSONArray("itens") ?: JSONArray()
        val items = (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val name = obj.optString("produto").trim()
            val price = obj.optDouble("preco", Double.NaN)
            if (name.isEmpty() || price.isNaN()) return@mapNotNull null
            ParsedLine(productName = name, price = price)
        }

        return ClaudeReceiptResult(store = store, items = items)
    }
}

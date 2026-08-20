package com.qualopreco.app.data

import java.time.LocalDateTime

/**
 * Preços pesquisados manualmente na internet (comper.com.br, Campo Grande/MS,
 * pesquisa de 19/08/2026) pra popular a base com alguns dados reais além do
 * que vem de nota escaneada. Só os itens com preço confirmado na busca —
 * nada de valor estimado/inventado.
 */
object OnlineSeedData {

    private val RESEARCH_DATE = LocalDateTime.of(2026, 8, 19, 12, 0)

    val entries: List<PriceEntry> = listOf(
        PriceEntry(
            productName = "Arroz Branco Guacira Speciale Tipo 1 5kg",
            price = 27.89,
            store = "Comper",
            date = RESEARCH_DATE,
            source = EntrySource.ONLINE
        ),
        PriceEntry(
            productName = "Feijão Carioca Guacira 1kg",
            price = 7.49,
            store = "Comper",
            date = RESEARCH_DATE,
            source = EntrySource.ONLINE
        )
    )
}

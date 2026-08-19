# Qual o Preço

App Android para registrar preços de produtos. Fluxo padrão é escanear a nota fiscal/recibo (OCR); entrada manual é a exceção.

## Stack

- Kotlin + Jetpack Compose (Material 3)
- CameraX para captura da nota/recibo
- ML Kit Text Recognition (on-device) para OCR
- Armazenamento **em memória** (process-only) — sem persistência entre sessões por enquanto
- Navigation Compose para as 3 telas

## Arquitetura

```
app/src/main/java/com/qualopreco/app/
├── MainActivity.kt          # NavHost: home / manual / scan / product/{name}
├── data/
│   ├── PriceEntry.kt         # modelo (produto, preço, mercado obrigatório, data, origem)
│   └── PriceRepository.kt    # singleton em memória, StateFlow<List<PriceEntry>>
├── ocr/
│   └── ReceiptParser.kt      # regex heurística: linha "DESCRICAO ... 12,34" -> item + preço
└── ui/
    ├── HomeScreen.kt          # busca por produto + lista (tap -> comparação) + 2 FABs
    ├── ManualEntryScreen.kt   # form manual (exceção) — produto, preço, mercado
    ├── ScanReceiptScreen.kt   # preview CameraX -> captura -> OCR -> revisão (+ mercado) -> salvar
    └── ProductDetailScreen.kt # comparação: mesmo produto em mercados/datas diferentes, ordenado por preço
```

### Fluxo de escaneamento (padrão)

1. Preview de câmera (CameraX)
2. Usuário captura foto da nota/recibo
3. ML Kit Text Recognition extrai texto bruto
4. `ReceiptParser` separa linhas em `produto + preço` (regex `\d{1,3}(?:\.\d{3})*,\d{2}$`)
5. Tela de revisão mostra itens reconhecidos — usuário confirma antes de salvar
6. Itens confirmados viram `PriceEntry(source = SCANNED)` no repositório

O parser é heurístico: cada emissor de nota tem layout diferente. Ele cobre o caso comum "texto ... valor" por linha; recibos fora desse padrão exigem correção manual na tela de revisão (ou entrada manual direta).

### Fluxo manual (exceção)

Form simples: produto, preço, mercado (obrigatório). Vira `PriceEntry(source = MANUAL)`.

### Consulta / comparação de preços

Na Home, campo de busca filtra por nome do produto. Tocar num item abre `ProductDetailScreen`,
que lista todos os registros daquele produto (case-insensitive) — mercado, preço e data —
ordenados do mais barato pro mais caro.

## Rodando

Abrir a pasta no Android Studio (Koala+). O wrapper do Gradle (`gradlew`) precisa do `gradle-wrapper.jar`, que não foi versionado neste scaffold — o Android Studio gera na primeira sincronização, ou rode `gradle wrapper` manualmente se tiver Gradle instalado.

Requer dispositivo/emulador com API 26+ e câmera para o fluxo de scan.

## Roadmap (fora do escopo inicial)

- [ ] Persistência real (Room ou DataStore) — hoje os dados somem ao fechar o app
- [ ] Parser de recibo mais robusto (layout DANFE/NFC-e, QR code)
- [ ] Editar/excluir entradas na Home
- [ ] Comparação de preço do mesmo produto entre lojas/datas
- [ ] Exportar CSV
- [ ] Testes instrumentados de `ReceiptParser`

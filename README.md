# NutriScan

Aplicativo Android nativo para leitura de códigos de barras e tabelas nutricionais de alimentos, aplicando os critérios de rotulagem nutricional frontal da **ANVISA (RDC 429/2020 e IN 75/2020)**.

Desenvolvido no **IFSP Campus Catanduva** por **Laura Birochi** e **Maria Clara Rosa Hespanhol**.

---

## Funcionalidades

- **Leitura de Código de Barras (EAN/UPC):** Escaneamento em tempo real usando CameraX e Google ML Kit Barcode Scanning, com feedback háptico e trava anti-duplicidade.
- **Consulta ao Open Food Facts:** Busca de informações nutricionais com DNS resiliente (`ResilientDns`), cache em memória (LRU) e fallback em cascata.
- **OCR de Tabela Nutricional:** Reconhecimento local de texto via Google ML Kit Text Recognition para extrair nutrientes diretamente da embalagem quando o produto não possui dados completos na base.
- **Selos de Rotulagem Frontal ANVISA:** Classificação automática de excesso de **Açúcar Adicionado**, **Gordura Saturada** e **Sódio** para alimentos sólidos e líquidos.
- **Histórico Offline:** Armazenamento local dos 30 produtos mais recentes com Room Database.
- **Acessibilidade:** Interface em Material Design 3 com tema claro e escuro, suporte a escala de fonte até 145% (`FontScaleHelper`) e alvos de toque mínimos de 48dp.

---

## Critérios ANVISA Implementados (RDC 429/2020 e IN 75/2020)

| Nutriente | Sólidos (por 100g) | Líquidos (por 100ml) |
|---|---|---|
| **Açúcar Adicionado** | >= 15,0 g | >= 7,5 g |
| **Gordura Saturada** | >= 6,0 g | >= 3,0 g |
| **Sódio** | >= 600 mg | >= 300 mg |

Conversão de sal para sódio aplicada quando necessário: `Sódio (mg) = (Sal (g) / 2,5) * 1000`.

---

## Arquitetura e Stack Tecnológica

O projeto segue uma abordagem **MVVM com Clean Architecture pragmática** em **Java 11** (`minSdk 33`, `targetSdk 36`):

- `model/` e `domain/`: Entidades e regras puras de classificação nutricional (`ClassificacaoAnvisa`, `NutritionLabelProductFactory`), sem dependências do framework Android.
- `analysis/`: Visão computacional desacoplada (`BarcodeAnalyzer`, `EanValidator`, `NutritionTableRecognizer`, `NutritionTableParser`).
- `data/`: Integração remota (Retrofit, OkHttp, Gson, Open Food Facts API) e persistência local (Room Database em `data/local/`).
- `presentation/` e Activities na raiz `br.edu.scanner`: Telas, ViewModels com estado reativo (`SafeMutableLiveData`) e injeção via `AppViewModelFactory`.

Principais bibliotecas:
- AndroidX (AppCompat, ConstraintLayout, Material Design 3, Room)
- CameraX (Core, Camera2, Lifecycle, View)
- Google ML Kit (Barcode Scanning e Text Recognition)
- Retrofit + OkHttp + Gson + Glide
- JUnit 4 e Espresso

---

## Como Executar e Testar

### Requisitos
- Android Studio (JDK 11+)
- Android SDK 36 (mínimo Android 13 / API 33 para execução)

### Executar testes unitários
O projeto conta com **138 testes unitários** em JUnit 4 cobrindo regras da ANVISA, validadores, parser OCR, DTOs, mappers, repositórios, Room converters e ViewModels:

```bash
# Windows
.\gradlew.bat testDebugUnitTest

# Linux / macOS
./gradlew testDebugUnitTest
```

---

## Documentação Adicional

- [AGENTS.md](AGENTS.md) — Diretrizes de arquitetura, regras de negócio e desenvolvimento.
- [docs/](docs/) — Diagramas de classes e entidade-relacionamento (DER).

---

## Licença

Este projeto está licenciado sob a **Licença MIT** — veja o arquivo [LICENSE](LICENSE) para mais detalhes.

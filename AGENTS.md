# AGENTS.md — Diretrizes, Regras e Contexto do NutriScan

Este arquivo funciona como a **memória de governança e regras inegociáveis** para assistentes de IA (Antigravity, Claude Code, Gemini CLI) e desenvolvedores atuando no **NutriScan** (`br.edu.scanner`).

---

## 📌 1. Visão Geral & Escopo

- **Nome do Projeto**: NutriScan (`br.edu.scanner`)
- **Plataforma**: Android Nativo (Java 11 / Android SDK: `minSdk 33`, `targetSdk 36`)
- **Proposta de Valor**: Escanear código de barras de alimentos (EAN/UPC) via Google ML Kit Barcode Scanning, consultar o catálogo do Open Food Facts e aplicar os selos de rotulagem nutricional frontal da **ANVISA** (RDC 429/2020 e IN 75/2020), mantendo histórico dos 30 produtos mais recentes offline via Room Database.

---

## 🧠 2. Regras Inegociáveis de Desenvolvimento

### 2.1. Visão Computacional & CameraX (Prevenção de Travamentos & Loops)
- **CRÍTICO — Liberação de Buffer**: O método `imageProxy.close()` **deve ser invocado em 100% dos fluxos** (sucesso, erro ou cancelamento) no `BarcodeAnalyzer`. Se o `imageProxy` não for fechado, o buffer da câmera esgota e a `PreviewView` congela permanentemente.
- **Isolamento de Threads**: O processamento pesado de visão computacional do ML Kit (Barcode Scanning) deve ser executado no `ExecutorService` em background, **nunca** na Main Thread.
- **Debounce de Detecção**: Usar travas atômicas (`AtomicBoolean` / flags de estado) para evitar requisições concorrentes disparadas por múltiplos frames do mesmo código de barras.
- **Fluxo de Navegação Pós-Escaneamento & Anti-Loop**: Ao identificar o produto com sucesso e abrir a `ProductDetailActivity`, a `ScanActivity` é finalizada (`finish()`). O botão de voltar na `ProductDetailActivity` (assim como o gesto nativo do sistema) retorna diretamente para a tela inicial (`MainActivity`), liberando os recursos da câmera e eliminando re-escaneamentos acidentais em loop caso o alimento continue sob o visor.
- **Feedback Háptico Robusto (Vibração ao Escanear)**: Em Android 12+ (API 31/33+), acionar o `Vibrator` físico com `VibrationAttributes` configurado com `USAGE_NOTIFICATION` (duração 130ms e amplitude máxima 255). Isso impede que a confirmação de escaneamento seja suprimida caso o usuário tenha desativado a vibração global de toque/teclado no sistema Android, além de prover fallback com `performHapticFeedback(CONFIRM)`.

### 2.2. Integração com a API do Open Food Facts (OFF)
- **Normalização UPC-A / EAN-13**: Códigos UPC-A de 12 dígitos devem ser consultados prioritariamente com prefixo `0` (formato EAN-13 no Open Food Facts), com fallback automático para os 12 dígitos caso não localizado.
- **Filtros Multilíngues**: Toda requisição à API deve incluir campos em múltiplos idiomas (`product_name_en`, `product_name_es`), tratando retornos com nulos defensivos para evitar `NullPointerException`.
- **Smart Sibling Fallback**: Produtos com dados incompletos ou em branco acionam busca em cascata via endpoint `/cgi/search.pl`.
- **Fallback para Alimentos Preparados / Solúveis**: Produtos em pó ou desidratados (como achocolatados, gelatinas, sopas e pós para bebidas) frequentemente têm seus nutrientes cadastrados sob as chaves `*_prepared_100g` e `*_prepared` (com `nutrition_data_prepared = "on"`). O `NutrimentsDto` deve mapear esses campos como fallback transparente caso as chaves não preparadas venham vazias.

### 2.3. Regras de Negócio ANVISA (RDC 429/2020 e IN 75/2020)
Limites para aplicação dos selos de advertência frontal:
- **Açúcar Adicionado**: $\ge 15\text{g}$ / 100g (sólido) ou $\ge 7,5\text{g}$ / 100ml (líquido).
- **Gordura Saturada**: $\ge 6\text{g}$ / 100g (sólido) ou $\ge 3\text{g}$ / 100ml (líquido).
- **Sódio**: $\ge 600\text{mg}$ / 100g (sólido) ou $\ge 300\text{mg}$ / 100ml (líquido).
- Conversão Sal/Sódio: $\text{Sódio (mg)} = (\text{Sal (g)} / 2,5) \times 1000$.

### 2.4. Arquitetura em Camadas (Pragmatic Clean Architecture + MVVM)
- `domain` & `model`: Regras puras de negócio (`ClassificacaoAnvisa`) e entidades de domínio (`Produto`, `Nutrientes`, `Alerta`, `TipoAlerta`), sem referências a classes do framework Android, Room ou Retrofit.
- `data`:
  - `api`, `dto`, `mapper` & `repository`: Interfaces (`ProductRepository`, `HistoryRepository`) e implementações (`ProductRepositoryImpl`, `HistoryRepositoryImpl`) com Cache L1 em memória, serialização Gson, `ResilientDns`, Retrofit e Smart Sibling Fallback.
  - `local`: Banco de dados Room (`AppDatabase`), DAOs (`RecentProductDao`), Entidades (`RecentProductEntity`) e TypeConverters (`Converters`).
- `analysis`: Analisadores de visão computacional desacoplados da UI e de rede (`BarcodeAnalyzer`, `EanValidator`). Proibido importar `br.edu.scanner.data`, `OkHttp` ou `Retrofit`.
- `presentation` (`presentation.viewmodel`, `presentation.history` e Activities em `br.edu.scanner`): Padrão MVVM com injeção por construtor via `AppViewModelFactory` e estado reativo em `SafeMutableLiveData` (`ScanViewModel` / `ScanUiState`, `ProductDetailViewModel` / `AnvisaCardState`, `HistoryViewModel`). Views (`ScanActivity`, `ProductDetailActivity`, `HistoryActivity`) estendem `BaseActivity`, apenas renderizam estado/disparam eventos e **não** importam `*RepositoryImpl`, `ClassificacaoAnvisa`, `OpenFoodFactsApi` ou `AppDatabase`.

### 2.5. Persistência Local com Room (Histórico dos 30 Recentes)
- **Identidade e Chave Primária**: O `ean` é a `@PrimaryKey` da `RecentProductEntity`. Códigos escaneados novamente atualizam o timestamp (`scanned_at`) e movem o item para o topo da lista.
- **Poda Atômica no DAO**: A inserção executa `@Transaction default void insertAndPrune(entity, 30)` que remove atomicamente qualquer registro além dos 30 mais recentes (`DELETE FROM recent_products WHERE ean NOT IN (SELECT ean FROM recent_products ORDER BY scanned_at DESC LIMIT 30)`).
- **Snapshot Offline Completo**: O produto é gravado integralmente via TypeConverters do Gson (`Nutrientes` e `List<Alerta>`), permitindo que a `ProductDetailActivity` abra 100% offline direto do histórico.
- **Observabilidade Reativa**: O Room expõe `LiveData<List<RecentProductEntity>>`, consumido pelo `HistoryRepository` e pela `HistoryActivity`.
- **Durabilidade de Threads**: O `ExecutorService` de escrita no banco opera com threads regulares em background (`NORM_PRIORITY - 1`), nunca daemon, garantindo que commits SQLite finalizem com segurança.
- **Controle de Preferências**: Gravações respeitam estritamente a configuração de usuário em `PreferencesHelper.isHistoryEnabled()`.

### 2.6. Acessibilidade & Design Thinking (Foco no Público Idoso)
- **Prevenção de Ambiguidade de Validade**: Timestamps de histórico devem sempre utilizar prefixos explícitos (ex: `"Escaneado hoje às %s"`), impedindo que o idoso confunda a data do escaneamento com a data de validade do produto.
- **Selos de Advertência Visíveis no Card**: Cada item da lista de histórico deve exibir seu status de saúde ANVISA (badge com cor e ícone para Alertas, Saudável ou Tabela Pendente).
- **Consistência de Cores e Tema Escuro**: Proibido uso de cores hexadecimais literais (`#FFFFFF`, `#1A1A1A`) em layouts. Utilizar exclusivamente tokens semânticos (`@color/bg_screen`, `@color/text_primary`, `@color/bg_card`, `@color/divider_color`).
- **Escala de Fonte de Acessibilidade**: O app suporta até 145% de escala via `FontScaleHelper`. Elementos de texto como nomes de produtos devem utilizar `maxLines="2"` com `wrap_content`, e cabeçalhos devem usar `minHeight="56dp"` com `wrap_content` para evitar cortes.
- **Alvos de Toque (WCAG 2.2)**: Botões de cabeçalho e ações táteis devem possuir no mínimo `48dp x 48dp` com afordância tátil explícita (chevrons em cards interativos).

---

## 🧪 3. Validação e Testes Unitários

- Sempre executar os testes unitários após qualquer alteração em regras de classificação ou parsers:
  ```bash
  .\gradlew.bat testDebugUnitTest
  ```

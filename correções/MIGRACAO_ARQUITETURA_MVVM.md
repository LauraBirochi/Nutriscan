# 🏛️ Migração Arquitetural para Pragmatic Clean Architecture + MVVM

**Projeto:** NutriScan (`br.edu.scanner`)  
**Plataforma:** Android Nativo (Java 11, `minSdk 33`, `targetSdk 36`)  
**Arquitetura Adotada:** Pragmatic Clean Architecture + MVVM (Model-View-ViewModel)  
**Governança relacionada:** [AGENTS.md](../AGENTS.md)

---

## 📌 1. Diagnóstico Arquitetural Anterior (Por que a mudança foi necessária)

Embora o NutriScan já contasse com excelente separação no núcleo de negócio (`domain/ClassificacaoAnvisa`, `model/*`) e de persistência (`data/local/*`, `data/repository/*`), a inspeção estrutural do projeto revelou que a camada de apresentação operava, na prática, como **Activity-as-Controller / Layered MVC**, com três desvios importantes em relação à Clean Architecture documentada:

1. **Acoplamento direto da UI à infraestrutura e ao domínio (`Presentation → DataImpl / Domain`)**:
   - `ScanActivity`, `ProductDetailActivity` e `HistoryActivity` obtinham diretamente implementações concretas via singletons (`ProductRepositoryImpl.getInstance()` e `HistoryRepositoryImpl.getInstance(...)`).
   - `ProductDetailActivity` invocava diretamente `ClassificacaoAnvisa.classificar(...)` e orquestrava regras de exibição do selo ANVISA/NOVA 4 na camada de View.
   - `ScanActivity` concentrava máquina de estados (`isLoading`, cooldown anti-loop de `3500ms`), verificação de rede, consulta ao repositório e salvamento no Room dentro da Activity.
2. **Acoplamento entre bibliotecas de visão computacional e fluxo de UI**:
   - Processamento de frames do ML Kit precisava permanecer isolado na camada `analysis` em threads em background, sem vazar lógica de negócio para as Activities.

### Consequências práticas observadas
- **Testabilidade limitada da UI/apresentação**: Regras de cooldown anti-loop, estados de erro/sem rede e resolução dos estados regulatórios do card ANVISA não podiam ser testados em JVM pura (JUnit 4) sem depender de `Activity` ou Robolectric.
- **Ciclo de vida frágil**: Estado transiente ficava atrelado à instância da `Activity`.
- **Violação de inversão de dependência**: Camadas de apresentação conheciam implementações concretas de infraestrutura (`*RepositoryImpl`).

---

## 🎯 2. Análise de Decisão: Por que Pragmatic Clean Architecture + MVVM

Foram avaliadas quatro alternativas arquiteturais antes da migração:

| Alternativa | Aderência ao NutriScan | Motivo da escolha / descarte |
| :--- | :---: | :--- |
| **Manter Activity-as-Controller / MVC em camadas** | ❌ Descartada | Mantém lógica de estado, listeners e regras ANVISA acoplados à `Activity` e impede testes unitários puros de apresentação. |
| **Uncle Bob Strict Clean Architecture (UseCases granulares + multi-módulo + Mappers de ViewModel)** | ❌ Descartada | *Over-engineering* para um app Java de ~45 classes e 3 fluxos principais; multiplicaria interfaces e classes *passthrough* (`GetProductUseCase`, `SaveScanUseCase`) sem ganho proporcional. |
| **MVI estrito (Intent / Reducer / SideEffect)** | ❌ Descartada | Em Java 11 (sem *sealed classes* ou `StateFlow`/Coroutines), exige grande volume de boilerplate e colide com o `LiveData` já exposto nativamente pelo Room (`HistoryRepository`). |
| **Pragmatic Clean Architecture + MVVM** | ✅ **Adotada** | Aproveita Jetpack `ViewModel` + `LiveData` já presentes nas dependências AndroidX/Room, elimina acoplamentos concretos das Activities, isola a camada `analysis` e habilita testes unitários JVM rápidos com *fakes*. |

### Pilares da escolha adotada
- **Sem frameworks pesados de DI (Dagger/Hilt)**: Como o projeto possui apenas dois repositórios principais (`ProductRepository` e `HistoryRepository`) e três ViewModels com estado (`ScanViewModel`, `ProductDetailViewModel` e `HistoryViewModel`), uma `AppViewModelFactory` (`ViewModelProvider.Factory`) injeta interfaces de repositório via construtor com simplicidade máxima e zero geração de código em build.
- **Telas puramente de navegação preservadas sem boilerplate**: `MainActivity` (menu inicial com 85 linhas) e `SettingsActivity` (preferências locais em `SharedPreferences` com 154 linhas) permaneceram enxutas sem ViewModel artificial.
- **Domínio e Modelos 100% Java puro**: `domain` (`ClassificacaoAnvisa`) e `model` (`Produto`, `Nutrientes`, `Alerta`, `TipoAlerta`) continuam livres de imports `android.*`, `androidx.*`, `retrofit2.*`, `okhttp3.*` ou `androidx.room.*`.

---

## 🏗️ 3. Arquitetura Resultante e Separação de Responsabilidades

```text
  [presentation] (Activities + Adapter + ViewModels + AppViewModelFactory)
         │  observa LiveData / dispara eventos
         ▼
  [domain] & [model]  ◄──────  [analysis] (BarcodeAnalyzer, BarcodeListener,
   (Java puro: ANVISA,                      EanValidator — sem data/OkHttp)
    Produto, Nutrientes)
         ▲
         │ implementa contratos
  [data] (ProductRepositoryImpl, HistoryRepositoryImpl, Room, Retrofit, Cache L1)
```

### Mudanças estruturais realizadas

#### 3.1. Consolidação pós-remoção do OCR e imutabilidade de domínio
- Após a remoção do fluxo de OCR e auditoria assíncrona de rótulo (`OcrScanActivity`, `OcrFrameProcessor`, `LabelAuditEngine`, `NutritionOcrParser`), foram removidos os contratos e listeners órfãos (`ProductUpdateListener`, `updateProduct`, `add/removeProductUpdateListener`, `notifyProductUpdated`) de `ProductRepository` e `ProductRepositoryImpl`, além dos mutadores de nutrientes e da flag `auditadoViaRotuloOficial` em `Produto`.
- `ProductDetailViewModel` deixou de depender de `ProductRepository` e `HistoryRepository`, recebendo construtor padrão sem parâmetros via `AppViewModelFactory`.

#### 3.2. Infraestrutura MVVM e Testabilidade em JVM
- **`presentation/viewmodel/SafeMutableLiveData.java`**: Subclasse de `MutableLiveData<T>` que mantém `volatile T latestValue` para permitir leitura síncrona em testes JVM (`unitTests.isReturnDefaultValues = true`, onde `Looper.getMainLooper()` é nulo) e seleciona automaticamente `super.setValue` (Main Thread) ou `super.postValue` (background thread) em runtime Android.
- **`presentation/viewmodel/AppViewModelFactory.java`**: Fábrica central que instancia `ScanViewModel`, `ProductDetailViewModel` e `HistoryViewModel` injetando `ProductRepository` e `HistoryRepository` quando necessários.

#### 3.3. ViewModels e Views reativas
- **`ScanViewModel` + `ScanUiState` + `ScanActivity`**:
  - Estados explícitos em `ScanUiState.Status`: `IDLE`, `LOADING`, `SUCCESS`, `NOT_FOUND`, `ERROR`, `NO_NETWORK`, com `consumeFeedbackEvent()` (`AtomicBoolean`) para impedir reemissão de `Toast`s e timers na recriação da Activity.
  - O `ViewModel` centraliza o debounce atômico (`AtomicBoolean isLoading`), o cooldown anti-loop (`3500ms` com campos `volatile`), o fluxo offline sem disparo de rede, a gravação no histórico em `onSuccess` e o cancelamento de chamadas em `onCleared()`.
  - A `ScanActivity` observa `uiState` via `renderUiState(...)` e mantém apenas timers/animações de UI, controle de câmera (`BarcodeAnalyzer`) e guarda `hasNavigated` antes de chamar `ProductDetailActivity` + `finish()`.
- **`ProductDetailViewModel` + `ProductDetailActivity`**:
  - Enum `AnvisaCardState`: `SEM_DADOS_NUTRICIONAIS`, `TABELA_INCOMPLETA`, `NOVA4_SEM_LUPAS`, `SAUDAVEL`, `COM_ALERTAS`.
  - Gerencia `produtoLiveData`, classificação do card ANVISA (`resolveAnvisaCardState`), verificação de tabela nutricional (`hasValidNutrients`) e formatação de texto compartilhável (`buildShareText`).
- **`HistoryViewModel` + `HistoryActivity` + `HistoryAdapter`**:
  - Expõe `getRecentScansLive()`, `clearHistory()` e `removeScan(String ean)`, isolando `HistoryActivity` de `HistoryRepositoryImpl`.
  - O `HistoryAdapter` compartilha `ProductDetailViewModel.resolveAnvisaCardState(produto)`, alinhando badges de `NOVA 4` sem lupas e tabelas incompletas com a tela de detalhes.

#### 3.4. Refinamentos Estruturais e de Ciclo de Vida
- **Proteção contra congelamento de câmera e perda de estado no scanner**: `ScanActivity.onBarcodeDetected` retoma explicitamente o `BarcodeAnalyzer` quando `ScanViewModel` rejeita leitura em cooldown sem consulta ativa; `ScanActivity.onResume` preserva estados ativos (`LOADING` e `NOT_FOUND`).
- **Leitura offline via Cache L1 e desacoplamento de preferências**: `ProductRepository.hasCachedProduct` permite consultas offline para itens já em cache; `HistoryRepositoryImpl` injeta `BooleanSupplier` para verificação de preferência.
- **Deduplicação de `WindowInsets`**: `BaseActivity.applySystemBarsPadding(...)` centraliza a aplicação de insets (`systemBars()` e `displayCutout()`) preservando o padding inicial em `MainActivity`, `ScanActivity`, `ProductDetailActivity` e `SettingsActivity`.

---

## 📊 4. Métricas de Desacoplamento Verificadas

| Critério Arquitetural | Antes | Depois |
| :--- | :--- | :--- |
| Activities importando `*RepositoryImpl` | 3 (`ScanActivity`, `ProductDetailActivity`, `HistoryActivity`) | **0** |
| Activities importando `ClassificacaoAnvisa` | 1 (`ProductDetailActivity`) | **0** |
| `analysis` importando `br.edu.scanner.data` / `OkHttp` / `Retrofit` | 1 (era `LabelAuditEngine`, hoje removido) | **0** |
| Imports de Android/Retrofit/Room em `domain` e `model` | 0 | **0** |
| Cobertura unitária JVM da camada de apresentação | 0 suítes | **3 suítes** (`ScanViewModelTest`, `ProductDetailViewModelTest`, `HistoryViewModelTest`) |

---

## 📁 5. Inventário de Arquivos da Arquitetura MVVM Atual

### Criados na Migração (Produção)
- `app/src/main/java/br/edu/scanner/presentation/viewmodel/SafeMutableLiveData.java`
- `app/src/main/java/br/edu/scanner/presentation/viewmodel/AppViewModelFactory.java`
- `app/src/main/java/br/edu/scanner/presentation/viewmodel/ScanUiState.java`
- `app/src/main/java/br/edu/scanner/presentation/viewmodel/ScanViewModel.java`
- `app/src/main/java/br/edu/scanner/presentation/viewmodel/ProductDetailViewModel.java`
- `app/src/main/java/br/edu/scanner/presentation/history/HistoryViewModel.java`

### Modificados (Produção & Governança)
- `app/src/main/java/br/edu/scanner/data/repository/ProductRepository.java`
- `app/src/main/java/br/edu/scanner/data/repository/ProductRepositoryImpl.java`
- `app/src/main/java/br/edu/scanner/data/repository/HistoryRepositoryImpl.java`
- `app/src/main/java/br/edu/scanner/data/mapper/ProductMapper.java`
- `app/src/main/java/br/edu/scanner/data/mapper/RecentProductMapper.java`
- `app/src/main/java/br/edu/scanner/data/api/ResilientDns.java`
- `app/src/main/java/br/edu/scanner/model/Produto.java`
- `app/src/main/java/br/edu/scanner/BaseActivity.java`
- `app/src/main/java/br/edu/scanner/MainActivity.java`
- `app/src/main/java/br/edu/scanner/ProductDetailActivity.java`
- `app/src/main/java/br/edu/scanner/ScanActivity.java`
- `app/src/main/java/br/edu/scanner/SettingsActivity.java`
- `app/src/main/java/br/edu/scanner/presentation/history/HistoryActivity.java`
- `app/src/main/java/br/edu/scanner/presentation/history/HistoryAdapter.java`
- `AGENTS.md` (atualização das Seções 2.1 e 2.4)

### Testes Unitários JVM (Apresentação)
- `app/src/test/java/br/edu/scanner/presentation/viewmodel/ScanViewModelTest.java`
- `app/src/test/java/br/edu/scanner/presentation/viewmodel/ProductDetailViewModelTest.java`
- `app/src/test/java/br/edu/scanner/presentation/viewmodel/HistoryViewModelTest.java`

---

## ✅ 6. Validação Executada

- **Comando executado:** `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain`
- **Resultado:** `BUILD SUCCESSFUL`
- **Suítes de teste JVM (`app/build/test-results/testDebugUnitTest/`):** **91 testes** em **13 suítes**, com **0 falhas**, **0 erros** e **0 testes ignorados (`skipped=0`)**:
  - `ScanViewModelTest`: 11 testes (estados `IDLE`, `LOADING`, `SUCCESS`, `NOT_FOUND`, `ERROR`, `NO_NETWORK`, consumo único via `consumeFeedbackEvent()`, leitura offline com item em Cache L1, bloqueio por concorrência, cooldown anti-loop, `resetToIdle` e `onCleared` limpando estado de carregamento)
  - `ProductDetailViewModelTest`: 4 testes (`AnvisaCardState` nos 5 estados, `hasValidNutrients`, `setInitialProduct` e `buildShareText`)
  - `HistoryViewModelTest`: 3 testes (`getRecentScansLive`, `clearHistory`, `removeScan`)
  - Demais suítes existentes (`ClassificacaoAnvisaTest`, `EanValidatorTest`, `ExampleUnitTest`, `ProductMapperTest`, `ProductRepositoryImplTest`, DTOs, `RecentProductMapperTest` e `ConvertersTest`): 73 testes mantidos 100% verdes.
- **Verificações estáticas de fronteira e limpeza:**
  - Zero ocorrências de `*RepositoryImpl`, `ClassificacaoAnvisa`, `OpenFoodFactsApi` ou `AppDatabase` nas `*Activity.java`.
  - Zero imports de `br.edu.scanner.data`, `ApiClient`, `okhttp3` ou `retrofit2` em `analysis/*.java`.
  - Zero imports de framework Android/AndroidX/Retrofit/OkHttp/Room em `domain/*.java` e `model/*.java`.
  - Zero imports não utilizados e zero métodos/campos privados ociosos em todo o código de produção (`app/src/main/java`).

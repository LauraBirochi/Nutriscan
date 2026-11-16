# 📚 Índice Geral e Guia de Execução das Correções — NutriScan

**Projeto:** NutriScan (`br.edu.scanner`)  
**Diretório Base:** `C:\Users\biroc\AndroidStudioProjects\Scanner`  
**Objetivo:** Arquitetura modular de correções dividida em arquivos independentes para execução à prova de alucinações e regressões.

---

## 🎯 Visão Geral

Este conjunto de documentos substitui uma execução monolítica por **fases isoladas e testáveis**. Cada arquivo contém:
- Diagnóstico exato do problema com linhas do código atual.
- Código **Antes** vs. Código **Depois** proposto.
- Justificativa técnica e impacto regulatório (ANVISA / Nutri-Score / NOVA).
- Casos de teste específicos (Unit Tests e DTO Mocks).
- Critérios de Aceite para transição de fase.

---

## 🗺️ Mapa de Documentos

| Arquivo | Componente / Arquivo Alvo | Resumo da Intervenção | Dependências |
| :--- | :--- | :--- | :--- |
| **`01_CORRECAO_NUTRIMENTOS_DTO.md`** | `NutrimentsDto.java` | Inferência (`fat=0` $\rightarrow$ `satFat=0`), correção kJ $\rightarrow$ kcal, `mergeFrom` granular nutriente a nutriente e filtros de escalas espúrias. | Nenhuma |
| **`02_CORRECAO_PRODUTO_DTO.md`** | `ProductDto.java` | Correção do `isFullyClassified()` de `||` para `&&`, sanitização de NOVA (`1..4`), cópia de metadados (`categoriesTags`, `quantity`, `nutritionDataPer`). | Requer `01` |
| **`03_CORRECAO_MAPPER_E_DETECCAO_LIQUIDOS.md`** | `ProductMapper.java` | Detecção precisa de líquidos via Regex de volume, `nutrition_data_per`, palavras-chave; filtro de `"UNKNOWN"` no Nutri-Score; normalização de sódio/açúcar. | Requer `01` e `02` |
| **`04_CORRECAO_REPOSITORIO_CASCATA_E_CACHE.md`** | `OpenFoodFactsApi.java` & `ProductRepositoryImpl.java` | `page_size=25`, ranking por pontuação de completude, filtro semântico de variantes (impede misturar Zero com Açúcar) e proteção contra envenenamento de cache. | Requer `01`, `02` e `03` |
| **`05_CORRECAO_UI_E_OCR_SYNC.md`** | `Nutrientes.java`, `ProductDetailActivity.java`, `BarcodeAnalyzer.java` | Diferenciar zero legítimo (diet/zero) de ausência de dados; sincronizar resultado do OCR com o cache L1; ignorar leituras espúrias. | Requer `03` e `04` |
| **`06_AUDITORIA_FALHAS_ADORMECIDAS.md`** | Arquitetura Global | Livro de Suposições (Assumptions Ledger) com 10 falhas latentes mapeadas, testes de falsificação e prevenção de regressão. | Consulta transversal |
| **`07_PLANO_ARMAZENAMENTO_HISTORICO_30_RECENTES.md`** | Visão Geral de Armazenamento | Índice e regras de negócio para retenção estrita dos 30 produtos mais recentes. | Requer `05` |
| **`07A_ARMAZENAMENTO_SCHEMA_E_ENTIDADES.md`** | `libs.versions.toml`, `build.gradle.kts`, `HistoricoTypeConverters`, `HistoricoProdutoEntity` | Configuração Room no Gradle, schema SQLite e conversores JSON de `Nutrientes` e `List<Alerta>`. | Nenhuma (Backend puro) |
| **`07B_ARMAZENAMENTO_DAO_E_MOTOR_DE_EVICCAO_30.md`** | `HistoricoDao`, `ScannerDatabase`, `HistoryStorageManager` | Motor transacional de Upsert + Poda atômica (`LIMIT 30`) e fila assíncrona (`SingleThreadExecutor`). | Requer `07A` |
| **`07C_ARMAZENAMENTO_INTEGRACAO_REPOSITORIO_E_FLUXO.md`** | `ScanActivity`, `ProductDetailActivity`, `SettingsActivity` | Gravação automática pós-scan, fallback offline nos 30 salvos e atualização pós-OCR. | Requer `07B` |
| **`07D_ARMAZENAMENTO_CONTRATO_UI_E_ESPACOS_ABERTOS.md`** | `HistoryActivity`, `HistoryAdapter`, `MainActivity` | Esqueleto completo da UI com **espaços abertos parametrizados** (`[PREENCHER_QUANDO_TELA_PRONTA]`) para IDs do XML. | Requer `07C` + Layout XML da Tela |

---

## 🔄 Ordem Recomendada de Implementação

```mermaid
flowchart TD
    Step1["01: NutrimentsDto.java<br/>(Inferência e Granularidade)"] --> Step2["02: ProductDto.java<br/>(Critério de Completude &&)"]
    Step2 --> Step3["03: ProductMapper.java<br/>(Detecção Líquidos e Unidades)"]
    Step3 --> Step4["04: ProductRepositoryImpl.java<br/>(Ranking, Cascata e Cache)"]
    Step4 --> Step5["05: UI e Sincronização OCR<br/>(Tabela Zero vs Pendente)"]
    Step5 --> StepTest["Testes Unitários e Instrumentados<br/>(Validar Casos Dourados)"]
```

---

## 🧪 Casos de Teste "Dourados" (Golden Test Cases)

Todas as correções devem ser validadas contra estes três cenários empíricos que falhavam anteriormente:

### 1. Monster Ultra Strawberry Dreams (Lata Rosa - Zero Açúcar)
- **EANs de teste:** `0070847896432` (incompleto) $\rightarrow$ deve buscar irmão `0070847891857` / `5056784900543`.
- **Resultado Esperado:**
  - Nome: *Monster Ultra Strawberry Dreams*
  - Açúcares: `0,0 g / 100ml`
  - Calorias: `~2 kcal / 100ml` (não `0 kcal` fantasma e não pendente)
  - Classificação ANVISA: **Nenhum alerta de lupa** (produto dentro dos limites saudáveis, card verde).
  - Nutri-Score: `C` (não `"UNKNOWN"`).
  - NOVA: `4` (Ultraprocessado).

### 2. Monster Pipeline Punch (Lata Rosa - Com Açúcar e Suco)
- **EANs de teste:** `4897036693254` (sem volume/categoria) ou `9342866000772` (`sat-fat` nulo).
- **Resultado Esperado:**
  - Identificado como **Líquido** (`ehLiquido = true`).
  - Açúcares Totais: `8,0g` a `10,0g / 100ml`.
  - Classificação ANVISA: **ALTO EM AÇÚCAR ADICIONADO** (pois $8,0\text{g} \ge 7,5\text{g}/100\text{ml}$ para bebidas).
  - Gordura Saturada: `0,0 g` (inferido de `fat=0`).
  - Nutri-Score: `E`.

### 3. Água Mineral ou Chá Diet (100% Zero Nutrientes)
- **Resultado Esperado:**
  - Valores exibidos: `0 kcal`, `0,0 g gorduras`, `0,0 g açúcares`, `0 mg sódio`.
  - UI: **Card verde de conformidade**, e **NÃO** o card amarelo *"Tabela nutricional pendente na base pública"*.

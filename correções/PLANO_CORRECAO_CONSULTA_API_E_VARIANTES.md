# 🛠️ Plano de Correção Completo — Consulta da API, Seleção de Variantes e Classificação ANVISA

**Projeto:** NutriScan (`br.edu.scanner`)  
**Diretório:** `C:\Users\biroc\AndroidStudioProjects\Scanner`  
**Status:** Planejamento Técnico Detalhado (Aguardando aprovação para implementação)

---

## 📌 1. Contexto do Problema e Evidências Reais na API

Ao escanear produtos reais — como o **Monster Rosa** (*Monster Ultra Strawberry Dreams* ou *Monster Pipeline Punch*) — o aplicativo apresenta três sintomas intermitentes:
1. **Resultado Incompleto**: Exibe o produto, mas sem Nutri-Score, sem classificação NOVA ou sem parte da tabela nutricional, mesmo existindo registros completos do mesmo produto na API.
2. **Resultado Totalmente Nulo de Alertas (ou "Tabela Pendente")**: Produtos ricos em açúcar (como *Monster Pipeline Punch*) aparecem como *"Dentro dos limites saudáveis"* (sem lupas da ANVISA), ou produtos zero açúcar (como *Monster Ultra Strawberry Dreams*) aparecem como *"Tabela nutricional pendente na base pública"* com todos os valores `--`.
3. **Ausência de Retorno ("Produto não encontrado" / Falha na Cascata)**: A busca complementar falha silenciosamente ou o app retorna dados vazios que ficam presos no cache em memória.

### 📊 Evidência Empírica Obtida no Catálogo do Open Food Facts

A consulta direta na API do Open Food Facts comprova que um único produto possui múltiplos registros (variantes por país, lote, tamanho de lata ou cadastros parciais de usuários):

| Produto | Código (EAN/UPC) | Nome na API | Nutri-Score | NOVA | Kcal | Açúcar (100ml) | Gord. Sat. (100ml) | Sódio (100ml) | Situação do Registro |
| :--- | :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :--- |
| **Monster Ultra Strawberry Dreams** | `0070847896432` | *Monster Energy Ultra Strawberry Dream* | `unknown` | `""` | `null` | `null` | `null` | `null` | **Incompleto** (sem nutrientes e nome no singular) |
| **Monster Ultra Strawberry Dreams** | `0070847896463` | *Ultra Strawberry Dreams* | `unknown` | `""` | `5` | `2g` | `null` | `null` | **Parcial** (sem sódio, gord. sat., NOVA e Nutri-Score) |
| **Monster Ultra Strawberry Dreams** | `0070847891833` | *Monster Energy Ultra Strawberry Dreams* | `c` | `4` | `1.47` | `0g` | `0g` | `5.88E-8g` | **Corrompido** (sódio em escala errada $\rightarrow$ `0mg`) |
| **Monster Ultra Strawberry Dreams** | `0070847891857` | *Ultra Strawberry Dreams* | `c` | `4` | `2.11` | `0g` | `0g` | `0.055g` (`55mg`) | ✅ **100% Completo e Exato** |
| **Monster Ultra Strawberry Dreams** | `5056784900543` | *Ultra Strawberry Dreams* | `c` | `4` | `2.0` | `0g` | `0g` | `0.064g` (`64mg`) | ✅ **100% Completo e Exato** |
| **Monster Pipeline Punch (Rosa)** | `9342866000772` | *Monster Pipeline Punch* | `e` | `4` | `38.5` | `9.0g` | `null` | `0.016g` (`16mg`) | **Quase completo** (`saturated-fat` omitido pois `fat=0`) |
| **Monster Pipeline Punch (Rosa)** | `4897036693254` | *Monster Energy Pipeline Punch* | `unknown` | `""` | `36` | `8.7g` | `null` | `null` | **Parcial e sem categoria/volume** (tratado como sólido!) |
| **Monster Pipeline Punch (Rosa)** | `5060639126095` | *Pipeline Punch* | `e` | `4` | `45` | `10.0g` | `0g` | `0.016g` (`16mg`) | ✅ **100% Completo e Exato** |
| **Monster Pipeline Punch (Rosa BR)** | `7898938890045` | *Pipeline Punch Juice* | `e` | `4` | `35` | `8.0g` | `0g` | `0.014g` (`14mg`) | ✅ **Completo** (mas `added-sugars_100g: 16` = valor da porção) |

---

## 🔍 2. Diagnóstico das Causas-Raiz no Código

### Causa-Raiz A: Critério de Completude (`isFullyClassified`) Prematuro e Frágil
* **Onde ocorre:** `app/src/main/java/br/edu/scanner/data/dto/ProductDto.java` (linhas 162–184) e `NutrimentsDto.java` (linhas 127–132).
* **Problema Técnico:**
  1. `isFullyClassified()` utiliza `(hasNutriScore() || hasNovaGroup())` com operador **`||` (OU)**. Basta o produto ter `NOVA = 4` (mesmo com `Nutri-Score = unknown`) para o método retornar `true` e **abortar** a reconsulta em cascata (`trySmartSiblingFallback`).
  2. `hasNovaGroup()` verifica apenas `novaGroup != null && !novaGroup.trim().isEmpty()`, aceitando valores inválidos como `"not-applicable"`, `"unknown"` ou decimais corrompidos (`"0.84535"`).
  3. `NutrimentsDto.hasAnvisaCoreNutrients()` exige `getSaturatedFat100g() != null`. Em bebidas (onde `fat_100g = 0`), a API frequentemente omite `saturated-fat_100g` (`null`). Isso faz o app descartar registros excelentes (como `9342866000772`).
  4. Por outro lado, cadastros "fantasmas" onde o usuário preencheu tudo com `0` (`kcal: 0, sugars: 0, fat: 0, sodium: 0`) passam em `hasAnvisaCoreNutrients()` porque `0.0 != null`, impedindo a busca de um irmão real.

### Causa-Raiz B: Seleção Ingênua de Irmãos e Limite Curto na Busca (`trySmartSiblingFallback`)
* **Onde ocorre:** `app/src/main/java/br/edu/scanner/data/repository/ProductRepositoryImpl.java` (linhas 190–288).
* **Problema Técnico:**
  1. **`page_size = 5` (linha 212):** Produtos populares têm entre 15 e 30 variantes cadastradas. Os 5 primeiros resultados sem ordenação por completude frequentemente são rascunhos incompletos, deixando a variante completa de fora.
  2. **Ausência de Ranking/Pontuação e `break` imediato (linhas 228–244):** O loop percorre a lista e dá `break` no primeiro item que retornar `isFullyClassified()`, sem comparar qual candidato possui a melhor qualidade de dados e sem agregar informações de múltiplos irmãos complementares.
  3. **Ausência de Filtro de Similaridade de Nome:** Uma busca por `"Monster Energy Ultra Strawberry Dream"` pode trazer nos resultados `"Monster Energy"` tradicional (com 11g de açúcar/100ml). Sem validar se os tokens da variante (`"ultra"`, `"strawberry"`) batem, o app corre o risco de mesclar nutrientes de uma versão com açúcar em uma versão Zero Açúcar (ou vice-versa).
  4. **Mesclagem Tudo-ou-Nada (`ProductDto.mergeFromSibling`, linhas 189–216):** Substitui o objeto `nutriments` inteiro apenas se `!hasAnvisaNutrients()`, nunca preenchendo campos nulos individualmente (ex: herdar `sodium_100g` ou `energy-kcal_100g` de um irmão quando o produto base já tem `sugars_100g`).

### Causa-Raiz C: Falha na Detecção de Líquido vs. Sólido (`checkIfLiquid`) Zerando Alertas da ANVISA
* **Onde ocorre:** `app/src/main/java/br/edu/scanner/data/mapper/ProductMapper.java` (linhas 99–137) e `ProductDto.java` (linhas 189–216).
* **Problema Técnico:**
  1. Na ANVISA (`ClassificacaoAnvisa.java`), o limite de açúcar adicionado para **líquidos é $\ge 7,5\text{g}/100\text{ml}$**, mas para **sólidos é $\ge 15,0\text{g}/100\text{g}$** (o dobro!).
  2. Bebidas açucaradas (como *Monster Pipeline Punch*, *Mango Loco* e refrigerantes) têm entre **$8,0\text{g}$ e $11,4\text{g}$ de açúcar por $100\text{ml}$**.
  3. Em `ProductDto.mergeFromSibling()`, os campos **`categoriesTags` e `quantity` nunca são copiados do irmão**.
  4. Além disso, `ProductMapper.checkIfLiquid()` usa `q.endsWith("ml")` (linhas 130–131). Quando `quantity` vem como `"473 ml, 16 fl oz"` ou `"16 oz"`, `endsWith("ml")` retorna **`false`**! E o campo `nutrition_data_per: "100ml"` da API não é lido.
  5. **Consequência:** A bebida é classificada como **sólido** (`ehLiquido = false`), o corte sobe para $15\text{g}$, e um produto com $9\text{g}$ ou $10\text{g}$ de açúcar/100ml recebe **ZERO alertas da ANVISA**!

### Causa-Raiz D: Contradição entre Camada de Dados e UI (`hasValidNutrients`)
* **Onde ocorre:** `app/src/main/java/br/edu/scanner/ProductDetailActivity.java` (linhas 449–470 e 535–563).
* **Problema Técnico:**
  - `ProductDetailActivity.hasValidNutrients()` exige que pelo menos um entre `kcal`, `acucaresTotais`, `gordurasTotais` ou `sodioMg` seja estritamente **`> 0`**.
  - Em produtos diet/zero ou águas onde os valores reais (ou corrompidos na escala `E-8`) resultam em `0`, a tela exibe **"Tabela nutricional pendente na base pública"** e oculta os valores com `--`.

### Causa-Raiz E: Bloqueio (HTTP 503) no Endpoint `cgi/search.pl` e Poluição do `MEMORY_CACHE`
* **Onde ocorre:** `OpenFoodFactsApi.java` (linha 32) e `ProductRepositoryImpl.java` (linhas 40–41 e 290–307).
* **Problema Técnico:**
  1. O endpoint legado em Perl `cgi/search.pl` sofre *rate-limiting* severo do Open Food Facts, retornando páginas HTML de erro 503 (*"Page temporarily unavailable"*), o que faz o Gson/Retrofit cair em `onFailure`.
  2. Quando a busca em cascata falha por rede/503, `deliverSuccess()` salva o `Produto` incompleto no `MEMORY_CACHE` (L1). Qualquer leitura subsequente do mesmo código retorna a versão incompleta do cache em `0ms`, sem tentar buscar na rede novamente.

---

## 🛠️ 3. Planejamento Detalhado de Implementação (Onde e Como Implementar)

### Etapa 1: Inferência Nutricional, Saneamento de Escalas e Mesclagem Granular (`NutrimentsDto.java`)
* **Arquivo:** `app/src/main/java/br/edu/scanner/data/dto/NutrimentsDto.java`
* **Linhas afetadas:** 11–133
* **Justificativa:** Evitar que a omissão de `saturated-fat_100g` (quando `fat_100g == 0`) ou de `sugars_100g` (quando `carbohydrates_100g == 0`) invalide tabelas nutricionais completas; corrigir a conversão de `energy_100g` (kJ $\rightarrow$ kcal) e permitir fusão nutriente a nutriente entre registros irmãos.
* **O que implementar:**
  1. Adicionar o campo `@SerializedName("carbohydrates_100g") private Double carbohydrates100g;` e `@SerializedName("energy-kj_100g") private Double energyKj100g;`.
  2. Em `getSaturatedFat100g()` (linhas 90–92):
     - Se `saturatedFat100g` e `saturatedFat` forem `null`, mas `getFat100g() != null && getFat100g() == 0.0`, retornar `0.0`.
  3. Em `getSugars100g()` (linhas 78–80):
     - Se `sugars100g` e `sugars` forem `null`, mas `carbohydrates100g != null && carbohydrates100g == 0.0`, retornar `0.0`.
  4. Em `getEnergyKcal100g()` (linhas 68–76):
     - Corrigir a conversão de kJ para kcal: se vier via `energyKj100g` ou `energy100g`, converter dividindo por `4.184` sempre que `energyKcal100g == null` (sem a trava falha `energy100g > 100` que inflava bebidas de baixa caloria).
  5. Criar método `mergeFrom(NutrimentsDto other)`:
     - Para cada nutriente (`energyKcal100g`, `sugars100g`, `addedSugars100g`, `fat100g`, `saturatedFat100g`, `sodium100g`, `salt100g`, `proteins100g`, `fiber100g`), se o valor atual for `null` (ou se o sódio atual for corrompido `< 0.0005` e o do irmão for `>= 0.001`), copiar o valor do irmão.
  6. Criar método `hasMeaningfulNutrients()`:
     - Retornar `true` se `hasAnvisaCoreNutrients()` for verdadeiro **E** pelo menos um valor nutricional (`energyKcal`, `sugars`, `fat`, `sodium`, `salt` ou `proteins`) for `> 0.0005`, evitando que tabelas "zeradas" falsas sejam tratadas como completas.

---

### Etapa 2: Critério Rigoroso de Completude e Herança Completa no Produto (`ProductDto.java`)
* **Arquivo:** `app/src/main/java/br/edu/scanner/data/dto/ProductDto.java`
* **Linhas afetadas:** 50–217
* **Justificativa:** Garantir que a cascata sempre busque variantes quando faltar Nutri-Score **ou** NOVA **ou** categorias/volume, e garantir que `mergeFromSibling` copie todos os metadados necessários para classificar líquidos vs. sólidos.
* **O que implementar:**
  1. Adicionar campo `@SerializedName("nutrition_data_per") private String nutritionDataPer;` (e respectivo getter).
  2. Em `hasNovaGroup()` (linhas 172–174):
     - Validar se `novaGroup` limpo corresponde a `"1"`, `"2"`, `"3"` ou `"4"` (ou converter de `"1.0"`..`"4.0"`).
  3. Em `isFullyClassified()` (linhas 182–184):
     - Alterar de `hasValidName() && hasAnvisaNutrients() && (hasNutriScore() || hasNovaGroup())` para:
       ```java
       public boolean isFullyClassified() {
           return hasValidName()
                   && hasMeaningfulAnvisaNutrients()
                   && hasNutriScore()
                   && hasNovaGroup()
                   && hasLiquidOrSolidContext();
       }
       ```
     - Onde `hasLiquidOrSolidContext()` verifica se há `categories`, `categoriesTags`, `quantity` ou `nutritionDataPer`.
  4. Em `mergeFromSibling(ProductDto sibling)` (linhas 189–216):
     - Substituir o bloco condicional tudo-ou-nada de `nutriments` por mesclagem granular: se `this.nutriments == null`, clonar do irmão; caso contrário, chamar `this.nutriments.mergeFrom(sibling.getNutriments())`.
     - Copiar também `categoriesTags`, `quantity` e `nutritionDataPer` quando ausentes no produto base.

---

### Etapa 3: Detecção Precisa de Líquidos e Saneamento de Unidades (`ProductMapper.java`)
* **Arquivo:** `app/src/main/java/br/edu/scanner/data/mapper/ProductMapper.java`
* **Linhas afetadas:** 32–137
* **Justificativa:** Impedir que bebidas como *Monster Pipeline Punch* sejam avaliadas como alimentos sólidos (o que dobra a tolerância de açúcar de 7,5g para 15g e omite o alerta da ANVISA) e impedir que `nutriscore_grade = "unknown"` apareça na tela como `"Classificação UNKNOWN calculada"`.
* **O que implementar:**
  1. Em `toDomain(ProductDto dto)` (linha 41):
     - Usar `dto.hasNutriScore() ? dto.getNutriscoreGrade().trim().toUpperCase(Locale.ROOT) : null` para nunca passar `"UNKNOWN"` ou `"NOT-APPLICABLE"` para a entidade de domínio `Produto`.
     - Usar `dto.hasNovaGroup() ? normalizeNovaGroup(dto.getNovaGroup()) : null`.
  2. Em `extractNutrientes(NutrimentsDto dto)` (linhas 64–80):
     - **Saneamento de Açúcar Adicionado:** Se `addedSugars100g` for maior que `sugars100g` (erro comum na API onde o usuário cadastrou o valor da porção de 200ml/473ml no campo `_100g`, como no código `7898938890045`), limitar `acucaresAdicionados = acucaresTotais`.
     - **Saneamento de Escala de Sódio:** Se `sodium100g > 10.0` (usuário digitou miligramas como se fossem gramas, ex: `76` no código `0070841022806`), usar o valor diretamente em `mg` sem multiplicar por `1000.0`. Se `sodium100g > 0 && sodium100g < 0.001` e `salt100g` for plausível, priorizar o cálculo via `salt100g`.
  3. Em `checkIfLiquid(ProductDto dto)` (linhas 99–137):
     - **Regra 1:** Verificar `"100ml".equalsIgnoreCase(dto.getNutritionDataPer())`.
     - **Regra 2:** Verificar `quantity` com Regex (`(?i).*\\b\\d+(?:[.,]\\d+)?\\s*(ml|l|cl|dl|fl\\.?\\s*oz|oz|litro|litros)\\b.*`), reconhecendo formatos compostos como `"473 ml, 16 fl oz"` e `"12oz"`.
     - **Regra 3:** Expandir palavras-chave em `categories`, `categoriesTags` e `productName` para incluir `"energy drink"`, `"energético"`, `"energetico"`, `"soda"`, `"refresco"`, `"néctar"`, `"nectar"`, `"isotônico"`, `"isotonico"`, `"cerveja"`, `"beer"`, `"wine"`, `"vinho"`, `"iogurte líquido"`.

---

### Etapa 4: Ranking de Irmãos por Pontuação, Filtro Semântico e Busca Resiliente (`OpenFoodFactsApi.java` e `ProductRepositoryImpl.java`)
* **Arquivos:**
  - `app/src/main/java/br/edu/scanner/data/api/OpenFoodFactsApi.java` (linhas 23–41)
  - `app/src/main/java/br/edu/scanner/data/repository/ProductRepositoryImpl.java` (linhas 33–308)
* **Justificativa:** Encontrar com precisão a variante idêntica completa mesmo quando houver dezenas de cadastros duplicados na API, evitando misturar sabores/linhas diferentes e evitando bloqueios HTTP 503 do `cgi/search.pl`.
* **O que implementar:**
  1. Em `REQUEST_FIELDS` (`ProductRepositoryImpl.java`, linhas 33–36):
     - Adicionar `nutrition_data_per,serving_size,carbohydrates_100g,energy-kj_100g`.
  2. Em `OpenFoodFactsApi.java`:
     - Adicionar endpoint de busca v2 (`/api/v2/search`) ou Search-a-licious e manter `cgi/search.pl` como fallback secundário, aumentando `page_size` de `5` para **`25`**.
  3. Em `ProductRepositoryImpl.trySmartSiblingFallback()` (linhas 190–269):
     - **Filtro de Compatibilidade Semântica (`isCompatibleSibling(ProductDto base, ProductDto candidate)`)**:
       - Tokenizar o nome normalizado (minúsculas, sem acentos, removendo volumes como `473ml`/`500ml` e normalizando plurais simples como `dreams` $\rightarrow$ `dream`).
       - Garantir que palavras críticas de variante (como `"ultra"`, `"zero"`, `"diet"`, `"light"`, `"strawberry"`, `"pipeline"`, `"mango"`) presentes no produto base também estejam presentes no irmão candidato. Isso impede que um *Monster Tradicional* (com açúcar) seja mesclado em um *Monster Ultra* (zero açúcar).
     - **Cálculo de Score de Completude (`scoreProductCompleteness(ProductDto dto)`)**:
       - Atribuir pontuação objetiva a cada irmão compatível:
         - `+40`: Possui tríade ANVISA significativa (`hasMeaningfulNutrients()`).
         - `+15`: Possui `energy-kcal_100g > 0`.
         - `+15`: Possui `hasNutriScore()`.
         - `+15`: Possui `hasNovaGroup()`.
         - `+10`: Possui contexto de líquido/sólido (`categoriesTags`, `quantity` ou `nutrition_data_per`).
         - `+5`: Possui `imageUrl`.
     - **Fusão Multi-Irmãos Ordenada**:
       - Ordenar todos os irmãos compatíveis pelo score (decrescente) e executar `baseProduct.mergeFromSibling(sibling)` iterativamente nos melhores candidatos até que `baseProduct.isFullyClassified()` seja atingido.
  4. **Fallback de Busca por Termo Simplificado**:
     - Se a primeira busca com o nome completo retornar 0 irmãos compatíveis (ex: devido a erro de digitação no cadastro do produto base), realizar uma segunda tentativa com os tokens principais (Marca + 2 principais palavras do produto).
  5. **Proteção do `MEMORY_CACHE` (`deliverSuccess`, linhas 290–307)**:
     - Só armazenar no `MEMORY_CACHE` produtos que possuam dados nutricionais válidos (`produto.hasDadosNutricionais()`), evitando congelar respostas degradadas por falha temporária de rede.
     - Verificar `if (call.isCanceled()) return;` também no `onFailure` do `trySmartSiblingFallback`.

---

### Etapa 5: Distinção entre "Sem Tabela Cadastrada" e "Produto Zero Calorias/Nutrientes" na UI (`Nutrientes.java`, `Produto.java` e `ProductDetailActivity.java`)
* **Arquivos:**
  - `app/src/main/java/br/edu/scanner/model/Nutrientes.java`
  - `app/src/main/java/br/edu/scanner/ProductDetailActivity.java` (linhas 449–489 e 535–569)
* **Justificativa:** Produtos como água com gás, chás sem açúcar ou energéticos zero que tiveram sua tabela lida com sucesso da API não devem exibir a mensagem de erro *"Tabela nutricional pendente na base pública"*.
* **O que implementar:**
  1. Adicionar flag booleana `possuiTabelaNutricional` em `Nutrientes` (definida como `true` no `ProductMapper` quando `NutrimentsDto != null && dto.hasAnyNutrient()`, e `true` no retorno do `OcrScanActivity`).
  2. Em `ProductDetailActivity.hasValidNutrients(Nutrientes nut)`:
     - Verificar `nut != null && nut.isPossuiTabelaNutricional()` (ou se algum valor for `> 0`), permitindo exibir `0 kcal`, `0.0g` e o card verde *"Produto dentro dos limites regulatórios saudáveis"* para produtos genuinamente zero açúcar/gordura/sódio.
  3. Ao atualizar os nutrientes via OCR (`ProductDetailActivity.java`, linha 101), atualizar também o registro correspondente no `ProductRepositoryImpl` (Cache L1) para que reescaneamentos não percam a leitura do OCR.

---

## 📋 4. Resumo de Arquivos Impactados pelo Plano

| Arquivo | Tipo de Alteração | Prioridade |
| :--- | :--- | :---: |
| `app/src/main/java/br/edu/scanner/data/dto/NutrimentsDto.java` | Suporte a campos `*_serving`, `sodium_unit`, fallback proporcional por porção (`scaleFromServing`), inferência `fat=0 -> satFat=0`, `mergeFrom` granular e validação de nutrientes | **Alta (P0)** |
| `app/src/main/java/br/edu/scanner/data/dto/ProductDto.java` | Campos `serving_quantity`/`serving_size`, resolução regex de porção (`getResolvedServingQuantity`), `brands_tags`, injeção em `getNutriments()`, cópia em `mergeFromSibling` e validação `isFullyClassified()` | **Alta (P0)** |
| `app/src/main/java/br/edu/scanner/data/mapper/ProductMapper.java` | Detecção robusta de líquidos (`checkIfLiquid`), rastreamento de tríade ANVISA (`gordurasSaturadasInformadas`, `sodioInformado`), desambiguação `sodium_unit="mg"` vs. sal (`isSodiumConsistentInGrams`) | **Alta (P0)** |
| `app/src/main/java/br/edu/scanner/data/repository/ProductRepositoryImpl.java` | Busca estruturada v2 com fallback legado, `isCompatibleSibling` com marca e tokens significativos, rejeição de "casca vazia", score de completude e cache seguro | **Alta (P0)** |
| `app/src/main/java/br/edu/scanner/data/api/OpenFoodFactsApi.java` | Endpoint `api/v2/search` (`searchProductsV2`) e busca legada `cgi/search.pl` | **Média (P1)** |
| `app/src/main/java/br/edu/scanner/model/Nutrientes.java` | Flags `acucaresInformados`, `gordurasSaturadasInformadas`, `sodioInformado` (compatíveis com Room JSON legado) e `isAvaliacaoAnvisaCompleta()` | **Média (P1)** |
| `app/src/main/java/br/edu/scanner/analysis/BarcodeAnalyzer.java` | Restrição estrita a códigos de produto 1D (`EAN_13`, `EAN_8`, `UPC_A`, `UPC_E`), removendo `FORMAT_CODE_128` e `FORMAT_QR_CODE` | **Alta (P0)** |
| `app/src/main/java/br/edu/scanner/ScanActivity.java` | Cooldown anti-loop em `onNotFound`/`onError`, overlay persistente com retomada manual, cancelamento de animações residuais e timeout de detecção de 10s | **Alta (P0)** |
| `app/src/main/java/br/edu/scanner/analysis/NutritionOcrParser.java` | Remoção de `%VD` e `por 100g/ml`, extração dedicada de `kcal` em linhas `kJ / kcal`, inferência `fat=0 -> satFat=0` e flags de tríade ANVISA | **Média (P1)** |
| `app/src/main/java/br/edu/scanner/ProductDetailActivity.java` | Distinção entre tabela incompleta, NOVA 4 sem selos ANVISA e produto saudável completo; reativação clicável do card de OCR e persistência em Cache L1 + Room | **Média (P1)** |
| `app/src/main/java/br/edu/scanner/presentation/history/HistoryAdapter.java` | Badge `"Sem Lupas ANVISA"` condicionado a `hasDadosNutricionais() && isAvaliacaoAnvisaCompleta()` | **Média (P1)** |
| `app/src/test/java/br/edu/scanner/**/*Test.java` | Cobertura unitária para `*_serving`, `sodium_unit`, tabelas parciais, filtro de irmãos, casca vazia e parser OCR | **Média (P1)** |

---

## 🧠 5. Registro de Decisões Técnicas e Arquiteturais (ADR)

### ADR-01 — Normalização Proporcional de Porções (`*_serving` -> base 100g/100ml)
* **Problema:** Produtos cadastrados no Open Food Facts apenas com dados por porção (ex.: `sugars_serving`, `sodium_serving`) chegavam com todos os getters `*_100g()` retornando `null`, derrubando falsamente a tabela para pendente ou zerada.
* **Decisão:** `ProductDto` passou a deserializar `serving_quantity` e `serving_size`, expondo `getResolvedServingQuantity()` com extração via regex quando `serving_quantity` estiver ausente. Ao retornar o `NutrimentsDto` em `ProductDto.getNutriments()`, o tamanho da porção é injetado em um campo `transient Double servingQuantityGrams`, e `NutrimentsDto.scaleFromServing(valServing)` calcula `(valServing * 100.0) / servingQuantityGrams`.
* **Ordem de precedência adotada:** `*_100g` / campo direto $\rightarrow$ `*_serving` normalizado $\rightarrow$ `*_prepared_100g` / `*_prepared`.
* **Alternativa descartada:** Fazer o cálculo fora de `NutrimentsDto`, dentro de `ProductMapper`. Isso quebraria `hasAnyNutrient()`, `hasAnvisaCoreNutrients()` e `scoreProductCompleteness()` no repositório antes do mapeamento.

### ADR-02 — Desambiguação de `sodium_unit="mg"` vs. Produtos Hiper-Sódicos em Gramas
* **Problema:** O campo `sodium_100g` do Open Food Facts é padronizado em gramas, mas cadastros manuais frequentemente gravam miligramas diretamente (ex.: `76` ou `1.5` com `sodium_unit: "mg"`). Por outro lado, produtos hiper-sódicos reais (caldos, temperos, molho shoyu) podem ter `rawSodium >= 1.0` gramas legitimamente (ou seja, $\ge 1000\text{mg}$).
* **Decisão:** Em `ProductMapper.extractNutrientes`, `rawSodium > 10.0` continua sendo tratado como digitação direta em `mg`. Para valores intermediários (`1.0 <= rawSodium <= 10.0`) com `sodium_unit` igual a `"mg"`, o método auxiliar `isSodiumConsistentInGrams(rawSodium, salt100g)` compara a proximidade com `salt_100g / 2.5`: se o valor não for compatível com gramas frente ao sal informado, é preservado diretamente como `mg`.
* **Trade-off:** Caso um tempero muito salgado tenha sido cadastrado simultaneamente sem `salt_100g` e com `sodium_unit="mg"` errôneo, prioriza-se evitar multiplicar falsamente por 1000 um dado explícito em `mg`.

### ADR-03 — Busca de Irmãos em Cascata (`/api/v2/search` $\rightarrow$ `/cgi/search.pl`) e Filtro Semântico
* **Problema:** A busca legada apenas textual por `cgi/search.pl` retornava resultados com baixa precisão ou misturava variantes diferentes quando o produto tinha nome genérico.
* **Decisão:** Adicionar `OpenFoodFactsApi.searchProductsV2` (`/api/v2/search` filtrado por `categories_tags` e `brands_tags`). Em `ProductRepositoryImpl.trySmartSiblingFallback`, quando `brandsTags` e `categoriesTags` estiverem disponíveis no registro base, executa-se primeiro a consulta estruturada v2 (`executeV2SiblingSearch`), recorrendo a `/cgi/search.pl` (`executeLegacySiblingSearch`) se nenhum irmão compatível preencher a classificação completa. Ambos os caminhos compartilham `mergeCompatibleSiblings`.
* **Blindagem semântica (`isCompatibleSibling`):**
  1. Exige `hasValidName()` no candidato;
  2. Quando ambas as partes informam `brands`, exige interseção via `hasBrandOverlap`;
  3. Mantém a barreira de tokens críticos (`zero`, `diet`, `light`, `ultra`, sabores, etc.) para não cruzar versão diet/zero com açucarada;
  4. Exige ao menos um token significativo em comum (`hasSignificantNameOverlap` com exclusão de `STOPWORDS`).

### ADR-04 — Rejeição de "Casca Vazia" (`status: 1` sem Nome e sem Nutrientes)
* **Problema:** Códigos parcialmente indexados no Open Food Facts retornam HTTP 200 com `status: 1` e um `ProductDto` praticamente vazio, exibindo na tela *"Produto sem nome"* + *"Tabela nutricional não cadastrada"* em vez de acionar o fluxo de não encontrado.
* **Decisão:** Em `ProductRepositoryImpl.deliverSuccess`, registros sem nome válido (`!hasValidName()`), sem nutrientes (`!hasValidNutrients()`) e sem classificações (`!hasNutriScore() && !hasNovaGroup()`) disparam `callback.onNotFound(originalBarcode)` e não gravam no `MEMORY_CACHE`.

### ADR-05 — Completude da Tríade ANVISA e Retrocompatibilidade com Room JSON
* **Problema:** `Nutrientes` armazenava `0.0` tanto para nutriente ausente (`null`) quanto para nutriente zerado de verdade, fazendo tabelas parciais (com energia, mas sem açúcares, gordura saturada ou sódio) receberem selo verde *"saudável"*.
* **Decisão:** `Nutrientes` agora registra `acucaresInformados` (já existente) além de `gordurasSaturadasInformadas` e `sodioInformado` como `Boolean` encapsulado (boxed), expondo `isAvaliacaoAnvisaCompleta()`.
* **Retrocompatibilidade Room/Gson:** Entidades antigas persistidas no SQLite via Gson deserializam campos ausentes como `null`. Os getters `isGordurasSaturadasInformadas()` e `isSodioInformado()` fazem fallback seguro para `tabelaNutricionalPresente` quando o `Boolean` for `null`, preservando o histórico salvo sem exigir migração destrutiva de banco.

### ADR-06 — Coerência entre NOVA 4, Selos ANVISA (RDC 429/2020) e Auditoria OCR
* **Contexto regulatório:** Um produto **NOVA 4 (ultraprocessado)** **pode legitimamente não ter nenhum selo frontal ANVISA**. Exemplos comuns incluem refrigerantes/energéticos zero açúcar (adoçados com edulcorantes), molhos ou salgadinhos com aditivos industriais cujos teores ficam abaixo dos limites quantitativos por 100g/100ml ($\ge 15\text{g}$/$\ge 7,5\text{g}$ açúcar adicionado, $\ge 6\text{g}$/$\ge 3\text{g}$ gordura saturada ou $\ge 600\text{mg}$/$\ge 300\text{mg}$ sódio). O defeito percebido era dupla falha: (a) falsos negativos por tabelas parciais tratadas como zero, e (b) contradição textual na UI afirmando *"Alto em açúcares, gorduras..."* no card NOVA enquanto o card ANVISA exibia selo verde *"saudável"*.
* **Decisão:**
  * `ProductDetailActivity` distingue quatro estados quando não há alertas ANVISA: (1) tabela ausente (neutro), (2) tabela incompleta (`!isAvaliacaoAnvisaCompleta()`, alerta âmbar), (3) tríade ANVISA completa com `NOVA 4` (aviso âmbar informando ausência de excessos quantitativos ANVISA porém presença de ultraprocessamento/aditivos), e (4) tríade completa sem alertas e fora do NOVA 4 (verde saudável). O texto do caso `"4"` em `setupNovaClassification` foi ajustado para focar em processamento industrial, aditivos e adoçantes.
  * `HistoryAdapter` só exibe o selo verde `"Sem Lupas ANVISA"` quando `produto.hasDadosNutricionais() && produto.getNutrientes().isAvaliacaoAnvisaCompleta()`.
  * O card clicável `cardOcrScanPrompt` na `ProductDetailActivity` foi reativado sempre que `!hasData || !nut.isAvaliacaoAnvisaCompleta()`, persistindo o resultado do `OcrScanActivity` tanto no Cache L1 (`ProductRepositoryImpl.updateCache`) quanto no Room (`HistoryRepositoryImpl.saveScan`).
  * `NutritionOcrParser` remove colunas de percentual diário (`%`) e cabeçalhos `por 100g/ml` antes de extrair o valor numérico, trata linhas combinadas `kJ / kcal` via regex dedicado (`KCAL_NUMBER_PATTERN`) e infere gordura saturada `0` quando `fat == 0`.

### ADR-07 — Prevenção de Loops na Câmera, Filtro de Formatos e Timeout de Detecção
* **Problema:** Leituras de códigos inválidos ou não cadastrados (`onNotFound`/`onError`) não gravavam `lastScannedBarcode`, e `onNotFound` retomava a câmera após 2,5s causando loop infinito de requisições e vibrações se o produto continuasse enquadrado. Além disso, `FORMAT_QR_CODE` e `FORMAT_CODE_128` geravam falsos disparos em rótulos com QR Codes de marketing, e apontar para objetos sem código não dava retorno após espera prolongada.
* **Decisão:**
  * `BarcodeAnalyzer` restringe o detector do ML Kit a `FORMAT_EAN_13`, `FORMAT_EAN_8`, `FORMAT_UPC_A` e `FORMAT_UPC_E`.
  * `ScanActivity` registra `lastScannedBarcode` e `lastScannedTimestamp` também em `onNotFound` e `onError`; em `onNotFound`, cancela animações residuais do overlay de sucesso (evitando sobrescrita por `withEndAction`) e mantém o analisador pausado com mensagem clara até o usuário tocar em `ESCANEAR CÓDIGO` (toque manual zera o cooldown para permitir nova tentativa intencional).
  * Um `Handler` dedicado controla timeout de 10 segundos (`SCAN_DETECTION_TIMEOUT_MS`) ao aguardar enquadramento, cancelando callbacks em `onBarcodeDetected`, `onNotFound`, `onError`, `onPause` e `onDestroy` para evitar vazamentos.

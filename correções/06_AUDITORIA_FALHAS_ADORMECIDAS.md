# 🔍 Auditoria Completa de Falhas Adormecidas — Livro de Suposições (Assumptions Ledger)

**Projeto:** NutriScan (`br.edu.scanner`)  
**Metodologia:** *Explicit Assumptions & Boundary Audit*  
**Status:** Auditado / Documentado / Aguardando implementação após aprovação

---

## 📌 Contexto da Auditoria

Falhas adormecidas (*dormant/latent bugs*) são suposições implícitas feitas no código que funcionam sob certas condições controladas ou com produtos padrão, mas quebram silenciosamente quando expostas à variabilidade do mundo real (catálogo aberto do Open Food Facts, latas importadas, duplas unidades de medida e dados preenchidos colaborativamente).

Abaixo está o mapeamento detalhado das **10 falhas latentes** identificadas na arquitetura de consulta, enriquecimento e exibição do NutriScan:

---

## 📑 Tabela Consolidada de Suposições e Riscos

| ID | Suposição Implícita no Código | Realidade dos Fatos (Falsificação) | Impacto no Usuário | Severidade |
| :---: | :--- | :--- | :--- | :---: |
| **#1** | *`hasNutriScore() \|\| hasNovaGroup()` basta para o produto ser considerado completo.* | A API frequentemente preenche `NOVA = 4` automaticamente, deixando `Nutri-Score = unknown`. O `\|\|` aborta a busca prematuramente. | Produto fica sem Nutri-Score para sempre. | **Alta (P0)** |
| **#2** | *Alimentos saudáveis ou bebidas sempre declaram `saturated-fat_100g` explicitamente.* | Bebidas com gordura zero omitem `saturated-fat_100g` na API. `hasAnvisaCoreNutrients()` retorna `null`. | Registro descartado ou classificado como incompleto. | **Alta (P0)** |
| **#3** | *Se `energy_100g > 100`, o valor está em kJ; se for $\le 100$, está em kcal.* | Bebidas diet ou energéticos zero têm entre `5` e `20 kJ / 100ml`. Por ser $\le 100$, o app não converte e multiplica as calorias por 4.18x. | Bebida de 2 kcal é exibida com 8 kcal. | **Média (P1)** |
| **#4** | *Todo volume de líquido termina exatamente com `"ml"` ou `"l"` no final da string.* | Latas importadas ou compostas usam `"473 ml, 16 fl oz"`, `"16 oz"` ou `"355 ml can"`. `endsWith("ml")` retorna `false`. | Bebida tratada como sólido; tolerância de açúcar dobra para 15g; alertas ANVISA somem. | **Alta (P0)** |
| **#5** | *Apenas os nutrientes precisam ser herdados de uma variante irmã.* | `quantity`, `categoriesTags` e `nutrition_data_per` não eram copiados no `mergeFromSibling`. | Perda de contexto físico; classificação ANVISA falha. | **Alta (P0)** |
| **#6** | *O endpoint legado `cgi/search.pl` sempre responde com JSON válido.* | Sofre *rate limiting* severo e responde com página HTML 503 do Cloudflare/Nginx, quebrando o parser do Retrofit/Gson. | Busca em cascata falha silenciosamente. | **Alta (P0)** |
| **#7** | *Qualquer resposta entregue pelo repositório deve ser guardada no cache L1.* | Se a cascata falhar por rede/503, o produto degradado é salvo no `MEMORY_CACHE` e nunca mais é corrigido na sessão. | Usuário fica preso no dado incompleto. | **Alta (P0)** |
| **#8** | *Uma tabela nutricional válida precisa ter pelo menos um valor estritamente $> 0$.* | Águas minerais, chás zero e bebidas diet têm calorias, gorduras e açúcares legítimos iguais a `0.0`. | Exibe *"Tabela pendente"* e traços `--` para produtos perfeitamente cadastrados. | **Alta (P0)** |
| **#9** | *Qualquer irmão retornado na busca textual pertence ao mesmo sabor e fórmula.* | Busca por *"Monster Ultra Strawberry"* traz *"Monster Original"* (11g de açúcar). Sem filtro semântico, o app mescla açúcar na versão diet. | Risco grave de desinformação nutricional para diabéticos. | **Crítica (P0)** |
| **#10** | *Os campos numéricos de sódio na API sempre usam gramas com precisão decimal regular.* | Usuários cadastram `76` querendo dizer `76mg` (gerando `76.000mg`), ou robôs geram escalas em notação científica minúscula (`5.88E-8`). | Alertas de sódio disparam absurdamente ou viram zero espúrio. | **Média (P1)** |

---

## 🔬 Análise Aprofundada por Falha

### Falha Adormecida #1: Prematuridade no `isFullyClassified()`
* **Local:** `ProductDto.java` (Linha 183)
* **Código:** `return hasValidName() && hasAnvisaNutrients() && (hasNutriScore() || hasNovaGroup());`
* **Por que estava adormecida?** Em testes com alimentos simples (ex: biscoitos), ambos os campos estavam preenchidos. Em bebidas ultraprocessadas, o robô do OFF injeta `NOVA 4` mas não calcula o Nutri-Score se faltar um nutriente secundário no cadastro inicial.
* **Teste de Falsificação:** Chamar `isFullyClassified()` para um DTO com `novaGroup: "4"` e `nutriscoreGrade: "unknown"`. Retorna `true` indevidamente.
* **Mitigação:** Documentada em `02_CORRECAO_PRODUTO_DTO.md`.

---

### Falha Adormecida #2: Omissão de Gordura Saturada em Bebidas Zero Gordura
* **Local:** `NutrimentsDto.java` (Linha 90 e 129)
* **Código:** `boolean hasSatFat = getSaturatedFat100g() != null;`
* **Por que estava adormecida?** Quase todos os alimentos sólidos têm gordura saturada. Em bebidas (Monster, sucos, chás), o cadastro omite gordura saturada pois `gordura total = 0`.
* **Teste de Falsificação:** DTO com `fat_100g: 0.0` e `saturated-fat_100g: null`. `hasAnvisaCoreNutrients()` retorna `false`.
* **Mitigação:** Documentada em `01_CORRECAO_NUTRIMENTOS_DTO.md`.

---

### Falha Adormecida #3: Heurística Falha de Conversão kJ $\rightarrow$ kcal
* **Local:** `NutrimentsDto.java` (Linhas 71–74)
* **Código:** `return energy100g > 100 ? energy100g / 4.184 : energy100g;`
* **Por que estava adormecida?** Produtos hipercalóricos comuns (chocolates, salgadinhos) têm $> 100\text{ kJ}/100\text{g}$, passando no teste $> 100$. Bebidas de baixíssima caloria têm $< 50\text{ kJ}$, caindo no falso `else`.
* **Teste de Falsificação:** Bebida com `8 kJ / 100ml`. O código retorna `8.0 kcal` em vez de `1.91 kcal`.
* **Mitigação:** Documentada em `01_CORRECAO_NUTRIMENTOS_DTO.md`.

---

### Falha Adormecida #4: Detecção de Líquidos por Sufixo Estrito
* **Local:** `ProductMapper.java` (Linhas 129–133)
* **Código:** `if (q.endsWith("ml") || q.endsWith("l") || ...)`
* **Por que estava adormecida?** No Brasil, a maioria das embalagens tem apenas `"350ml"`. Em latas de 473ml (padrão de energéticos importados ou comercializados com rotulagem americana), a string cadastrada é `"473 ml, 16 fl oz"`. Como termina em `"oz"`, o método retorna `false`.
* **Consequência:** A ANVISA usa $15\text{g}$ como limite de sólidos. O Monster com $9\text{g}$ de açúcar não recebe nenhum alerta!
* **Mitigação:** Documentada em `03_CORRECAO_MAPPER_E_DETECCAO_LIQUIDOS.md`.

---

### Falha Adormecida #5: Perda de Metadados Físicos na Fusão de Irmãos
* **Local:** `ProductDto.java` (Linhas 189–216)
* **Código:** Não há cópia de `quantity`, `categoriesTags` ou `nutritionDataPer`.
* **Por que estava adormecida?** O desenvolvedor focou em copiar apenas os nutrientes numéricos. Ao esquecer a categoria e o volume, o produto base continuou sendo considerado sólido.
* **Mitigação:** Documentada em `02_CORRECAO_PRODUTO_DTO.md`.

---

### Falha Adormecida #6: Bloqueio 503 na Busca Textual Legada do OFF
* **Local:** `OpenFoodFactsApi.java` (Linha 32)
* **Código:** `@GET("cgi/search.pl")`
* **Por que estava adormecida?** Em testes esporádicos com poucos requests, a API responde. Sob tráfego moderado, o OFF rate-limita `cgi/search.pl` com HTTP 503 HTML.
* **Mitigação:** Documentada em `04_CORRECAO_REPOSITORIO_CASCATA_E_CACHE.md`.

---

### Falha Adormecida #7: Envenenamento do Cache em Memória com Respostas Parciais
* **Local:** `ProductRepositoryImpl.java` (Linhas 299–305)
* **Código:** `MEMORY_CACHE.put(currentBarcode, produto);` incondicionalmente no `deliverSuccess`.
* **Por que estava adormecida?** Supôs-se que qualquer entrega era válida. Se a cascata falhou por queda de conexão, o dado incompleto ficou congelado para sempre na sessão do usuário.
* **Mitigação:** Documentada em `04_CORRECAO_REPOSITORIO_CASCATA_E_CACHE.md`.

---

### Falha Adormecida #8: Contradição na UI entre Zero Legítimo e Falta de Dados
* **Local:** `ProductDetailActivity.java` (Linhas 535–563)
* **Código:** `hasValidNutrients()` retorna `false` se todos os nutrientes forem `<= 0`.
* **Por que estava adormecida?** A grande maioria dos alimentos possui calorias ou sódio $> 0$. Apenas produtos dietéticos estritos ou águas têm zeros em tudo.
* **Mitigação:** Documentada em `05_CORRECAO_UI_E_OCR_SYNC.md`.

---

### Falha Adormecida #9: Contaminação Cruzada Semântica de Variantes
* **Local:** `ProductRepositoryImpl.java` (Linhas 233–244)
* **Código:** Pega o primeiro irmão que for `isFullyClassified()`.
* **Por que estava adormecida?** Só ocorre em marcas com grandes linhas de produtos (Monster, Red Bull, Coca-Cola). Uma busca por texto amplo retorna tanto a versão com açúcar quanto a versão sem açúcar.
* **Mitigação:** Documentada em `04_CORRECAO_REPOSITORIO_CASCATA_E_CACHE.md`.

---

### Falha Adormecida #10: Anomalias de Escala de Sódio
* **Local:** `ProductMapper.java` (Linhas 74–79)
* **Código:** `sodioMg = dto.getSodium100g() * 1000.0;`
* **Por que estava adormecida?** Supôs-se que a API sempre tem números em gramas bem formatados. No cadastro comunitário, há registros com `76` (miligramas digitados como gramas) ou `5.88E-8`.
* **Mitigação:** Documentada em `03_CORRECAO_MAPPER_E_DETECCAO_LIQUIDOS.md`.

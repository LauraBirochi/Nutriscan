# 📄 Módulo 05 — Correção de UI, Diferenciação de Zero Legítimo e Sincronização OCR (`ProductDetailActivity.java`, `Nutrientes.java`)

**Arquivos Alvo:**
- `app/src/main/java/br/edu/scanner/model/Nutrientes.java`
- `app/src/main/java/br/edu/scanner/ProductDetailActivity.java`  
**Prioridade:** Média (P1)  
**Dependências:** `01_CORRECAO_NUTRIMENTOS_DTO.md` e `03_CORRECAO_MAPPER_E_DETECCAO_LIQUIDOS.md`  
**Status:** Planejado / Pronto para implementação

---

## 🎯 1. Problemas Identificados no Código Atual

1. **Produtos Zero Açúcar / Água exibem "Tabela nutricional pendente" (Linhas 535–563):**
   - Em `ProductDetailActivity.java`:
     ```java
     private boolean hasValidNutrients(Nutrientes nut) {
         return nut != null && (nut.getValorEnergeticoKcal() > 0
                 || nut.getAcucaresTotaisG() > 0
                 || nut.getGordurasTotaisG() > 0
                 || nut.getSodioMg() > 0);
     }
     ```
   - O método exige que pelo menos um nutriente seja estritamente **`> 0`**.
   - Em produtos como *Monster Ultra Strawberry Dreams* (lata rosa diet), água mineral, chá verde zero ou refrigerantes zero açúcar com sódio desprezível, o método retorna **`false`**.
   - **Consequência na UI:**
     - Exibe o card cinza/amarelo: *"Tabela nutricional pendente na base pública. Escaneie o rótulo para calcular os selos."*
     - Substitui todos os valores da tabela nutricional por traços: `-- kcal`, `-- g`, `-- mg`.
     - O usuário acredita que a consulta falhou, mesmo quando a API retornou o produto perfeitamente!
2. **Perda de Dados do OCR ao Reabrir ou Re-escanear o Produto:**
   - Quando o usuário usa a câmera com OCR para fotografar a tabela de um produto incompleto, a Activity atualiza as views na tela, mas **não sincroniza a nova tabela de volta no `MEMORY_CACHE`** do repositório.
   - Se o usuário voltar para a câmera de código de barras e escanear o mesmo produto, a tela reabre com os dados incompletos antigos da API.

---

## 💻 2. Especificação da Alteração

### A. Adição da Flag de Existência de Tabela em `Nutrientes.java`
**Adicionar campo e métodos:**
```java
private final boolean tabelaNutricionalPresente;

// No construtor completo:
public Nutrientes(
        double valorEnergeticoKcal,
        double acucaresTotaisG,
        double acucaresAdicionadosG,
        double gordurasTotaisG,
        double gordurasSaturadasG,
        double sodioMg,
        double proteinasG,
        double fibrasG,
        boolean tabelaNutricionalPresente
) {
    // ... atribuições ...
    this.tabelaNutricionalPresente = tabelaNutricionalPresente;
}

public boolean isTabelaNutricionalPresente() {
    return tabelaNutricionalPresente;
}
```
*No construtor legado sem a flag booleana, definir `tabelaNutricionalPresente = true` por padrão quando chamado com valores.*

### B. Em `ProductMapper.extractNutrientes(NutrimentsDto dto)`
```java
boolean presente = dto != null && dto.hasAnyNutrient();
return new Nutrientes(
        kcal,
        acucaresTotais,
        acucaresAdicionados,
        gordurasTotais,
        gordurasSaturadas,
        sodioMg,
        proteinas,
        fibras,
        presente
);
```

### C. Ajuste de `hasValidNutrients` em `ProductDetailActivity.java`
**Antes (Linhas 535-540):**
```java
private boolean hasValidNutrients(Nutrientes nut) {
    return nut != null && (nut.getValorEnergeticoKcal() > 0
            || nut.getAcucaresTotaisG() > 0
            || nut.getGordurasTotaisG() > 0
            || nut.getSodioMg() > 0);
}
```

**Depois:**
```java
private boolean hasValidNutrients(Nutrientes nut) {
    if (nut == null) return false;
    // Se a tabela foi confirmada na base pública (ou via OCR), mesmo que todos os valores sejam 0 (ex: água, zero açúcar), é válida!
    if (nut.isTabelaNutricionalPresente()) {
        return true;
    }
    // Fallback de segurança para instâncias legadas
    return nut.getValorEnergeticoKcal() > 0
            || nut.getAcucaresTotaisG() > 0
            || nut.getGordurasTotaisG() > 0
            || nut.getSodioMg() > 0;
}
```

### D. Renderização Fidedigna de Zeros em `setupNutritionalValues`
**Depois:**
```java
private void setupNutritionalValues(Nutrientes nut) {
    boolean hasData = hasValidNutrients(nut);

    if (cardOcrScanPrompt != null) {
        cardOcrScanPrompt.setVisibility(hasData ? View.GONE : View.VISIBLE);
        if (!hasData) {
            cardOcrScanPrompt.setOnClickListener(v -> {
                Intent intent = new Intent(this, OcrScanActivity.class);
                ocrScanLauncher.launch(intent);
            });
        }
    }

    if (!hasData) {
        tvCaloriesValue.setText("--");
        tvSugarValue.setText("--");
        tvFatValue.setText("--");
        tvSodiumValue.setText("--");
        return;
    }

    tvCaloriesValue.setText(String.format(Locale.getDefault(), "%.0f kcal", nut.getValorEnergeticoKcal()));
    tvSugarValue.setText(String.format(Locale.getDefault(), "%.1fg", nut.getAcucaresTotaisG()));
    tvFatValue.setText(String.format(Locale.getDefault(), "%.1fg", nut.getGordurasTotaisG()));
    tvSodiumValue.setText(String.format(Locale.getDefault(), "%.0fmg", nut.getSodioMg()));
}
```

### E. Sincronização do OCR com o Cache L1 do Repositório
No launcher de retorno do OCR (`ProductDetailActivity.java`, ao redor da linha 105):
```java
if (result.getResultCode() == RESULT_OK && result.getData() != null) {
    Nutrientes ocrNutrientes = (Nutrientes) result.getData().getSerializableExtra("EXTRA_NUTRIENTES");
    if (ocrNutrientes != null && produto != null) {
        produto.setNutrientes(ocrNutrientes);
        produto.setAlertasAnvisa(ClassificacaoAnvisa.classificar(ocrNutrientes, produto.isEhLiquido()));
        
        // Atualiza no repositório para persistir na sessão
        br.edu.scanner.data.repository.ProductRepositoryImpl.getInstance().updateInCache(produto.getEan(), produto);
        
        // Re-renderiza a tela
        bindProdutoDetails();
    }
}
```

---

## 🧪 3. Plano de Testes

1. **Teste `zeroCaloriesProductRendersCorrectly`:**
   - Instanciar `Nutrientes` com zeros e `tabelaNutricionalPresente = true`.
   - `hasValidNutrients()` deve retornar `true`.
   - Card verde de conformidade deve ficar visível.
2. **Teste `missingNutritionalDataRendersPrompt`:**
   - Instanciar `Nutrientes` com `tabelaNutricionalPresente = false`.
   - Card do prompt OCR deve ficar visível e os valores devem ser `"--"`.

---

## ✅ 4. Critérios de Aceite
- [ ] Monster Ultra Strawberry Dreams exibe `0 kcal` / `0.0g açúcares` e o card verde de produto saudável.
- [ ] A mensagem *"Tabela nutricional pendente"* só aparece quando a API realmente não possuir dados nutricionais.
- [ ] Dados escaneados via OCR não são perdidos ao navegar de volta para a tela de detalhes.

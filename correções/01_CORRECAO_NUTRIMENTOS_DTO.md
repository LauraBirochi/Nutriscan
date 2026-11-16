# 📄 Módulo 01 — Correção de Inferência Nutricional e Mesclagem Granular (`NutrimentsDto.java`)

**Arquivo Alvo:** `app/src/main/java/br/edu/scanner/data/dto/NutrimentsDto.java`  
**Prioridade:** Alta (P0)  
**Status:** Planejado / Pronto para implementação

---

## 🎯 1. Problemas Identificados no Código Atual

1. **Rejeição indevida de bebidas sem gordura saturada (Linha 90-92 e 127-132):**
   - Na API Open Food Facts, bebidas como energéticos, chás, sucos e refrigerantes frequentemente cadastram `fat_100g: 0`, mas deixam `saturated-fat_100g` como `null` (porque não faz sentido cadastrar gordura saturada quando não há gordura total).
   - O método `hasAnvisaCoreNutrients()` exige `getSaturatedFat100g() != null`. Como retorna `null`, o app descarta a tabela nutricional ou falha na classificação da ANVISA, gerando a falsa impressão de que os dados sumiram.
2. **Conversão quebrada de kJ para kcal (Linha 71-74):**
   - O código faz: `return energy100g > 100 ? energy100g / 4.184 : energy100g;`.
   - Em bebidas diet/baixa caloria (ex: *Monster Ultra Strawberry Dreams* com `8 kJ / 100ml`), como $8 \le 100$, o método retorna `8 kcal` em vez de $\approx 1.9\text{ kcal}$, inflando o valor calórico em mais de 4 vezes!
3. **Ausência de suporte a Carboidratos (`carbohydrates_100g`):**
   - Se o produto tiver `carbohydrates_100g: 0`, mas `sugars_100g` for omitido, o açúcar adicionado e total é garantidamente zero, mas hoje o app não infere isso.
4. **Ausência de método de mesclagem granular:**
   - Atualmente, se um irmão tem calorias e açúcar, mas não tem sódio, e outro tem sódio, não há como mesclar nutriente a nutriente.
5. **Falsos positivos de tabelas com tudo zerado:**
   - Registros "fantasmas" onde o usuário salvou `0.0` em todos os campos sem conferir passam como completos, mascarando produtos que possuem variantes reais preenchidas.

---

## 💻 2. Especificação da Alteração

### Campos Adicionais a Declarar:
```java
@SerializedName("carbohydrates_100g")
private Double carbohydrates100g;

@SerializedName("carbohydrates")
private Double carbohydrates;

@SerializedName("energy-kj_100g")
private Double energyKj100g;

@SerializedName("energy-kj")
private Double energyKj;
```

### Métodos Corrigidos:

#### A. `getEnergyKcal100g()`
**Antes (Linhas 68-76):**
```java
public Double getEnergyKcal100g() {
    if (energyKcal100g != null) return energyKcal100g;
    if (energyKcal != null) return energyKcal;
    if (energy100g != null) {
        // Conversão aproximada se vier apenas em kJ (1 kcal ~ 4.184 kJ)
        return energy100g > 100 ? energy100g / 4.184 : energy100g;
    }
    return null;
}
```

**Depois:**
```java
public Double getEnergyKcal100g() {
    if (energyKcal100g != null) return energyKcal100g;
    if (energyKcal != null) return energyKcal;
    if (energyKj100g != null) return energyKj100g / 4.184;
    if (energyKj != null) return energyKj / 4.184;
    if (energy100g != null) {
        // Se energy_100g for muito baixo (< 50) e não houver indicação, ainda pode ser kJ se gordura/carboidratos forem 0
        // No OFF, 'energy_100g' é padronizado em kJ pela especificação.
        return energy100g / 4.184;
    }
    return null;
}
```

#### B. `getSaturatedFat100g()` com Inferência de Gordura Total Zero
**Antes (Linhas 90-92):**
```java
public Double getSaturatedFat100g() {
    return saturatedFat100g != null ? saturatedFat100g : saturatedFat;
}
```

**Depois:**
```java
public Double getSaturatedFat100g() {
    Double sat = saturatedFat100g != null ? saturatedFat100g : saturatedFat;
    if (sat != null) return sat;
    // Se gordura total é declarada e for 0.0g, gordura saturada é logicamente 0.0g
    Double totalFat = getFat100g();
    if (totalFat != null && totalFat <= 0.0001) {
        return 0.0;
    }
    return null;
}
```

#### C. `getSugars100g()` com Inferência de Carboidratos Zero
**Depois:**
```java
public Double getSugars100g() {
    Double s = sugars100g != null ? sugars100g : sugars;
    if (s != null) return s;
    Double carbo = carbohydrates100g != null ? carbohydrates100g : carbohydrates;
    if (carbo != null && carbo <= 0.0001) {
        return 0.0;
    }
    return null;
}
```

#### D. Novos Métodos: `mergeFrom(NutrimentsDto other)` e `hasMeaningfulNutrients()`
```java
/**
 * Mescla nutriente por nutriente a partir de outro DTO (irmão ou OCR).
 * Sobrescreve apenas campos que estiverem nulos ou corrompidos neste objeto.
 */
public void mergeFrom(NutrimentsDto other) {
    if (other == null) return;

    if (this.energyKcal100g == null && this.energyKcal == null) {
        this.energyKcal100g = other.getEnergyKcal100g();
    }
    if (this.sugars100g == null && this.sugars == null) {
        this.sugars100g = other.getSugars100g();
    }
    if (this.addedSugars100g == null && this.addedSugars == null) {
        this.addedSugars100g = other.getAddedSugars100g();
    }
    if (this.fat100g == null && this.fat == null) {
        this.fat100g = other.getFat100g();
    }
    if (this.saturatedFat100g == null && this.saturatedFat == null) {
        this.saturatedFat100g = other.getSaturatedFat100g();
    }
    if (this.carbohydrates100g == null && this.carbohydrates == null) {
        this.carbohydrates100g = other.carbohydrates100g != null ? other.carbohydrates100g : other.carbohydrates;
    }
    if (this.proteins100g == null && this.proteins == null) {
        this.proteins100g = other.getProteins100g();
    }
    if (this.fiber100g == null && this.fiber == null) {
        this.fiber100g = other.getFiber100g();
    }

    // Tratamento especial para sódio: se o atual for quase zero espúrio (< 0.0005) e o outro tiver dado real
    Double currentSodium = getSodium100g();
    Double otherSodium = other.getSodium100g();
    if (currentSodium == null) {
        this.sodium100g = otherSodium;
    } else if (currentSodium < 0.0005 && otherSodium != null && otherSodium >= 0.001) {
        this.sodium100g = otherSodium;
    }

    Double currentSalt = getSalt100g();
    Double otherSalt = other.getSalt100g();
    if (currentSalt == null) {
        this.salt100g = otherSalt;
    } else if (currentSalt < 0.0005 && otherSalt != null && otherSalt >= 0.001) {
        this.salt100g = otherSalt;
    }
}

/**
 * Retorna true se possui os nutrientes para ANVISA E não é um cadastro fantasma de zeros absolutos.
 */
public boolean hasMeaningfulAnvisaNutrients() {
    if (!hasAnvisaCoreNutrients()) return false;
    // Se possui calorias > 0 ou açúcares > 0 ou gordura > 0 ou sódio > 0.001, tem substância
    Double kcal = getEnergyKcal100g();
    Double sug = getSugars100g();
    Double fat = getFat100g();
    Double sod = getSodium100g();
    return (kcal != null && kcal > 0.1)
            || (sug != null && sug > 0.05)
            || (fat != null && fat > 0.05)
            || (sod != null && sod > 0.001);
}
```

---

## 🧪 3. Plano de Testes Unitários

Criar/expandir teste unitário em `app/src/test/java/br/edu/scanner/data/dto/NutrimentsDtoTest.java`:
1. **Teste `inferSaturatedFatWhenTotalFatZero`:** Criar DTO com `fat100g = 0.0` e `saturatedFat100g = null`. Verificar se `getSaturatedFat100g() == 0.0` e `hasAnvisaCoreNutrients() == true`.
2. **Teste `energyKjConversion`:** Criar DTO com `energy100g = 8.0` (kJ). Verificar se `getEnergyKcal100g() == 8.0 / 4.184` ($\approx 1.91\text{ kcal}$).
3. **Teste `mergeGranularNutriments`:** Criar DTO A com apenas açúcar e calorias; criar DTO B com sódio e gordura. Executar `A.mergeFrom(B)`. Verificar se A passa a ter os 4 nutrientes.
4. **Teste `rejectGhostAllZeroNutriments`:** DTO com todos os valores `0.0` deve retornar `false` em `hasMeaningfulAnvisaNutrients()`, forçando o repositório a continuar procurando um irmão real.

---

## ✅ 4. Critérios de Aceite
- [ ] O código compila sem warnings no módulo de dados.
- [ ] Nenhum produto com `fat = 0.0` falha em `hasAnvisaCoreNutrients()`.
- [ ] O cálculo de calorias de bebidas diet não é multiplicado indevidamente por 4x.
- [ ] Métodos são imunes a `NullPointerException`.

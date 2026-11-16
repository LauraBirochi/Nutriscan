# 🗄️ Módulo 07A — Schema do Banco de Dados, Entidades e Conversores (`data/local`)

**Projeto:** NutriScan (`br.edu.scanner`)  
**Pacote Alvo:** `br.edu.scanner.data.local`  
**Dependências:** `Produto.java`, `Nutrientes.java`, `Alerta.java`, `TipoAlerta.java`, `Gson`  
**Status:** Pronto para implementação

---

## 🎯 1. Objetivo deste Módulo

Definir a estrutura física do banco de dados SQLite (via **Room Database**), o mapeamento entre a entidade de domínio `Produto` e a tabela `historico_produtos`, e os conversores JSON (`TypeConverters`) para armazenar a tabela nutricional (`Nutrientes`) e a lista de alertas regulatórios (`List<Alerta>`) sem necessidade de criar múltiplas tabelas relacionais (mantendo leitura/escrita em $O(1)$).

---

## 📦 2. Configuração de Dependências no Gradle

Como o projeto utiliza **Java 11** e Version Catalog (`gradle/libs.versions.toml`), a adição do Room utiliza o `annotationProcessor` nativo do Java (sem necessidade de plugins Kotlin/KSP).

### 2.1. Arquivo: `gradle/libs.versions.toml`

**Onde alterar:** Adicionar a versão `room` na seção `[versions]` e as bibliotecas na seção `[libraries]`.

```toml
[versions]
# ... versões existentes ...
room = "2.6.1"

[libraries]
# ... bibliotecas existentes ...
room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
room-testing = { group = "androidx.room", name = "room-testing", version.ref = "room" }
```

### 2.2. Arquivo: `app/build.gradle.kts`

**Onde alterar:** Dentro do bloco `dependencies { ... }` (após a linha 58):

```kotlin
    // Persistência Local (Room Database - Histórico de 30 produtos)
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
    testImplementation(libs.room.testing)
```

---

## 🧱 3. Esquema da Tabela `historico_produtos`

A tabela armazena todos os atributos necessários para reconstruir integralmente um objeto `Produto` offline e exibi-lo tanto na listagem de histórico quanto na `ProductDetailActivity`.

| Coluna no SQLite | Atributo Java | Tipo | Restrições | Finalidade |
| :--- | :--- | :--- | :--- | :--- |
| `ean` | `ean` | `String` (`TEXT`) | `@PrimaryKey`, `@NonNull` | Chave única do produto. Impede duplicatas ao re-escanear. |
| `nome` | `nome` | `String` (`TEXT`) | `@NonNull` | Nome comercial exibido no card e nos detalhes. |
| `marca` | `marca` | `String` (`TEXT`) | `@NonNull` | Marca/Fabricante do produto. |
| `image_url` | `imageUrl` | `String` (`TEXT`) | `@Nullable` | URL da imagem (cacheada em disco pelo Glide). |
| `categoria` | `categoria` | `String` (`TEXT`) | `@NonNull` | Categoria textual do produto. |
| `nutri_score` | `nutriScore` | `String` (`TEXT`) | `@Nullable` | Letra `"A"` a `"E"` (ou `null` se não aplicável). |
| `nova_group` | `novaGroup` | `String` (`TEXT`) | `@Nullable` | Grupo `"1"` a `"4"` (ou `null`). |
| `liquido` | `liquido` | `boolean` (`INTEGER`) | `NOT NULL` | `true` (1) para bebidas; `false` (0) para sólidos. |
| `nutrientes_json` | `nutrientes` | `Nutrientes` (`TEXT`) | `@NonNull` | Objeto `Nutrientes` serializado em JSON via Gson. |
| `alertas_json` | `alertas` | `List<Alerta>` (`TEXT`) | `@NonNull` | Lista de lupas ANVISA serializada em JSON via Gson. |
| `timestamp_escaneado` | `timestampEscaneado` | `long` (`INTEGER`) | `INDEXED`, `NOT NULL` | Data/hora do último escaneamento (`System.currentTimeMillis()`). |

---

## 💻 4. Código Completo para Implementação

### 4.1. Conversores de Tipos Complexos (`HistoricoTypeConverters.java`)

**Criar arquivo:** `app/src/main/java/br/edu/scanner/data/local/HistoricoTypeConverters.java`

```java
package br.edu.scanner.data.local;

import androidx.room.TypeConverter;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.Collections;
import java.util.List;

import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;

/**
 * Conversores Room para serializar/desserializar objetos de domínio complexos
 * (Nutrientes e Lista de Alertas ANVISA) em colunas JSON de texto no SQLite.
 */
public final class HistoricoTypeConverters {

    private static final Gson GSON = new Gson();
    private static final Type ALERTA_LIST_TYPE = new TypeToken<List<Alerta>>() {}.getType();

    private HistoricoTypeConverters() {
        // Utilitário estático para o Room
    }

    @TypeConverter
    public static String fromNutrientes(Nutrientes nutrientes) {
        if (nutrientes == null) {
            return null;
        }
        return GSON.toJson(nutrientes);
    }

    @TypeConverter
    public static Nutrientes toNutrientes(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new Nutrientes(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
        }
        try {
            return GSON.fromJson(json, Nutrientes.class);
        } catch (Exception e) {
            return new Nutrientes(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
        }
    }

    @TypeConverter
    public static String fromAlertasList(List<Alerta> alertas) {
        if (alertas == null || alertas.isEmpty()) {
            return "[]";
        }
        return GSON.toJson(alertas, ALERTA_LIST_TYPE);
    }

    @TypeConverter
    public static List<Alerta> toAlertasList(String json) {
        if (json == null || json.trim().isEmpty()) {
            return Collections.emptyList();
        }
        try {
            List<Alerta> list = GSON.fromJson(json, ALERTA_LIST_TYPE);
            return list != null ? list : Collections.emptyList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
```

---

### 4.2. Entidade do Banco de Dados (`HistoricoProdutoEntity.java`)

**Criar arquivo:** `app/src/main/java/br/edu/scanner/data/local/HistoricoProdutoEntity.java`

```java
package br.edu.scanner.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.util.List;

import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;

/**
 * Entidade Room que representa um registro na tabela 'historico_produtos'.
 * Indexada de forma decrescente por 'timestamp_escaneado' para busca e expurgo rápidos dos 30 mais recentes.
 */
@Entity(
        tableName = "historico_produtos",
        indices = {@Index(value = {"timestamp_escaneado"})}
)
public class HistoricoProdutoEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "ean")
    private String ean;

    @NonNull
    @ColumnInfo(name = "nome")
    private String nome;

    @NonNull
    @ColumnInfo(name = "marca")
    private String marca;

    @Nullable
    @ColumnInfo(name = "image_url")
    private String imageUrl;

    @NonNull
    @ColumnInfo(name = "categoria")
    private String categoria;

    @Nullable
    @ColumnInfo(name = "nutri_score")
    private String nutriScore;

    @Nullable
    @ColumnInfo(name = "nova_group")
    private String novaGroup;

    @ColumnInfo(name = "liquido")
    private boolean liquido;

    @NonNull
    @ColumnInfo(name = "nutrientes_json")
    private Nutrientes nutrientes;

    @NonNull
    @ColumnInfo(name = "alertas_json")
    private List<Alerta> alertas;

    @ColumnInfo(name = "timestamp_escaneado")
    private long timestampEscaneado;

    // ─── Espaço Aberto para Futuros Metadados da Tela ─────────────────────────
    // [ESPAÇO ABERTO - CAMPOS DE UI FUTUROS]:
    // Caso a tela de Histórico ou de Validade adicione novos campos (ex: dataValidadeUsuario,
    // notaPessoal ou flag favorito), declare as colunas adicionais aqui:
    //
    // @Nullable
    // @ColumnInfo(name = "data_validade_millis")
    // private Long dataValidadeMillis;
    // ──────────────────────────────────────────────────────────────────────────

    public HistoricoProdutoEntity(
            @NonNull String ean,
            @NonNull String nome,
            @NonNull String marca,
            @Nullable String imageUrl,
            @NonNull String categoria,
            @Nullable String nutriScore,
            @Nullable String novaGroup,
            boolean liquido,
            @NonNull Nutrientes nutrientes,
            @NonNull List<Alerta> alertas,
            long timestampEscaneado
    ) {
        this.ean = ean;
        this.nome = nome;
        this.marca = marca;
        this.imageUrl = imageUrl;
        this.categoria = categoria;
        this.nutriScore = nutriScore;
        this.novaGroup = novaGroup;
        this.liquido = liquido;
        this.nutrientes = nutrientes;
        this.alertas = alertas;
        this.timestampEscaneado = timestampEscaneado;
    }

    /**
     * Fábrica estática para converter um objeto de domínio Produto em entidade persistível.
     */
    public static HistoricoProdutoEntity fromDomain(@NonNull Produto produto, long timestampMillis) {
        return new HistoricoProdutoEntity(
                produto.getEan(),
                produto.getNome(),
                produto.getMarca(),
                produto.getImageUrl(),
                produto.getCategoria(),
                produto.getNutriScore(),
                produto.getNovaGroup(),
                produto.isLiquido(),
                produto.getNutrientes() != null
                        ? produto.getNutrientes()
                        : new Nutrientes(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
                produto.getAlertas(),
                timestampMillis
        );
    }

    /**
     * Reconstrói a entidade pura de domínio Produto a partir do registro do banco.
     */
    public Produto toDomain() {
        return new Produto(
                this.ean,
                this.nome,
                this.marca,
                this.imageUrl,
                this.categoria,
                this.nutriScore,
                this.novaGroup,
                this.liquido,
                this.nutrientes,
                this.alertas
        );
    }

    @NonNull
    public String getEan() {
        return ean;
    }

    @NonNull
    public String getNome() {
        return nome;
    }

    @NonNull
    public String getMarca() {
        return marca;
    }

    @Nullable
    public String getImageUrl() {
        return imageUrl;
    }

    @NonNull
    public String getCategoria() {
        return categoria;
    }

    @Nullable
    public String getNutriScore() {
        return nutriScore;
    }

    @Nullable
    public String getNovaGroup() {
        return novaGroup;
    }

    public boolean isLiquido() {
        return liquido;
    }

    @NonNull
    public Nutrientes getNutrientes() {
        return nutrientes;
    }

    @NonNull
    public List<Alerta> getAlertas() {
        return alertas;
    }

    public long getTimestampEscaneado() {
        return timestampEscaneado;
    }
}
```

---

## ✅ 5. Critérios de Aceite deste Módulo

- [ ] Dependências do Room adicionadas em `libs.versions.toml` e `app/build.gradle.kts`.
- [ ] `HistoricoTypeConverters` converte `Nutrientes` e `List<Alerta>` de/para JSON sem perda de precisão ou `NullPointerException`.
- [ ] `HistoricoProdutoEntity.fromDomain(produto, now).toDomain()` produz um objeto `Produto` idêntico ao original, preservando `isLiquido()`, `getNutriScore()`, `getNovaGroup()`, `getNutrientes()` e `getAlertas()`.

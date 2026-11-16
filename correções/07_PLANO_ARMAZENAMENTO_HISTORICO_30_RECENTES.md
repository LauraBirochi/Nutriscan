# 🗄️ Módulo 07 — Planejamento de Armazenamento Local e Histórico dos 30 Mais Recentes

**Projeto:** NutriScan (`br.edu.scanner`)  
**Diretório:** `C:\Users\biroc\AndroidStudioProjects\Scanner\correções`  
**Regra Central de Negócio:** Retenção estrita e determinística dos **30 produtos mais recentes** escaneados.  
**Status:** Planejado e Modularizado em 4 Sub-módulos (`07A` a `07D`)

---

## 🗂️ Mapa dos Sub-Módulos de Implementação do Armazenamento

Para permitir a implementação passo a passo sem alucinações e **independente da conclusão da tela de UI**, este plano está dividido em 4 documentos técnicos executáveis:

| Sub-Módulo | Arquivo `.md` | Escopo | Pode implementar antes da tela? |
| :---: | :--- | :--- | :---: |
| **07A** | [`07A_ARMAZENAMENTO_SCHEMA_E_ENTIDADES.md`](./07A_ARMAZENAMENTO_SCHEMA_E_ENTIDADES.md) | Dependências Room no Gradle, `HistoricoTypeConverters.java` e `HistoricoProdutoEntity.java`. | ✅ **Sim (100%)** |
| **07B** | [`07B_ARMAZENAMENTO_DAO_E_MOTOR_DE_EVICCAO_30.md`](./07B_ARMAZENAMENTO_DAO_E_MOTOR_DE_EVICCAO_30.md) | `HistoricoDao.java` (transação atômica `LIMIT 30`), `ScannerDatabase.java` e `HistoryStorageManager.java`. | ✅ **Sim (100%)** |
| **07C** | [`07C_ARMAZENAMENTO_INTEGRACAO_REPOSITORIO_E_FLUXO.md`](./07C_ARMAZENAMENTO_INTEGRACAO_REPOSITORIO_E_FLUXO.md) | Hooks em `ScanActivity.java` (gravação + modo offline), `ProductDetailActivity.java` (sync OCR) e `SettingsActivity.java`. | ✅ **Sim (100%)** |
| **07D** | [`07D_ARMAZENAMENTO_CONTRATO_UI_E_ESPACOS_ABERTOS.md`](./07D_ARMAZENAMENTO_CONTRATO_UI_E_ESPACOS_ABERTOS.md) | Código de `HistoryAdapter.java`, `HistoryActivity.java` e `MainActivity.java` com **espaços abertos (`[PREENCHER_QUANDO_TELA_PRONTA]`)** para os IDs do XML. | ⏳ **Preencher quando a tela ficar pronta** |

---

## 📌 1. Visão Geral e Regras de Negócio

O aplicativo NutriScan atualmente possui apenas um cache volátil em memória (`LruCache` de 50 itens em `ProductRepositoryImpl`), que se perde ao fechar o app, e um botão de histórico em `MainActivity.java` que apenas exibe uma mensagem de Toast provisória.

O objetivo deste módulo é implementar a **persistência local permanente** dos produtos escaneados, obedecendo às seguintes regras de negócio estritas:

### 📜 Regras de Negócio Fundamentais
1. **Capacidade Máxima Estrita (Limite de 30):**
   - O armazenamento nunca pode conter mais do que **30 produtos**.
   - Ao registrar o **31º produto distinto**, o registro mais antigo da base (com menor `timestamp`) deve ser expurgado automaticamente e de forma atômica (política FIFO baseada em tempo).
2. **Deduplicação Inteligente (Upsert / Touch):**
   - Escanear novamente um produto que já está entre os 30 **não cria duplicata** e não consome uma nova vaga.
   - O registro existente deve ter seu `data_escaneamento` atualizado para o horário atual (`System.currentTimeMillis()`) e seus dados nutricionais atualizados, subindo imediatamente para a **1ª posição (topo da lista)**.
3. **Respeito à Privacidade do Usuário (`history_enabled`):**
   - A gravação deve consultar obrigatoriamente `PreferencesHelper.isHistoryEnabled(context)`.
   - Se o usuário desativou o histórico nas configurações (`SettingsActivity`), novas leituras não são salvas no banco persistente (embora continuem disponíveis no cache de sessão para uso imediato).
4. **Resiliência Offline (Cache L2):**
   - O histórico atua como Cache L2 da aplicação.
   - Se o usuário estiver sem internet e escanear ou abrir um produto que já esteja entre os 30 salvos, o app entrega os dados locais com $0\text{ms}$ de latência, sem disparar erro de rede.
5. **Atualização Pós-OCR:**
   - Se um produto incompleto foi salvo no histórico e o usuário complementou a tabela nutricional usando a câmera OCR (`OcrScanActivity`), o registro persistido deve ser atualizado com os novos nutrientes e alertas da ANVISA calculados.
6. **Gerenciamento do Usuário:**
   - A tela de histórico deve permitir:
     - Visualizar a lista ordenada do mais recente para o mais antigo.
     - Tocar em um item para abrir seus detalhes completos em `ProductDetailActivity`.
     - Excluir um item específico (swipe to delete ou botão de lixeira).
     - Botão "Limpar Histórico" para zerar todos os registros.

---

## 🏗️ 2. Arquitetura de Dados: Comparativo de Tecnologias

Avaliamos as três principais abordagens viáveis no ecossistema Android:

| Critério | Opção A: Room Database (Recomendada) | Opção B: SQLite Nativo (`SQLiteOpenHelper`) | Opção C: SharedPreferences + JSON / Gson |
| :--- | :---: | :---: | :---: |
| **Padrão da Indústria** | Padrão oficial Android Jetpack | Padrão legado Android | Não recomendado para entidades complexas |
| **Garantia de 30 Itens** | Transação atômica `@Transaction` ou Trigger SQLite | Transação SQL manual `BEGIN...COMMIT` | Manual em memória (risco de *race condition*) |
| **Performance de I/O** | Indexada e assíncrona (baixo overhead) | Indexada e assíncrona | Desserialização de array JSON inteiro a cada leitura |
| **Segurança contra Corrupção** | ACID / WAL (Write-Ahead Logging) | ACID | Alto risco se o app fechar durante gravação |
| **Dependências Externas** | Requer `androidx.room:room-runtime` | Zero dependências | Zero dependências |
| **Integração com Roadmap** | Já previsto no `backlog-e-roadmap.md` | Não | Não |

> [!IMPORTANT]  
> **Decisão Arquitetural:**  
> A **Opção A (Room Database)** é a solução tecnicamente recomendada para produção.  
> No entanto, para flexibilidade, detalhamos a arquitetura do **Room** como primária e fornecemos a especificação do **SQLite Nativo** caso se deseje evitar novas dependências de build no Gradle neste momento.

---

## 📐 3. Modelo de Dados e Esquema do Banco

### Tabela: `historico_produtos`

| Coluna | Tipo SQLite | Descrição |
| :--- | :--- | :--- |
| `ean` **(PK)** | `TEXT NOT NULL` | Código de barras único (EAN-13, EAN-8, UPC-A). |
| `nome` | `TEXT NOT NULL` | Nome comercial do produto. |
| `marca` | `TEXT` | Marca/fabricante do produto. |
| `imageUrl` | `TEXT` | URL da foto do rótulo/produto no CDN do Open Food Facts. |
| `categoria` | `TEXT` | Categoria de alimentos. |
| `nutriScore` | `TEXT` | Letra do Nutri-Score (`A`, `B`, `C`, `D`, `E` ou `null`). |
| `novaGroup` | `TEXT` | Grupo NOVA (`1`, `2`, `3`, `4` ou `null`). |
| `ehLiquido` | `INTEGER NOT NULL` | `1` para líquido, `0` para sólido (essencial para regras ANVISA). |
| `nutrientesJson` | `TEXT NOT NULL` | JSON serializado da entidade `Nutrientes` (kcal, açúcares, sódio, etc.). |
| `alertasJson` | `TEXT` | JSON serializado da `List<Alerta>` gerada pela ANVISA. |
| `dataEscaneamento` | `INTEGER NOT NULL` | Timestamp em milissegundos (`System.currentTimeMillis()`). **Indexado!** |

### Criação do Índice de Performance:
```sql
CREATE INDEX IF NOT EXISTS idx_historico_data ON historico_produtos (dataEscaneamento DESC);
```

---

## ⚙️ 4. Estratégia de Evicção Estrita (Manter Exatamente $\le 30$ Itens)

Para garantir que a base **nunca ultrapasse 30 registros**, a exclusão do 31º item deve ser garantida no nível do banco de dados, imune a falhas de processo ou interrupções.

### Query Atômica de Expurgar Excedentes:
```sql
DELETE FROM historico_produtos 
WHERE ean NOT IN (
    SELECT ean FROM historico_produtos 
    ORDER BY dataEscaneamento DESC 
    LIMIT 30
);
```

### Fluxo Atômico de Upsert (Room DAO):
```java
@Dao
public interface HistoricoDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertOrUpdate(HistoricoProdutoEntity produto);

    @Query("DELETE FROM historico_produtos WHERE ean NOT IN (" +
           "SELECT ean FROM historico_produtos ORDER BY dataEscaneamento DESC LIMIT 30)")
    void pruneOldRecords();

    /**
     * Operação atômica que insere/atualiza e garante a retenção máxima de 30 registros.
     */
    @Transaction
    default void salvarEExpurgar(HistoricoProdutoEntity produto) {
        insertOrUpdate(produto);
        pruneOldRecords();
    }

    @Query("SELECT * FROM historico_produtos ORDER BY dataEscaneamento DESC LIMIT 30")
    List<HistoricoProdutoEntity> getRecentes();

    @Query("SELECT * FROM historico_produtos WHERE ean = :ean LIMIT 1")
    HistoricoProdutoEntity findByEan(String ean);

    @Query("DELETE FROM historico_produtos WHERE ean = :ean")
    void deleteByEan(String ean);

    @Query("DELETE FROM historico_produtos")
    void clearAll();

    @Query("SELECT COUNT(*) FROM historico_produtos")
    int count();
}
```

---

## 🔄 5. Ciclo de Vida e Integração com a Aplicação

```mermaid
sequenceDiagram
    autonumber
    actor Usuario
    participant Scan as ScanActivity / ProductDetail
    participant Prefs as PreferencesHelper
    participant Repo as ProductRepository
    participant DB as HistoricoDatabase (Room)

    Usuario->>Scan: Escaneia Código de Barras
    Scan->>Repo: getProductByBarcode(ean)
    Repo-->>Scan: Retorna Produto de Sucesso
    Scan->>Prefs: isHistoryEnabled(context)
    alt Histórico Ativado (true)
        Scan->>DB: salvarEExpurgar(produto, timestamp = NOW)
        Note over DB: 1. Upsert na tabela<br/>2. Prune: Deleta registros fora do top 30
        DB-->>Scan: Concluído (banco tem <= 30 itens)
    else Histórico Desativado (false)
        Note over Scan: Ignora gravação persistente.<br/>Mantém apenas no cache em memória.
    end
```

### 5.1. Onde Disparar a Gravação:
1. **Em `ProductDetailActivity.java`:**
   - No método `bindProdutoDetails()`, após confirmar que o objeto `Produto` possui dados válidos e que `PreferencesHelper.isHistoryEnabled(this)` é verdadeiro.
   - Ao receber o resultado do escaneamento OCR (`ocrScanLauncher`), salvar novamente para persistir os novos nutrientes no registro histórico.
2. **Como Fallback Offline no `ProductRepositoryImpl.java`:**
   - Quando o `NetworkHelper.isNetworkAvailable(context)` for falso ou a chamada do Open Food Facts falhar por `UnknownHostException` / `Timeout`:
     - Consultar `HistoricoDao.findByEan(barcode)`.
     - Se encontrado, converter `HistoricoProdutoEntity` para `Produto` e chamar `callback.onSuccess(produto)`.

---

## 📱 6. Planejamento da Interface do Usuário (UI do Histórico)

### Componentes a Criar:
1. **`HistoryActivity.java` & `activity_history.xml`:**
   - TopAppBar com título *"Histórico Recente"*, contador `(X de 30)` e botão no menu para *"Limpar tudo"*.
   - `RecyclerView` com layout vertical.
   - Layout de Estado Vazio (`layout_empty_history`): ilustração/ícone, texto *"Nenhum produto escaneado recentemente"* e botão *"Escanear agora"*.
2. **`HistoryAdapter.java` & `item_history_product.xml`:**
   - Card com cantos arredondados contendo:
     - Imagem do produto (`ImageView` via Glide).
     - Nome e Marca do produto.
     - Data/Hora relativa formatada (ex: *"Hoje às 14:32"*, *"Ontem"*, *"18 de out"*).
     - Selos da ANVISA compactos (mini-badges pretas de Açúcar, Gordura, Sódio).
     - Badge colorida do Nutri-Score (`A`, `B`, `C`, `D`, `E`).
     - Botão de exclusão rápida ou suporte a *Swipe-to-delete* via `ItemTouchHelper`.
3. **Conexão em `MainActivity.java`:**
   - Substituir o Toast temporário da linha 63 por:
     ```java
     buttonHistory.setOnClickListener(v -> {
         Intent intent = new Intent(MainActivity.this, HistoryActivity.class);
         startActivity(intent);
     });
     ```

---

## 🧪 7. Plano de Testes Automatizados da Regra dos 30

Criar teste unitário / instrumentado em `app/src/test/java/br/edu/scanner/data/local/HistoricoDaoTest.java`:

### Casos de Teste Mandatórios:
1. **`testMax30CapacityStrictLimit()`:**
   - Inserir 35 produtos distintos sequencialmente com timestamps incrementais (`t1` a `t35`).
   - Executar `historicoDao.count()`.
   - **Assert:** O total de registros deve ser exatamente **30**.
   - **Assert:** Os produtos `1` a `5` (mais antigos) foram excluídos da base.
   - **Assert:** O produto `35` é o primeiro retornado em `getRecentes()`.
2. **`testReScanMovesItemToTopWithoutExceeding30()`:**
   - Inserir 30 produtos distintos.
   - Re-escanear o produto `5` com `timestamp` atualizado para agora.
   - Executar `historicoDao.count()`.
   - **Assert:** O total de registros permanece em **30** (nenhum item foi deletado).
   - **Assert:** O produto `5` agora é o primeiro retornado em `getRecentes()`.
3. **`testRespectHistoryDisabledPreference()`:**
   - Configurar `PreferencesHelper.setHistoryEnabled(context, false)`.
   - Simular escaneamento de um novo produto.
   - **Assert:** Nenhuma inserção é realizada no banco de dados.
4. **`testOfflineFallbackRetrieval()`:**
   - Salvar produto no banco.
   - Simular modo offline no repositório.
   - **Assert:** O produto é retornado com sucesso a partir da base local.

---

## 📋 8. Checklist de Implementação e Impacto

| Arquivo | Ação | Descrição |
| :--- | :---: | :--- |
| `gradle/libs.versions.toml` | Edição | Adicionar `room-runtime` e `room-compiler` (versão 2.6.1 ou superior). |
| `app/build.gradle.kts` | Edição | Adicionar dependências do Room e plugin de anotações. |
| `br.edu.scanner.data.local.entity.HistoricoProdutoEntity` | Criação | Entidade anotada com campos, índices e construtores. |
| `br.edu.scanner.data.local.converter.Converters` | Criação | Conversores de `Nutrientes` e `Alerta` para String JSON (via Gson). |
| `br.edu.scanner.data.local.dao.HistoricoDao` | Criação | Interface DAO com método transacional de poda estrita (`LIMIT 30`). |
| `br.edu.scanner.data.local.AppDatabase` | Criação | Instância singleton do Room Database. |
| `br.edu.scanner.HistoryActivity` | Criação | Activity de visualização e gerenciamento da lista dos 30 recentes. |
| `br.edu.scanner.adapter.HistoryAdapter` | Criação | Adapter do RecyclerView com badges ANVISA e Nutri-Score. |
| `br.edu.scanner.MainActivity` | Edição | Abrir `HistoryActivity` ao clicar em `buttonHistory`. |
| `br.edu.scanner.ProductDetailActivity` | Edição | Disparar inserção assíncrona no histórico após carregar dados. |

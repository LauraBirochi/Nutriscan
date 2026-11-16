# ⚙️ Módulo 07B — DAO, Transação de Evicção dos 30 Recentes e Gerenciador Assíncrono (`data/local`)

**Projeto:** NutriScan (`br.edu.scanner`)  
**Pacote Alvo:** `br.edu.scanner.data.local`  
**Dependências:** `07A_ARMAZENAMENTO_SCHEMA_E_ENTIDADES.md`  
**Status:** Pronto para implementação

---

## 🎯 1. Objetivo deste Módulo

Implementar o **motor da regra de negócio dos 30 mais recentes**:
1. Garantir atomicamente no banco SQLite que toda inserção ou atualização mantenha **no máximo 30 registros**.
2. Garantir que re-escanear um produto já existente nos 30 **não duplique o registro**, apenas atualize seu `timestamp_escaneado` e o mova para o **topo (#1)** da lista.
3. Fornecer o `HistoryStorageManager`, um gerenciador assíncrono (*thread-safe*) que executa todas as operações de disco fora da *Main Thread* e entrega os resultados prontos na *UI Thread*.

---

## 🧠 2. Funcionamento Matemático da Regra dos 30 Recentes

### Cenário 1: Novo Produto Escaneado (Banco tem 30 itens $\rightarrow$ Entra o 31º)
1. O produto `EAN_31` é inserido com `timestamp_escaneado = System.currentTimeMillis()`.
2. Na mesma transação SQLite (`@Transaction`), roda a query de poda:
   ```sql
   DELETE FROM historico_produtos
   WHERE ean NOT IN (
       SELECT ean FROM historico_produtos
       ORDER BY timestamp_escaneado DESC
       LIMIT 30
   )
   ```
3. A subquery seleciona os 30 EANs com maior `timestamp_escaneado`. O registro mais antigo (que ficou na 31ª posição) não está nesse conjunto e é **imediatamente removido**.
4. **Resultado pós-transação:** O banco continua com exatamente **30 registros**.

### Cenário 2: Produto Repetido Escaneado (Banco tem 30 itens $\rightarrow$ Re-escaneia o item da 28ª posição)
1. Como `ean` é `@PrimaryKey` e usamos `OnConflictStrategy.REPLACE`, o registro da 28ª posição é sobrescrito com os nutrientes mais recentes e `timestamp_escaneado = AGORA`.
2. O total de linhas na tabela continua sendo **30** (não subiu para 31).
3. A query de poda verifica o `LIMIT 30` e deleta **0 linhas**.
4. **Resultado pós-transação:** O produto re-escaneado passa a ser o **1º da lista** e nenhum outro produto foi expurgado.

---

## 💻 3. Código Completo para Implementação

### 3.1. Interface DAO (`HistoricoDao.java`)

**Criar arquivo:** `app/src/main/java/br/edu/scanner/data/local/HistoricoDao.java`

```java
package br.edu.scanner.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.List;

/**
 * Data Access Object (DAO) responsável pelas operações SQL na tabela 'historico_produtos'
 * e pela aplicação estrita do limite de 30 produtos mais recentes.
 */
@Dao
public abstract class HistoricoDao {

    /** Limite máximo estrito definido pela regra de negócio. */
    public static final int MAX_HISTORY_LIMIT = 30;

    /**
     * Insere um novo produto ou atualiza o existente caso o EAN já esteja salvo.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract void insertOrReplace(HistoricoProdutoEntity entity);

    /**
     * Remove todos os registros que ficarem fora dos N mais recentes ordenados por timestamp.
     */
    @Query("DELETE FROM historico_produtos WHERE ean NOT IN (" +
           "SELECT ean FROM historico_produtos ORDER BY timestamp_escaneado DESC LIMIT :maxLimit)")
    protected abstract void pruneExceedingRecords(int maxLimit);

    /**
     * Transação atômica: Salva/atualiza o produto no topo e expurga imediatamente
     * qualquer excedente além dos 30 mais recentes.
     */
    @Transaction
    public void upsertAndEnforceLimit30(HistoricoProdutoEntity entity) {
        insertOrReplace(entity);
        pruneExceedingRecords(MAX_HISTORY_LIMIT);
    }

    /**
     * Retorna a lista dos até 30 produtos mais recentes, do mais novo para o mais antigo.
     */
    @Query("SELECT * FROM historico_produtos ORDER BY timestamp_escaneado DESC LIMIT " + MAX_HISTORY_LIMIT)
    public abstract List<HistoricoProdutoEntity> getRecentProducts();

    /**
     * Busca um produto específico pelo código de barras (usado para Cache L2 Offline).
     */
    @Query("SELECT * FROM historico_produtos WHERE ean = :ean LIMIT 1")
    public abstract HistoricoProdutoEntity findByEan(String ean);

    /**
     * Remove um único produto do histórico pelo seu EAN.
     */
    @Query("DELETE FROM historico_produtos WHERE ean = :ean")
    public abstract void deleteByEan(String ean);

    /**
     * Limpa todo o histórico de produtos.
     */
    @Query("DELETE FROM historico_produtos")
    public abstract void clearAll();

    /**
     * Retorna a quantidade atual de produtos armazenados (sempre entre 0 e 30).
     */
    @Query("SELECT COUNT(*) FROM historico_produtos")
    public abstract int count();
}
```

---

### 3.2. Configuração do Banco Room (`ScannerDatabase.java`)

**Criar arquivo:** `app/src/main/java/br/edu/scanner/data/local/ScannerDatabase.java`

```java
package br.edu.scanner.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

/**
 * Instância Singleton do banco de dados local SQLite gerenciado pelo Room.
 */
@Database(
        entities = {HistoricoProdutoEntity.class},
        version = 1,
        exportSchema = false
)
@TypeConverters({HistoricoTypeConverters.class})
public abstract class ScannerDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "nutriscan_history.db";
    private static volatile ScannerDatabase instance;

    public abstract HistoricoDao historicoDao();

    public static ScannerDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (ScannerDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    ScannerDatabase.class,
                                    DATABASE_NAME
                            )
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return instance;
    }
}
```

---

### 3.3. Gerenciador Assíncrono do Histórico (`HistoryStorageManager.java`)

Como o Room bloqueia chamadas de banco na *Main Thread* (para evitar travamentos de tela / `ANR`), este gerenciador centraliza uma fila sequencial em background (`newSingleThreadExecutor`) que garante que as gravações e podas ocorram na ordem exata em que foram chamadas.

**Criar arquivo:** `app/src/main/java/br/edu/scanner/data/local/HistoryStorageManager.java`

```java
package br.edu.scanner.data.local;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import br.edu.scanner.PreferencesHelper;
import br.edu.scanner.model.Produto;

/**
 * Fachada assíncrona para gerenciamento do armazenamento dos 30 produtos mais recentes.
 * Garante:
 *  1. Respeito à preferência do usuário (PreferencesHelper.isHistoryEnabled).
 *  2. Execução sequencial em thread de I/O dedicada (evita Race Conditions na poda dos 30).
 *  3. Retorno de callbacks na Main Thread pronto para atualizar a futura tela de Histórico.
 */
public class HistoryStorageManager {

    private static final String TAG = "HistoryStorageManager";
    private static volatile HistoryStorageManager instance;

    private final Context appContext;
    private final HistoricoDao historicoDao;
    private final ExecutorService ioExecutor;
    private final Handler mainHandler;

    /**
     * Contrato de callback para entrega da lista de histórico para a futura Activity/Fragment.
     */
    public interface HistoryListCallback {
        void onHistoryLoaded(@NonNull List<HistoricoProdutoEntity> items);
    }

    /**
     * Contrato de callback para busca unitária (Cache L2 Offline).
     */
    public interface SingleProductCallback {
        void onResult(@Nullable Produto produto);
    }

    private HistoryStorageManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.historicoDao = ScannerDatabase.getInstance(appContext).historicoDao();
        // SingleThreadExecutor garante fila FIFO estrita nas transações de inserção + poda
        this.ioExecutor = Executors.newSingleThreadExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public static HistoryStorageManager getInstance(Context context) {
        if (instance == null) {
            synchronized (HistoryStorageManager.class) {
                if (instance == null) {
                    instance = new HistoryStorageManager(context);
                }
            }
        }
        return instance;
    }

    /**
     * Registra um produto escaneado no histórico local se a opção de histórico estiver ativa.
     * Mantém estritamente apenas os 30 mais recentes.
     */
    public void recordScannedProduct(@Nullable Produto produto) {
        if (produto == null || produto.getEan() == null || produto.getEan().trim().isEmpty()) {
            return;
        }

        // Regra de Negócio: Verifica se o usuário permitiu salvar histórico nas Configurações
        if (!PreferencesHelper.isHistoryEnabled(appContext)) {
            Log.d(TAG, "Histórico desativado pelo usuário. Ignorando gravação de: " + produto.getEan());
            return;
        }

        final long now = System.currentTimeMillis();
        ioExecutor.execute(() -> {
            try {
                HistoricoProdutoEntity entity = HistoricoProdutoEntity.fromDomain(produto, now);
                historicoDao.upsertAndEnforceLimit30(entity);
                Log.d(TAG, "Produto salvo no histórico (Top 30): [" + produto.getEan() + "] " + produto.getNome());
            } catch (Exception e) {
                Log.e(TAG, "Erro ao salvar produto no histórico local", e);
            }
        });
    }

    /**
     * Busca os até 30 produtos mais recentes para exibição na tela de Histórico.
     */
    public void loadRecentHistory(@NonNull HistoryListCallback callback) {
        ioExecutor.execute(() -> {
            List<HistoricoProdutoEntity> result;
            try {
                result = historicoDao.getRecentProducts();
            } catch (Exception e) {
                Log.e(TAG, "Erro ao carregar histórico de produtos", e);
                result = new ArrayList<>();
            }
            final List<HistoricoProdutoEntity> finalResult = result;
            mainHandler.post(() -> callback.onHistoryLoaded(finalResult));
        });
    }

    /**
     * Consulta um produto pelo EAN no banco local (usado como fallback offline).
     */
    public void findCachedProductByEan(@NonNull String ean, @NonNull SingleProductCallback callback) {
        ioExecutor.execute(() -> {
            Produto domainProduct = null;
            try {
                HistoricoProdutoEntity entity = historicoDao.findByEan(ean);
                if (entity != null) {
                    domainProduct = entity.toDomain();
                }
            } catch (Exception e) {
                Log.e(TAG, "Erro ao buscar EAN no histórico local: " + ean, e);
            }
            final Produto finalProduct = domainProduct;
            mainHandler.post(() -> callback.onResult(finalProduct));
        });
    }

    /**
     * Remove um produto específico do histórico e notifica ao concluir.
     */
    public void deleteProduct(@NonNull String ean, @Nullable Runnable onComplete) {
        ioExecutor.execute(() -> {
            try {
                historicoDao.deleteByEan(ean);
            } catch (Exception e) {
                Log.e(TAG, "Erro ao remover item do histórico: " + ean, e);
            }
            if (onComplete != null) {
                mainHandler.post(onComplete);
            }
        });
    }

    /**
     * Apaga todos os registros do histórico e notifica na Main Thread.
     */
    public void clearAllHistory(@Nullable Runnable onComplete) {
        ioExecutor.execute(() -> {
            try {
                historicoDao.clearAll();
            } catch (Exception e) {
                Log.e(TAG, "Erro ao limpar todo o histórico", e);
            }
            if (onComplete != null) {
                mainHandler.post(onComplete);
            }
        });
    }

    // ─── Espaço Aberto para Ações Futuras da Tela de Histórico ────────────────
    // [ESPAÇO ABERTO - FILTROS / BUSCA LOCAL NA TELA]:
    // Quando a tela de Histórico for implementada, caso ela possua barra de pesquisa
    // ou filtro por alerta (ex: "Mostrar apenas Alto em Açúcar"), adicionar métodos aqui.
    // ──────────────────────────────────────────────────────────────────────────
}
```

---

## ✅ 4. Critérios de Aceite deste Módulo

- [ ] `HistoricoDao.MAX_HISTORY_LIMIT` é igual a `30`.
- [ ] `upsertAndEnforceLimit30` é anotado com `@Transaction`, impedindo estados intermediários com mais de 30 itens.
- [ ] `HistoryStorageManager` usa `Executors.newSingleThreadExecutor()`, garantindo que duas gravações rápidas seguidas nunca sofram *race condition*.
- [ ] Quando `PreferencesHelper.isHistoryEnabled(context)` retorna `false`, `recordScannedProduct` aborta silenciosamente sem tocar no banco.

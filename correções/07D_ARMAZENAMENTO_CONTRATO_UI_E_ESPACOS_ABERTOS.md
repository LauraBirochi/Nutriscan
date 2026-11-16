# 🎨 Módulo 07D — Contrato de Integração com a Futura Tela de Histórico (Com Espaços Abertos)

**Projeto:** NutriScan (`br.edu.scanner`)  
**Arquivos Alvo (Quando a tela for concluída):**
- `app/src/main/java/br/edu/scanner/HistoryActivity.java`
- `app/src/main/java/br/edu/scanner/HistoryAdapter.java`
- `app/src/main/java/br/edu/scanner/MainActivity.java`
- `app/src/main/AndroidManifest.xml`  
**Dependências:** `07A`, `07B` e `07C`  
**Status:** Esqueleto de Integração Pronto — **Com espaços abertos para os IDs da tela**

---

## 🎯 1. Como Usar Este Documento

Os módulos **07A**, **07B** e **07C** implementam todo o banco de dados e a gravação automática dos 30 mais recentes em background — ou seja, **você pode implementá-los agora mesmo antes de criar o XML da tela de Histórico**.

Quando você finalizar o design/XML da tela de Histórico, basta seguir a tabela abaixo para preencher as lacunas marcadas com `/* [PREENCHER_QUANDO_TELA_PRONTA] */` no código já estruturado da `HistoryActivity` e do `HistoryAdapter`.

---

## 📝 2. Mapa de Espaços Abertos (Para Preencher Quando a Tela Estiver Pronta)

### 2.1. Recursos de Layout e IDs da `HistoryActivity`

| Papel do Componente na Tela | Placeholder no Código Abaixo | Preencher com o ID Real do seu XML |
| :--- | :--- | :--- |
| Layout XML da Tela de Histórico | `R.layout.[LAYOUT_TELA_HISTORICO]` | `R.layout._____________________` |
| Botão Voltar (Header) | `R.id.[ID_BOTAO_VOLTAR]` | `R.id._________________________` |
| Botão Limpar Todo o Histórico | `R.id.[ID_BOTAO_LIMPAR_TUDO]` | `R.id._________________________` |
| Texto Contador (ex: `"12 / 30 recentes"`) | `R.id.[ID_TEXTO_CONTADOR_30]` | `R.id._________________________` |
| Lista de Produtos (`RecyclerView`) | `R.id.[ID_RECYCLERVIEW_HISTORICO]` | `R.id._________________________` |
| Container de Tela Vazia (Empty State) | `R.id.[ID_LAYOUT_HISTORICO_VAZIO]` | `R.id._________________________` |

---

### 2.2. Recursos de Layout e IDs do Card de Item (`HistoryAdapter`)

| Papel do Componente no Card do Produto | Placeholder no Código Abaixo | Preencher com o ID Real do seu XML |
| :--- | :--- | :--- |
| Layout XML do Card de Item | `R.layout.[LAYOUT_ITEM_PRODUTO_HISTORICO]` | `R.layout._____________________` |
| Imagem do Produto (`ImageView`) | `R.id.[ID_ITEM_IMAGEM]` | `R.id._________________________` |
| Nome do Produto (`TextView`) | `R.id.[ID_ITEM_NOME]` | `R.id._________________________` |
| Marca do Produto (`TextView`) | `R.id.[ID_ITEM_MARCA]` | `R.id._________________________` |
| Data/Hora do Escaneamento (`TextView`) | `R.id.[ID_ITEM_DATA_HORA]` | `R.id._________________________` |
| Badge / Texto Nutri-Score (`TextView`) | `R.id.[ID_ITEM_NUTRISCORE]` | `R.id._________________________` |
| Resumo de Alertas ANVISA (`TextView` ou Container) | `R.id.[ID_ITEM_RESUMO_ANVISA]` | `R.id._________________________` |
| Botão Excluir Item Individual (`View`/`ImageView`) | `R.id.[ID_ITEM_BOTAO_EXCLUIR]` | `R.id._________________________` |

---

## 💻 3. Esqueleto Completo do Adapter (`HistoryAdapter.java`)

Toda a lógica de conversão de `HistoricoProdutoEntity` para `Produto`, carregamento de imagem com Glide, formatação de horário relativo e cliques já está pronta abaixo. Basta substituir os placeholders `[...]`.

**Criar arquivo (quando a tela estiver pronta):** `app/src/main/java/br/edu/scanner/HistoryAdapter.java`

```java
package br.edu.scanner;

import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import br.edu.scanner.data.local.HistoricoProdutoEntity;
import br.edu.scanner.model.Produto;

/**
 * Adapter para listar os até 30 produtos mais recentes escaneados pelo usuário.
 */
public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder> {

    public interface OnHistoryItemInteractionListener {
        /** Chamado quando o usuário toca no card para abrir a ProductDetailActivity. */
        void onItemClick(@NonNull Produto produto);

        /** Chamado quando o usuário solicita excluir um item específico do histórico. */
        void onDeleteClick(@NonNull HistoricoProdutoEntity item);
    }

    private final List<HistoricoProdutoEntity> items = new ArrayList<>();
    private final OnHistoryItemInteractionListener listener;

    public HistoryAdapter(@NonNull OnHistoryItemInteractionListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<HistoricoProdutoEntity> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HistoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // ─── [ESPAÇO ABERTO 1: LAYOUT DO ITEM] ───────────────────────────────
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout./* [LAYOUT_ITEM_PRODUTO_HISTORICO] */, parent, false);
        // ─────────────────────────────────────────────────────────────────────
        return new HistoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull HistoryViewHolder holder, int position) {
        HistoricoProdutoEntity entity = items.get(position);
        holder.bind(entity, listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class HistoryViewHolder extends RecyclerView.ViewHolder {

        private final ImageView ivProductImage;
        private final TextView tvProductName;
        private final TextView tvProductBrand;
        private final TextView tvScanTimestamp;
        private final TextView tvNutriScoreBadge;
        private final TextView tvAnvisaSummary;
        private final View btnDeleteItem;

        HistoryViewHolder(@NonNull View itemView) {
            super(itemView);
            // ─── [ESPAÇO ABERTO 2: BINDING DOS IDs DO CARD] ──────────────────
            ivProductImage    = itemView.findViewById(R.id./* [ID_ITEM_IMAGEM] */);
            tvProductName     = itemView.findViewById(R.id./* [ID_ITEM_NOME] */);
            tvProductBrand    = itemView.findViewById(R.id./* [ID_ITEM_MARCA] */);
            tvScanTimestamp   = itemView.findViewById(R.id./* [ID_ITEM_DATA_HORA] */);
            tvNutriScoreBadge = itemView.findViewById(R.id./* [ID_ITEM_NUTRISCORE] */);
            tvAnvisaSummary   = itemView.findViewById(R.id./* [ID_ITEM_RESUMO_ANVISA] */);
            btnDeleteItem     = itemView.findViewById(R.id./* [ID_ITEM_BOTAO_EXCLUIR] */);
            // ─────────────────────────────────────────────────────────────────
        }

        void bind(
                @NonNull HistoricoProdutoEntity entity,
                @NonNull OnHistoryItemInteractionListener listener
        ) {
            Produto produto = entity.toDomain();

            if (tvProductName != null) {
                tvProductName.setText(produto.getNome());
            }

            if (tvProductBrand != null) {
                String brand = !produto.getMarca().isEmpty() ? produto.getMarca() : produto.getCategoria();
                tvProductBrand.setText(!brand.isEmpty() ? brand : "EAN: " + produto.getEan());
            }

            if (tvScanTimestamp != null) {
                CharSequence relativeTime = DateUtils.getRelativeTimeSpanString(
                        entity.getTimestampEscaneado(),
                        System.currentTimeMillis(),
                        DateUtils.MINUTE_IN_MILLIS,
                        DateUtils.FORMAT_ABBREV_RELATIVE
                );
                tvScanTimestamp.setText(relativeTime);
            }

            if (tvNutriScoreBadge != null) {
                String score = produto.getNutriScore();
                if (score != null && !score.isEmpty()) {
                    tvNutriScoreBadge.setVisibility(View.VISIBLE);
                    tvNutriScoreBadge.setText(String.format(Locale.ROOT, "Nutri-Score %s", score));
                } else {
                    tvNutriScoreBadge.setVisibility(View.GONE);
                }
            }

            if (tvAnvisaSummary != null) {
                int alertCount = produto.getAlertas().size();
                if (alertCount == 0) {
                    tvAnvisaSummary.setText("Sem alertas ANVISA");
                } else if (alertCount == 1) {
                    tvAnvisaSummary.setText(produto.getAlertas().get(0).getTipo().getDescricao());
                } else {
                    tvAnvisaSummary.setText(String.format(Locale.getDefault(), "%d alertas ANVISA", alertCount));
                }
            }

            if (ivProductImage != null) {
                if (produto.getImageUrl() != null && !produto.getImageUrl().trim().isEmpty()) {
                    Glide.with(itemView.getContext())
                            .load(produto.getImageUrl())
                            .diskCacheStrategy(DiskCacheStrategy.ALL)
                            .centerCrop()
                            .into(ivProductImage);
                } else {
                    ivProductImage.setImageDrawable(null);
                }
            }

            // ─── [ESPAÇO ABERTO 3: CUSTOMIZAÇÕES VISUAIS EXTRAS DO CARD] ─────
            // Caso seu layout tenha ícones individuais para cada lupa ANVISA (Açúcar, Gordura, Sódio)
            // ou cores dinâmicas de card, adicione a lógica de visibilidade aqui.
            // ─────────────────────────────────────────────────────────────────

            // Clique no Card -> Abre a tela de detalhes completa (ProductDetailActivity)
            itemView.setOnClickListener(v -> listener.onItemClick(produto));

            // Clique em Excluir -> Remove apenas este item do banco de 30 recentes
            if (btnDeleteItem != null) {
                btnDeleteItem.setOnClickListener(v -> listener.onDeleteClick(entity));
            }
        }
    }
}
```

---

## 💻 4. Esqueleto Completo da Activity (`HistoryActivity.java`)

**Criar arquivo (quando a tela estiver pronta):** `app/src/main/java/br/edu/scanner/HistoryActivity.java`

```java
package br.edu.scanner;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.Locale;

import br.edu.scanner.data.local.HistoricoDao;
import br.edu.scanner.data.local.HistoricoProdutoEntity;
import br.edu.scanner.data.local.HistoryStorageManager;
import br.edu.scanner.model.Produto;

/**
 * Tela de Histórico que apresenta os até 30 produtos mais recentes escaneados.
 */
public class HistoryActivity extends BaseActivity {

    private View btnBack;
    private View btnClearAll;
    private TextView tvHistoryCounter;
    private RecyclerView rvHistory;
    private View layoutEmptyState;

    private HistoryAdapter adapter;
    private HistoryStorageManager storageManager;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        // ─── [ESPAÇO ABERTO 1: LAYOUT DA ACTIVITY] ───────────────────────────
        setContentView(R.layout./* [LAYOUT_TELA_HISTORICO] */);
        // ─────────────────────────────────────────────────────────────────────

        storageManager = HistoryStorageManager.getInstance(this);

        initViews();
        setupRecyclerView();
        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Recarrega a lista sempre que voltar da tela de detalhes (caso o OCR tenha atualizado algo)
        refreshHistoryList();
    }

    private void initViews() {
        // ─── [ESPAÇO ABERTO 2: BINDING DOS IDs DA TELA] ──────────────────────
        btnBack          = findViewById(R.id./* [ID_BOTAO_VOLTAR] */);
        btnClearAll      = findViewById(R.id./* [ID_BOTAO_LIMPAR_TUDO] */);
        tvHistoryCounter = findViewById(R.id./* [ID_TEXTO_CONTADOR_30] */);
        rvHistory        = findViewById(R.id./* [ID_RECYCLERVIEW_HISTORICO] */);
        layoutEmptyState = findViewById(R.id./* [ID_LAYOUT_HISTORICO_VAZIO] */);
        // ─────────────────────────────────────────────────────────────────────

        View mainView = findViewById(R.id.main);
        if (mainView != null) {
            int initialLeft = mainView.getPaddingLeft();
            int initialTop = mainView.getPaddingTop();
            int initialRight = mainView.getPaddingRight();
            int initialBottom = mainView.getPaddingBottom();

            ViewCompat.setOnApplyWindowInsetsListener(mainView, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(
                        initialLeft + bars.left,
                        initialTop + bars.top,
                        initialRight + bars.right,
                        initialBottom + bars.bottom
                );
                return insets;
            });
        }
    }

    private void setupRecyclerView() {
        adapter = new HistoryAdapter(new HistoryAdapter.OnHistoryItemInteractionListener() {
            @Override
            public void onItemClick(@NonNull Produto produto) {
                Intent intent = ProductDetailActivity.newIntent(HistoryActivity.this, produto);
                startActivity(intent);
            }

            @Override
            public void onDeleteClick(@NonNull HistoricoProdutoEntity item) {
                storageManager.deleteProduct(item.getEan(), () -> {
                    Toast.makeText(HistoryActivity.this, "Item removido do histórico.", Toast.LENGTH_SHORT).show();
                    refreshHistoryList();
                });
            }
        });

        if (rvHistory != null) {
            rvHistory.setLayoutManager(new LinearLayoutManager(this));
            rvHistory.setAdapter(adapter);
        }
    }

    private void setupListeners() {
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        if (btnClearAll != null) {
            btnClearAll.setOnClickListener(v -> {
                storageManager.clearAllHistory(() -> {
                    Toast.makeText(this, "Histórico limpo com sucesso.", Toast.LENGTH_SHORT).show();
                    refreshHistoryList();
                });
            });
        }
    }

    private void refreshHistoryList() {
        storageManager.loadRecentHistory(items -> {
            if (isFinishing() || isDestroyed()) return;
            renderHistoryState(items);
        });
    }

    private void renderHistoryState(@NonNull List<HistoricoProdutoEntity> items) {
        boolean isEmpty = items.isEmpty();

        if (rvHistory != null) {
            rvHistory.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        }
        if (layoutEmptyState != null) {
            layoutEmptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        }
        if (btnClearAll != null) {
            btnClearAll.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        }
        if (tvHistoryCounter != null) {
            tvHistoryCounter.setText(String.format(
                    Locale.getDefault(),
                    "%d / %d recentes",
                    items.size(),
                    HistoricoDao.MAX_HISTORY_LIMIT
            ));
        }

        adapter.submitList(items);

        // ─── [ESPAÇO ABERTO 3: COMPORTAMENTOS ADICIONAIS DA TELA] ────────────
        // Caso a tela tenha animações de transição, filtros por categoria ou
        // aviso quando o histórico estiver desativado nas configurações:
        // if (!PreferencesHelper.isHistoryEnabled(this)) { ... }
        // ─────────────────────────────────────────────────────────────────────
    }
}
```

---

## 🔌 5. Conexão Final no `MainActivity.java` e `AndroidManifest.xml`

### 5.1. Arquivo: `app/src/main/java/br/edu/scanner/MainActivity.java` (Linhas 61–65)

**Antes:**
```java
        // Ação do Botão HISTÓRICO
        if (buttonHistory != null) {
            buttonHistory.setOnClickListener(v ->
                    Toast.makeText(this, getString(R.string.history_opening), Toast.LENGTH_SHORT).show());
        }
```

**Depois (Quando a `HistoryActivity` estiver criada):**
```java
        // Ação do Botão HISTÓRICO -> Abre a tela dos 30 produtos mais recentes
        if (buttonHistory != null) {
            buttonHistory.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, HistoryActivity.class);
                startActivity(intent);
            });
        }
```

### 5.2. Arquivo: `app/src/main/AndroidManifest.xml`

Registrar a nova Activity dentro da tag `<application>`:
```xml
        <activity
            android:name=".HistoryActivity"
            android:exported="false" />
```

---

## 🧪 6. Teste Automatizado da Regra dos 30 (Independente da Tela)

Você pode validar todo o funcionamento do banco de dados **antes mesmo de criar a tela** com este teste em `app/src/androidTest/java/br/edu/scanner/HistoricoDaoTest.java`:

```java
package br.edu.scanner;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;
import java.util.List;

import br.edu.scanner.data.local.HistoricoDao;
import br.edu.scanner.data.local.HistoricoProdutoEntity;
import br.edu.scanner.data.local.ScannerDatabase;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

@RunWith(AndroidJUnit4.class)
public class HistoricoDaoTest {

    private ScannerDatabase database;
    private HistoricoDao dao;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, ScannerDatabase.class)
                .allowMainThreadQueries()
                .build();
        dao = database.historicoDao();
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void deveArmazenarApenasOs30MaisRecentesEExpurgarMaisAntigos() {
        // Insere 35 produtos diferentes em ordem cronológica (1000ms, 2000ms, ..., 35000ms)
        for (int i = 1; i <= 35; i++) {
            String ean = String.format("78900000000%02d", i);
            Produto p = new Produto(
                    ean,
                    "Produto " + i,
                    "Marca Teste",
                    null,
                    "Bebidas",
                    "C",
                    "4",
                    true,
                    new Nutrientes(40, 10, 10, 0, 0, 20, 0, 0),
                    Collections.emptyList()
            );
            dao.upsertAndEnforceLimit30(HistoricoProdutoEntity.fromDomain(p, i * 1000L));
        }

        // Regra 1: O banco NUNCA pode passar de 30 registros
        assertEquals(30, dao.count());

        // Regra 2: O mais recente no topo deve ser o Produto 35
        List<HistoricoProdutoEntity> recentes = dao.getRecentProducts();
        assertEquals("7890000000035", recentes.get(0).getEan());
        assertEquals("7890000000006", recentes.get(29).getEan());

        // Regra 3: Os 5 mais antigos (1 a 5) foram expurgados automaticamente
        assertNull(dao.findByEan("7890000000001"));
        assertNull(dao.findByEan("7890000000005"));
        assertNotNull(dao.findByEan("7890000000006"));
    }

    @Test
    public void reescanearProdutoExistenteDeveMoverParaOTopoSemExceder30() {
        for (int i = 1; i <= 30; i++) {
            String ean = String.format("78900000000%02d", i);
            Produto p = new Produto(
                    ean, "Produto " + i, "Marca", null, "Cat", "B", "3", false,
                    new Nutrientes(10, 1, 1, 0, 0, 5, 1, 1), Collections.emptyList()
            );
            dao.upsertAndEnforceLimit30(HistoricoProdutoEntity.fromDomain(p, i * 1000L));
        }

        // Re-escaneia o Produto 01 (que era o mais antigo, em 30º lugar) com timestamp novo (99000L)
        Produto p1Atualizado = new Produto(
                "7890000000001", "Produto 1 Atualizado", "Marca", null, "Cat", "A", "1", false,
                new Nutrientes(10, 1, 1, 0, 0, 5, 1, 1), Collections.emptyList()
        );
        dao.upsertAndEnforceLimit30(HistoricoProdutoEntity.fromDomain(p1Atualizado, 99000L));

        // Continua com 30 itens (ninguém foi excluído) e o Produto 01 agora está no topo (#0)
        assertEquals(30, dao.count());
        List<HistoricoProdutoEntity> recentes = dao.getRecentProducts();
        assertEquals("7890000000001", recentes.get(0).getEan());
        assertEquals("Produto 1 Atualizado", recentes.get(0).getNome());
    }
}
```

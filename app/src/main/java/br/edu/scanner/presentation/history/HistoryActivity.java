package br.edu.scanner.presentation.history;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import androidx.lifecycle.ViewModelProvider;

import br.edu.scanner.BaseActivity;
import br.edu.scanner.ProductDetailActivity;
import br.edu.scanner.R;
import br.edu.scanner.ScanActivity;
import br.edu.scanner.model.Produto;
import br.edu.scanner.presentation.viewmodel.AppViewModelFactory;

/**
 * Activity para exibição e gerenciamento dos até 30 produtos escaneados mais recentemente.
 */
public class HistoryActivity extends BaseActivity implements HistoryAdapter.OnProductClickListener {

    private ImageView buttonBack;
    private ImageView buttonClearHistory;
    private TextView tvHeaderTitle;
    private RecyclerView rvHistoryProducts;
    private LinearLayout layoutEmptyHistory;
    private MaterialButton btnEmptyScan;

    private HistoryAdapter adapter;
    private HistoryViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_historico_products);

        initViews();
        applySystemBarsPadding(findViewById(R.id.main), true);
        setupRecyclerView();
        setupListeners();

        viewModel = new ViewModelProvider(this, AppViewModelFactory.getInstance(this))
                .get(HistoryViewModel.class);
        observeHistory();
    }

    private void initViews() {
        buttonBack = findViewById(R.id.buttonBack);
        buttonClearHistory = findViewById(R.id.buttonClearHistory);
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle);
        rvHistoryProducts = findViewById(R.id.rvHistoryProducts);
        layoutEmptyHistory = findViewById(R.id.layoutEmptyHistory);
        btnEmptyScan = findViewById(R.id.btnEmptyScan);
    }

    private void setupRecyclerView() {
        adapter = new HistoryAdapter(this);
        rvHistoryProducts.setLayoutManager(new LinearLayoutManager(this));
        rvHistoryProducts.setAdapter(adapter);
    }

    private void setupListeners() {
        if (buttonBack != null) {
            buttonBack.setOnClickListener(v -> finish());
        }

        if (btnEmptyScan != null) {
            btnEmptyScan.setOnClickListener(v -> {
                Intent intent = new Intent(HistoryActivity.this, ScanActivity.class);
                startActivity(intent);
                finish();
            });
        }

        if (buttonClearHistory != null) {
            buttonClearHistory.setOnClickListener(v -> showClearHistoryConfirmation());
        }
    }

    private void observeHistory() {
        viewModel.getRecentScansLive().observe(this, produtos -> {
            if (produtos == null || produtos.isEmpty()) {
                rvHistoryProducts.setVisibility(View.GONE);
                layoutEmptyHistory.setVisibility(View.VISIBLE);
                if (buttonClearHistory != null) {
                    buttonClearHistory.setVisibility(View.GONE);
                }
            } else {
                layoutEmptyHistory.setVisibility(View.GONE);
                rvHistoryProducts.setVisibility(View.VISIBLE);
                if (buttonClearHistory != null) {
                    buttonClearHistory.setVisibility(View.VISIBLE);
                }
                adapter.setProducts(produtos);
            }
        });
    }

    private void showClearHistoryConfirmation() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Excluir Histórico")
                .setMessage("Deseja excluir definitivamente todos os escaneamentos recentes salvos no aparelho?")
                .setPositiveButton("Excluir tudo", (dialog, which) -> {
                    viewModel.clearHistory();
                    Toast.makeText(this, "Histórico excluído definitivamente.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    @Override
    public void onProductClick(Produto produto) {
        if (produto != null) {
            Intent intent = ProductDetailActivity.newIntent(this, produto);
            startActivity(intent);
        }
    }
}


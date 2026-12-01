package br.edu.scanner.data.repository;

import android.content.Context;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;

import br.edu.scanner.PreferencesHelper;
import br.edu.scanner.data.local.dao.RecentProductDao;
import br.edu.scanner.data.local.db.AppDatabase;
import br.edu.scanner.data.local.entity.RecentProductEntity;
import br.edu.scanner.data.mapper.RecentProductMapper;
import br.edu.scanner.model.Produto;

/**
 * Implementação do repositório de histórico com Room Database,
 * execução em background com ExecutorService e observabilidade com LiveData.
 */
public class HistoryRepositoryImpl implements HistoryRepository {

    private static final String TAG = "HistoryRepository";
    public static final int MAX_RECENT_ITEMS = 30;

    private static volatile HistoryRepositoryImpl sInstance;

    private final RecentProductDao dao;
    private final ExecutorService executor;
    private final BooleanSupplier historyEnabledSupplier;

    public HistoryRepositoryImpl(Context context) {
        this(
                AppDatabase.getInstance(context.getApplicationContext()).recentProductDao(),
                Executors.newSingleThreadExecutor(r -> {
                    Thread thread = new Thread(r, "NutriScan-History-Thread");
                    thread.setPriority(Thread.NORM_PRIORITY - 1);
                    return thread;
                }),
                createPreferenceSupplier(context.getApplicationContext())
        );
    }

    public HistoryRepositoryImpl(Context context, RecentProductDao dao, ExecutorService executor) {
        this(dao, executor, createPreferenceSupplier(context != null ? context.getApplicationContext() : null));
    }

    public HistoryRepositoryImpl(
            RecentProductDao dao,
            ExecutorService executor,
            BooleanSupplier historyEnabledSupplier
    ) {
        this.dao = dao;
        this.executor = executor;
        this.historyEnabledSupplier = historyEnabledSupplier != null ? historyEnabledSupplier : () -> true;
    }

    private static BooleanSupplier createPreferenceSupplier(Context appContext) {
        return appContext != null ? () -> PreferencesHelper.isHistoryEnabled(appContext) : () -> true;
    }

    public static HistoryRepositoryImpl getInstance(Context context) {
        if (sInstance == null) {
            synchronized (HistoryRepositoryImpl.class) {
                if (sInstance == null) {
                    sInstance = new HistoryRepositoryImpl(context);
                }
            }
        }
        return sInstance;
    }

    @Override
    public LiveData<List<Produto>> getRecentScansLive() {
        return Transformations.map(dao.getAllRecentLive(), RecentProductMapper::toDomainList);
    }

    @Override
    public void saveScan(Produto produto) {
        if (produto == null || produto.getEan() == null || produto.getEan().trim().isEmpty()) {
            return;
        }

        // Impede gravar no histórico produtos onde todos os blocos da tela ficariam como "Não informado"
        if (!produto.hasConteudoInformativo()) {
            Log.d(TAG, "Produto sem conteúdo informativo visível ignorado no histórico: " + produto.getEan());
            return;
        }

        // Respeita a preferência do usuário de gravação de histórico
        if (!historyEnabledSupplier.getAsBoolean()) {
            Log.d(TAG, "Gravação no histórico desativada pelo usuário.");
            return;
        }

        produto.setScannedAt(System.currentTimeMillis());
        RecentProductEntity entity = RecentProductMapper.toEntity(produto);

        executor.execute(() -> {
            try {
                dao.insertAndPrune(entity, MAX_RECENT_ITEMS);
                Log.d(TAG, "Produto salvo no histórico: " + produto.getNome() + " (" + produto.getEan() + ")");
            } catch (Exception e) {
                Log.e(TAG, "Erro ao gravar produto no histórico: " + e.getMessage(), e);
            }
        });
    }

    @Override
    public void clearHistory() {
        ProductRepositoryImpl.clearCache();
        executor.execute(() -> {
            try {
                dao.clearAll();
                Log.d(TAG, "Histórico e cache em memória limpos definitivamente.");
            } catch (Exception e) {
                Log.e(TAG, "Erro ao limpar histórico: " + e.getMessage(), e);
            }
        });
    }

    @Override
    public void removeScan(String ean) {
        if (ean == null || ean.trim().isEmpty()) return;

        ProductRepositoryImpl.removeFromCache(ean);
        executor.execute(() -> {
            try {
                dao.deleteByEan(ean);
                Log.d(TAG, "Produto removido definitivamente do histórico: " + ean);
            } catch (Exception e) {
                Log.e(TAG, "Erro ao remover produto do histórico: " + e.getMessage(), e);
            }
        });
    }
}


package br.edu.scanner.presentation.viewmodel;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import java.util.concurrent.atomic.AtomicBoolean;

import br.edu.scanner.data.repository.HistoryRepository;
import br.edu.scanner.data.repository.ProductCallback;
import br.edu.scanner.data.repository.ProductRepository;
import br.edu.scanner.model.Produto;

/**
 * ViewModel responsável pela máquina de estados do scanner de código de barras:
 * debounce de leitura, cooldown anti-loop, consulta ao catálogo remoto e gravação no histórico.
 */
public class ScanViewModel extends ViewModel {

    private static final long RESCAN_SAME_BARCODE_COOLDOWN_MS = 3500L;

    private final ProductRepository productRepository;
    private final HistoryRepository historyRepository;

    private final SafeMutableLiveData<ScanUiState> uiState = new SafeMutableLiveData<>(ScanUiState.idle());

    private final AtomicBoolean isLoading = new AtomicBoolean(false);
    private volatile String lastScannedBarcode = null;
    private volatile long lastScannedTimestamp = 0L;

    public ScanViewModel(
            @NonNull ProductRepository productRepository,
            @NonNull HistoryRepository historyRepository
    ) {
        this.productRepository = productRepository;
        this.historyRepository = historyRepository;
    }

    public LiveData<ScanUiState> getUiState() {
        return uiState;
    }

    public boolean isLoading() {
        return isLoading.get();
    }

    /**
     * Processa uma detecção válida de código de barras vinda do analisador de câmera.
     *
     * @return {@code true} se a leitura foi aceita para processamento; {@code false} se ignorada por concorrência ou cooldown.
     */
    public boolean onBarcodeDetected(String rawValue, boolean isNetworkAvailable) {
        if (rawValue == null || rawValue.trim().isEmpty()) {
            return false;
        }
        if (isLoading.get()) {
            return false;
        }

        long now = System.currentTimeMillis();
        if (rawValue.equals(lastScannedBarcode) && (now - lastScannedTimestamp < RESCAN_SAME_BARCODE_COOLDOWN_MS)) {
            return false;
        }

        if (!isLoading.compareAndSet(false, true)) {
            return false;
        }
        uiState.setValue(ScanUiState.loading(rawValue));

        if (!isNetworkAvailable && !productRepository.hasCachedProduct(rawValue)) {
            isLoading.set(false);
            uiState.setValue(ScanUiState.noNetwork());
            return true;
        }

        productRepository.getProductByBarcode(rawValue, new ProductCallback() {
            @Override
            public void onSuccess(Produto produto) {
                isLoading.set(false);
                lastScannedBarcode = rawValue;
                lastScannedTimestamp = System.currentTimeMillis();
                historyRepository.saveScan(produto);
                uiState.setValue(ScanUiState.success(produto));
            }

            @Override
            public void onNotFound(String barcode) {
                isLoading.set(false);
                lastScannedBarcode = rawValue;
                lastScannedTimestamp = System.currentTimeMillis();
                uiState.setValue(ScanUiState.notFound(barcode != null ? barcode : rawValue));
            }

            @Override
            public void onError(String errorMessage) {
                isLoading.set(false);
                lastScannedBarcode = rawValue;
                lastScannedTimestamp = System.currentTimeMillis();
                uiState.setValue(ScanUiState.error(rawValue, errorMessage));
            }
        });
        return true;
    }

    /**
     * Retorna a máquina de estados para {@link ScanUiState.Status#IDLE}.
     *
     * @param clearCooldown {@code true} em ação manual explícita do usuário (ex.: botão Escanear Código).
     */
    public void resetToIdle(boolean clearCooldown) {
        isLoading.set(false);
        if (clearCooldown) {
            lastScannedBarcode = null;
            lastScannedTimestamp = 0L;
        }
        uiState.setValue(ScanUiState.idle());
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        isLoading.set(false);
        productRepository.cancelPendingRequests();
    }
}

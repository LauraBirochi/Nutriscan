package br.edu.scanner.presentation.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import androidx.lifecycle.LiveData;
import br.edu.scanner.data.repository.HistoryRepository;
import br.edu.scanner.data.repository.ProductCallback;
import br.edu.scanner.data.repository.ProductRepository;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;

public class ScanViewModelTest {

    private FakeProductRepository productRepository;
    private FakeHistoryRepository historyRepository;
    private ScanViewModel viewModel;

    @Before
    public void setUp() {
        productRepository = new FakeProductRepository();
        historyRepository = new FakeHistoryRepository();
        viewModel = new ScanViewModel(productRepository, historyRepository);
    }

    @Test
    public void initialStateIsIdleAndNotLoading() {
        ScanUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(ScanUiState.Status.IDLE, state.getStatus());
        assertFalse(viewModel.isLoading());
    }

    @Test
    public void validBarcodeLoadsAndSavesToHistoryOnSuccess() {
        Produto produto = sampleProduto("7891000100103", "Achocolatado");

        boolean accepted = viewModel.onBarcodeDetected("7891000100103", true);
        assertTrue(accepted);
        assertTrue(viewModel.isLoading());
        assertEquals(ScanUiState.Status.LOADING, viewModel.getUiState().getValue().getStatus());
        assertEquals("7891000100103", viewModel.getUiState().getValue().getBarcode());

        productRepository.deliverSuccess(produto);

        ScanUiState finalState = viewModel.getUiState().getValue();
        assertNotNull(finalState);
        assertEquals(ScanUiState.Status.SUCCESS, finalState.getStatus());
        assertEquals(produto, finalState.getProduto());
        assertFalse(viewModel.isLoading());
        assertEquals(1, historyRepository.savedProducts.size());
        assertEquals("7891000100103", historyRepository.savedProducts.get(0).getEan());
    }

    @Test
    public void offlineBarcodeEmitsNoNetworkWithoutCallingRepository() {
        boolean accepted = viewModel.onBarcodeDetected("7891000100103", false);

        assertTrue(accepted);
        assertFalse(viewModel.isLoading());
        assertNull(productRepository.lastRequestedBarcode);
        assertEquals(ScanUiState.Status.NO_NETWORK, viewModel.getUiState().getValue().getStatus());
    }

    @Test
    public void offlineCachedBarcodeStillQueriesRepositoryAndResolves() {
        Produto cached = sampleProduto("7891000100103", "Produto Em Cache");
        productRepository.cachedBarcodes.add("7891000100103");

        boolean accepted = viewModel.onBarcodeDetected("7891000100103", false);

        assertTrue(accepted);
        assertTrue(viewModel.isLoading());
        assertEquals("7891000100103", productRepository.lastRequestedBarcode);

        productRepository.deliverSuccess(cached);
        assertEquals(ScanUiState.Status.SUCCESS, viewModel.getUiState().getValue().getStatus());
        assertEquals(cached, viewModel.getUiState().getValue().getProduto());
    }

    @Test
    public void notFoundUpdatesStateAndDoesNotSaveHistory() {
        viewModel.onBarcodeDetected("0000000000000", true);
        productRepository.deliverNotFound("0000000000000");

        ScanUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(ScanUiState.Status.NOT_FOUND, state.getStatus());
        assertEquals("0000000000000", state.getBarcode());
        assertFalse(viewModel.isLoading());
        assertTrue(historyRepository.savedProducts.isEmpty());
    }

    @Test
    public void errorUpdatesStateAndDoesNotSaveHistory() {
        viewModel.onBarcodeDetected("7891000100103", true);
        productRepository.deliverError("Timeout");

        ScanUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(ScanUiState.Status.ERROR, state.getStatus());
        assertEquals("Timeout", state.getErrorMessage());
        assertFalse(viewModel.isLoading());
        assertTrue(historyRepository.savedProducts.isEmpty());
    }

    @Test
    public void concurrentDetectionWhileLoadingIsIgnored() {
        assertTrue(viewModel.onBarcodeDetected("7891000100103", true));
        assertFalse(viewModel.onBarcodeDetected("7894900011517", true));
        assertEquals("7891000100103", productRepository.lastRequestedBarcode);
        assertEquals(1, productRepository.requestCount);
    }

    @Test
    public void cooldownBlocksDuplicateBarcodeUntilResetWithClearCooldown() {
        Produto produto = sampleProduto("7891000100103", "Biscoito");

        assertTrue(viewModel.onBarcodeDetected("7891000100103", true));
        productRepository.deliverSuccess(produto);

        assertFalse("Cooldown deve impedir re-leitura imediata do mesmo código",
                viewModel.onBarcodeDetected("7891000100103", true));

        viewModel.resetToIdle(false);
        assertFalse("resetToIdle(false) deve preservar cooldown",
                viewModel.onBarcodeDetected("7891000100103", true));

        viewModel.resetToIdle(true);
        assertTrue("resetToIdle(true) deve limpar cooldown para scan manual",
                viewModel.onBarcodeDetected("7891000100103", true));
        assertEquals(2, productRepository.requestCount);
    }

    @Test
    public void blankBarcodeIsIgnored() {
        assertFalse(viewModel.onBarcodeDetected(null, true));
        assertFalse(viewModel.onBarcodeDetected("   ", true));
        assertEquals(0, productRepository.requestCount);
    }

    @Test
    public void onClearedCancelsPendingRequestsAndClearsLoadingFlag() {
        assertTrue(viewModel.onBarcodeDetected("7891000100103", true));
        assertTrue(viewModel.isLoading());

        viewModel.onCleared();
        assertTrue(productRepository.cancelCalled);
        assertFalse(viewModel.isLoading());
    }

    @Test
    public void consumeFeedbackEventTriggersOnlyOncePerUiStateInstance() {
        ScanUiState noNetworkState = ScanUiState.noNetwork();
        assertTrue(noNetworkState.consumeFeedbackEvent());
        assertFalse(noNetworkState.consumeFeedbackEvent());

        ScanUiState notFoundState = ScanUiState.notFound("7891000100103");
        assertTrue(notFoundState.consumeFeedbackEvent());
        assertFalse(notFoundState.consumeFeedbackEvent());
    }

    private static Produto sampleProduto(String ean, String nome) {
        return new Produto(
                ean,
                nome,
                "Marca Teste",
                null,
                "Alimentos",
                "b",
                "3",
                false,
                new Nutrientes(100, 2, 1, 2, 0.5, 50, 3, 2),
                Collections.emptyList()
        );
    }

    private static final class FakeProductRepository implements ProductRepository {
        final Set<String> cachedBarcodes = new HashSet<>();
        String lastRequestedBarcode;
        int requestCount = 0;
        boolean cancelCalled = false;
        private ProductCallback pendingCallback;

        @Override
        public boolean hasCachedProduct(String barcode) {
            return cachedBarcodes.contains(barcode);
        }

        @Override
        public void getProductByBarcode(String barcode, ProductCallback callback) {
            this.lastRequestedBarcode = barcode;
            this.requestCount++;
            this.pendingCallback = callback;
        }

        void deliverSuccess(Produto produto) {
            pendingCallback.onSuccess(produto);
        }

        void deliverNotFound(String barcode) {
            pendingCallback.onNotFound(barcode);
        }

        void deliverError(String error) {
            pendingCallback.onError(error);
        }

        @Override
        public void cancelPendingRequests() {
            cancelCalled = true;
        }
    }

    private static final class FakeHistoryRepository implements HistoryRepository {
        final List<Produto> savedProducts = new ArrayList<>();
        private final SafeMutableLiveData<List<Produto>> liveData =
                new SafeMutableLiveData<>(Collections.emptyList());

        @Override
        public LiveData<List<Produto>> getRecentScansLive() {
            return liveData;
        }

        @Override
        public void saveScan(Produto produto) {
            savedProducts.add(produto);
        }

        @Override
        public void clearHistory() {
            savedProducts.clear();
        }

        @Override
        public void removeScan(String ean) {
        }
    }
}

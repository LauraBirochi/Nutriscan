package br.edu.scanner.presentation.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import androidx.lifecycle.LiveData;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import br.edu.scanner.data.repository.HistoryRepository;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;
import br.edu.scanner.presentation.history.HistoryViewModel;

public class HistoryViewModelTest {

    private FakeHistoryRepository historyRepository;
    private HistoryViewModel viewModel;

    @Before
    public void setUp() {
        historyRepository = new FakeHistoryRepository();
        viewModel = new HistoryViewModel(historyRepository);
    }

    @Test
    public void getRecentScansLiveDelegatesToRepository() {
        Produto item = new Produto(
                "7891000100103",
                "Leite Integral",
                "Marca",
                null,
                "Laticínios",
                "a",
                "1",
                true,
                new Nutrientes(60, 4.5, 0, 3, 2, 50, 3, 0),
                Collections.emptyList()
        );
        historyRepository.liveData.setValue(Collections.singletonList(item));

        LiveData<List<Produto>> liveData = viewModel.getRecentScansLive();
        assertSame(historyRepository.liveData, liveData);
        assertSame(liveData, viewModel.getRecentScansLive());
        assertEquals(1, historyRepository.getRecentScansLiveCalls);
        assertEquals(1, liveData.getValue().size());
        assertEquals("7891000100103", liveData.getValue().get(0).getEan());
    }

    @Test
    public void clearHistoryDelegatesToRepository() {
        viewModel.clearHistory();
        assertTrue(historyRepository.clearHistoryCalled);
    }

    @Test
    public void removeScanDelegatesToRepositoryWithExpectedEan() {
        viewModel.removeScan("7894900011517");
        assertEquals(Collections.singletonList("7894900011517"), historyRepository.removedEans);
    }

    private static final class FakeHistoryRepository implements HistoryRepository {
        final SafeMutableLiveData<List<Produto>> liveData =
                new SafeMutableLiveData<>(Collections.emptyList());
        int getRecentScansLiveCalls = 0;
        boolean clearHistoryCalled = false;
        final List<String> removedEans = new ArrayList<>();

        @Override
        public LiveData<List<Produto>> getRecentScansLive() {
            getRecentScansLiveCalls++;
            return liveData;
        }

        @Override
        public void saveScan(Produto produto) {
        }

        @Override
        public void clearHistory() {
            clearHistoryCalled = true;
            liveData.setValue(Collections.emptyList());
        }

        @Override
        public void removeScan(String ean) {
            removedEans.add(ean);
        }
    }
}

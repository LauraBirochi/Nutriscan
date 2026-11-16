package br.edu.scanner.presentation.history;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import java.util.List;

import br.edu.scanner.data.repository.HistoryRepository;
import br.edu.scanner.model.Produto;

/**
 * ViewModel para a tela de histórico recente, desacoplando {@link HistoryActivity}
 * da camada de persistência.
 */
public class HistoryViewModel extends ViewModel {

    private final HistoryRepository historyRepository;
    private final LiveData<List<Produto>> recentScansLive;

    public HistoryViewModel(@NonNull HistoryRepository historyRepository) {
        this.historyRepository = historyRepository;
        this.recentScansLive = historyRepository.getRecentScansLive();
    }

    public LiveData<List<Produto>> getRecentScansLive() {
        return recentScansLive;
    }

    public void clearHistory() {
        historyRepository.clearHistory();
    }

    public void removeScan(String ean) {
        historyRepository.removeScan(ean);
    }
}

package br.edu.scanner.presentation.viewmodel;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import br.edu.scanner.data.repository.HistoryRepository;
import br.edu.scanner.data.repository.HistoryRepositoryImpl;
import br.edu.scanner.data.repository.ProductRepository;
import br.edu.scanner.data.repository.ProductRepositoryImpl;
import br.edu.scanner.presentation.history.HistoryViewModel;

/**
 * Factory centralizada de ViewModels para injetar interfaces de repositório via construtor,
 * permitindo testabilidade unitária isolada sem acoplar singletons de infraestrutura nas Activities.
 */
public class AppViewModelFactory implements ViewModelProvider.Factory {

    private final ProductRepository productRepository;
    private final HistoryRepository historyRepository;

    public AppViewModelFactory(
            @NonNull ProductRepository productRepository,
            @NonNull HistoryRepository historyRepository
    ) {
        this.productRepository = productRepository;
        this.historyRepository = historyRepository;
    }

    public static AppViewModelFactory getInstance(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        return new AppViewModelFactory(
                ProductRepositoryImpl.getInstance(),
                HistoryRepositoryImpl.getInstance(appContext)
        );
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(ScanViewModel.class)) {
            return (T) new ScanViewModel(productRepository, historyRepository);
        }
        if (modelClass.isAssignableFrom(ProductDetailViewModel.class)) {
            return (T) new ProductDetailViewModel();
        }
        if (modelClass.isAssignableFrom(HistoryViewModel.class)) {
            return (T) new HistoryViewModel(historyRepository);
        }
        throw new IllegalArgumentException("ViewModel desconhecido: " + modelClass.getName());
    }
}

package br.edu.scanner.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.lifecycle.LiveData;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;

import br.edu.scanner.data.local.dao.RecentProductDao;
import br.edu.scanner.data.local.entity.RecentProductEntity;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;
import br.edu.scanner.presentation.viewmodel.SafeMutableLiveData;

public class HistoryRepositoryImplTest {

    private FakeRecentProductDao fakeDao;
    private DirectExecutorService directExecutor;

    @Before
    public void setUp() {
        fakeDao = new FakeRecentProductDao();
        directExecutor = new DirectExecutorService();
    }

    @Test
    public void saveScanInsertsAndPrunesWhenHistoryEnabled() {
        HistoryRepositoryImpl repository = new HistoryRepositoryImpl(fakeDao, directExecutor, () -> true);
        Produto produto = sampleProduto("7891000100103", "Biscoito Integral");

        repository.saveScan(produto);

        assertEquals(1, fakeDao.insertAndPruneCalls);
        assertEquals(HistoryRepositoryImpl.MAX_RECENT_ITEMS, fakeDao.lastMaxItems);
        assertNotNull(fakeDao.lastInsertedEntity);
        assertEquals("7891000100103", fakeDao.lastInsertedEntity.getEan());
        assertEquals("Biscoito Integral", fakeDao.lastInsertedEntity.getNome());
    }

    @Test
    public void saveScanDoesNothingWhenHistoryDisabledOrInvalidProduct() {
        HistoryRepositoryImpl disabledRepo = new HistoryRepositoryImpl(fakeDao, directExecutor, () -> false);
        disabledRepo.saveScan(sampleProduto("7891000100103", "Biscoito Integral"));
        assertEquals(0, fakeDao.insertAndPruneCalls);
        assertNull(fakeDao.lastInsertedEntity);

        HistoryRepositoryImpl enabledRepo = new HistoryRepositoryImpl(fakeDao, directExecutor, () -> true);
        enabledRepo.saveScan(null);
        enabledRepo.saveScan(sampleProduto("   ", "Sem EAN"));
        assertEquals(0, fakeDao.insertAndPruneCalls);
    }

    @Test
    public void saveScanSkipsProductWhenAllVisibleFieldsAreNotInformedButSavesPartialUsefulProduct() {
        HistoryRepositoryImpl repository = new HistoryRepositoryImpl(fakeDao, directExecutor, () -> true);

        // Produto com todos os campos visíveis "Não informado" (mesmo que tabelaNutricionalPresente seja true por proteína isolada)
        Nutrientes invisibleProteinsOnly = new Nutrientes(
                0, 0, 0, 0, 0, 0, 5.0, 0,
                true, false, false, false, false, false
        );
        Produto allNotInformed = new Produto(
                "7890000111122",
                "Produto Sem Conteúdo",
                "Marca",
                null,
                "",
                null,
                null,
                false,
                invisibleProteinsOnly,
                Collections.emptyList()
        );

        repository.saveScan(allNotInformed);
        assertEquals("Produto 100% 'Não informado' não deve ser salvo no histórico", 0, fakeDao.insertAndPruneCalls);

        // Produto parcial mas com NOVA 4 informado deve continuar sendo salvo normalmente
        Produto partialWithNova = new Produto(
                "7890000111133",
                "Produto Com NOVA",
                "Marca",
                null,
                "",
                null,
                "4",
                false,
                new Nutrientes(0, 0, 0, 0, 0, 0, 0, 0, false),
                Collections.emptyList()
        );

        repository.saveScan(partialWithNova);
        assertEquals("Produto parcial com ao menos um bloco útil (ex.: NOVA) deve ser salvo", 1, fakeDao.insertAndPruneCalls);
        assertEquals("7890000111133", fakeDao.lastInsertedEntity.getEan());
    }

    @Test
    public void clearHistoryDelegatesToDao() {
        HistoryRepositoryImpl repository = new HistoryRepositoryImpl(fakeDao, directExecutor, () -> true);
        repository.clearHistory();
        assertTrue(fakeDao.clearAllCalled);
    }

    @Test
    public void removeScanDelegatesValidEanOnly() {
        HistoryRepositoryImpl repository = new HistoryRepositoryImpl(fakeDao, directExecutor, () -> true);
        repository.removeScan(null);
        repository.removeScan("   ");
        assertTrue(fakeDao.deletedEans.isEmpty());

        repository.removeScan("7894900011517");
        assertEquals(Collections.singletonList("7894900011517"), fakeDao.deletedEans);
    }

    @Test
    public void getRecentScansLiveDelegatesToDao() {
        RecentProductEntity entity = new RecentProductEntity(
                "7891000100103",
                "Leite",
                "Marca",
                null,
                null,
                "Laticínios",
                "a",
                "1",
                true,
                new Nutrientes(60, 4.5, 0, 3, 2, 50, 3, 0),
                Collections.emptyList(),
                false,
                1700000000000L
        );
        fakeDao.recentLiveData.setValue(Collections.singletonList(entity));

        HistoryRepositoryImpl repository = new HistoryRepositoryImpl(fakeDao, directExecutor, () -> true);
        LiveData<List<Produto>> result = repository.getRecentScansLive();

        assertNotNull(result);
        assertEquals(1, fakeDao.getAllRecentLiveCalls);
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

    private static final class DirectExecutorService extends AbstractExecutorService {
        private boolean shutdown = false;

        @Override
        public void shutdown() {
            shutdown = true;
        }

        @Override
        public List<Runnable> shutdownNow() {
            shutdown = true;
            return Collections.emptyList();
        }

        @Override
        public boolean isShutdown() {
            return shutdown;
        }

        @Override
        public boolean isTerminated() {
            return shutdown;
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {
            return true;
        }

        @Override
        public void execute(Runnable command) {
            command.run();
        }
    }

    private static final class FakeRecentProductDao implements RecentProductDao {
        final SafeMutableLiveData<List<RecentProductEntity>> recentLiveData =
                new SafeMutableLiveData<>(Collections.emptyList());
        int insertAndPruneCalls = 0;
        int lastMaxItems = -1;
        RecentProductEntity lastInsertedEntity;
        boolean clearAllCalled = false;
        final List<String> deletedEans = new ArrayList<>();
        int getAllRecentLiveCalls = 0;

        @Override
        public void insert(RecentProductEntity product) {
            lastInsertedEntity = product;
        }

        @Override
        public void pruneOldScans(int maxItems) {
            lastMaxItems = maxItems;
        }

        @Override
        public void insertAndPrune(RecentProductEntity product, int maxItems) {
            insertAndPruneCalls++;
            insert(product);
            pruneOldScans(maxItems);
        }

        @Override
        public LiveData<List<RecentProductEntity>> getAllRecentLive() {
            getAllRecentLiveCalls++;
            return recentLiveData;
        }

        @Override
        public List<RecentProductEntity> getAllRecentSync() {
            return Collections.emptyList();
        }

        @Override
        public RecentProductEntity getByEan(String ean) {
            return null;
        }

        @Override
        public void deleteByEan(String ean) {
            deletedEans.add(ean);
        }

        @Override
        public void clearAll() {
            clearAllCalled = true;
        }

        @Override
        public int getCount() {
            return 0;
        }
    }
}

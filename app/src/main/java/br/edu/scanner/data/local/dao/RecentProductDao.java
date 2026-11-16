package br.edu.scanner.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.List;

import br.edu.scanner.data.local.entity.RecentProductEntity;

/**
 * Interface DAO para gerenciar a persistência local dos produtos escaneados recentemente.
 * Suporta emissão reativa via LiveData e poda atômica em transação.
 */
@Dao
public interface RecentProductDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(RecentProductEntity product);

    @Query("DELETE FROM recent_products WHERE ean NOT IN (" +
            "SELECT ean FROM recent_products ORDER BY scanned_at DESC LIMIT :maxItems)")
    void pruneOldScans(int maxItems);

    /**
     * Insere ou atualiza o produto e remove atomicamente os excedentes acima do limite máximo.
     *
     * @param product  Entidade a ser gravada.
     * @param maxItems Quantidade máxima mantida (ex: 30).
     */
    @Transaction
    default void insertAndPrune(RecentProductEntity product, int maxItems) {
        insert(product);
        pruneOldScans(maxItems);
    }

    @Query("SELECT * FROM recent_products ORDER BY scanned_at DESC")
    LiveData<List<RecentProductEntity>> getAllRecentLive();

    @Query("SELECT * FROM recent_products ORDER BY scanned_at DESC")
    List<RecentProductEntity> getAllRecentSync();

    @Query("SELECT * FROM recent_products WHERE ean = :ean LIMIT 1")
    RecentProductEntity getByEan(String ean);

    @Query("DELETE FROM recent_products WHERE ean = :ean")
    void deleteByEan(String ean);

    @Query("DELETE FROM recent_products")
    void clearAll();

    @Query("SELECT COUNT(*) FROM recent_products")
    int getCount();
}


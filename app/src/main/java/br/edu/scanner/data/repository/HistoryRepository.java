package br.edu.scanner.data.repository;

import androidx.lifecycle.LiveData;

import java.util.List;

import br.edu.scanner.model.Produto;

/**
 * Contrato de repositório para acesso e gerenciamento do histórico de produtos escaneados.
 */
public interface HistoryRepository {

    /**
     * Retorna a lista reativa dos até 30 produtos mais recentes escaneados.
     */
    LiveData<List<Produto>> getRecentScansLive();

    /**
     * Grava ou atualiza um produto no histórico recente, executando poda atômica (máx 30).
     */
    void saveScan(Produto produto);

    /**
     * Limpa todo o histórico de produtos escaneados.
     */
    void clearHistory();

    /**
     * Remove um produto individual do histórico pelo código de barras.
     */
    void removeScan(String ean);
}


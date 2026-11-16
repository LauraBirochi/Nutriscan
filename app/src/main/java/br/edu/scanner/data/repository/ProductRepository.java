package br.edu.scanner.data.repository;

/**
 * Contrato do repositório de produtos para desacoplar a camada de UI da fonte de dados de rede.
 */
public interface ProductRepository {

    /**
     * Busca um produto pelo código de barras de forma assíncrona.
     *
     * @param barcode  Código de barras (EAN-13, etc.)
     * @param callback Callback com os resultados da requisição.
     */
    void getProductByBarcode(String barcode, ProductCallback callback);

    /**
     * Indica se o código já está disponível no cache em memória da sessão (ex.: leitura offline).
     */
    default boolean hasCachedProduct(String barcode) {
        return false;
    }

    /**
     * Cancela todas as requisições em voo no momento (P-06).
     */
    void cancelPendingRequests();
}

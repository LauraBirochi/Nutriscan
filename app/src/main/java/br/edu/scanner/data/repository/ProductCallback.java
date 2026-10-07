package br.edu.scanner.data.repository;

import br.edu.scanner.model.Produto;

/**
 * Interface de callback para requisições assíncronas de produtos.
 */
public interface ProductCallback {

    /**
     * Chamado quando o produto foi encontrado e processado com sucesso.
     *
     * @param produto Objeto de domínio do produto com alertas ANVISA computados.
     */
    void onSuccess(Produto produto);

    /**
     * Chamado quando o código de barras é válido mas o produto não foi encontrado na base.
     *
     * @param barcode Código de barras consultado.
     */
    void onNotFound(String barcode);

    /**
     * Chamado quando ocorreu uma falha de conexão ou erro no servidor.
     *
     * @param errorMessage Mensagem explicativa do erro.
     */
    void onError(String errorMessage);
}

package br.edu.scanner.data.dto;

import com.google.gson.annotations.SerializedName;
import java.util.List;

/**
 * DTO que encapsula a resposta de busca textual da API do Open Food Facts.
 */
public class ProductSearchResponseDto {

    @SerializedName("products")
    private List<ProductDto> products;

    public List<ProductDto> getProducts() {
        return products;
    }
}

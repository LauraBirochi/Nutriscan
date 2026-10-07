package br.edu.scanner.data.dto;

import com.google.gson.annotations.SerializedName;

/**
 * DTO que encapsula a resposta raiz da API do Open Food Facts.
 */
public class ProductResponseDto {

    @SerializedName("status")
    private int status; // 1 = encontrado, 0 = não encontrado

    @SerializedName("status_verbose")
    private String statusVerbose;

    @SerializedName("code")
    private String code;

    @SerializedName("product")
    private ProductDto product;

    public int getStatus() {
        return status;
    }

    public boolean isFound() {
        return status == 1 && product != null;
    }

    public String getStatusVerbose() {
        return statusVerbose;
    }

    public String getCode() {
        return code;
    }

    public ProductDto getProduct() {
        return product;
    }
}

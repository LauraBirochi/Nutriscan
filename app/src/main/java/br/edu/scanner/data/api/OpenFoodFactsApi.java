package br.edu.scanner.data.api;

import br.edu.scanner.data.dto.ProductResponseDto;
import br.edu.scanner.data.dto.ProductSearchResponseDto;
import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * Interface Retrofit com os endpoints do Open Food Facts API v2.
 */
public interface OpenFoodFactsApi {

    String BASE_URL = "https://world.openfoodfacts.org/";

    /**
     * Busca os detalhes e nutrientes de um produto pelo código de barras (EAN/UPC).
     *
     * @param barcode Código de barras (EAN-13, EAN-8, UPC, etc.)
     * @param fields Lista de campos para otimizar o payload JSON recebido.
     */
    @GET("api/v2/product/{barcode}.json")
    Call<ProductResponseDto> getProduct(
            @Path("barcode") String barcode,
            @Query("fields") String fields
    );

    /**
     * Busca textual de produtos no catálogo do Open Food Facts (para reconsulta em cascata).
     */
    @GET("cgi/search.pl")
    Call<ProductSearchResponseDto> searchProducts(
            @Query("search_terms") String searchTerms,
            @Query("search_simple") int searchSimple,
            @Query("action") String action,
            @Query("json") int json,
            @Query("fields") String fields,
            @Query("page_size") int pageSize
    );

    /**
     * Busca estruturada de produtos na API v2 do Open Food Facts por categoria e marca.
     */
    @GET("api/v2/search")
    Call<ProductSearchResponseDto> searchProductsV2(
            @Query("categories_tags") String categoriesTags,
            @Query("brands_tags") String brandsTags,
            @Query("sort_by") String sortBy,
            @Query("fields") String fields,
            @Query("page_size") int pageSize
    );
}

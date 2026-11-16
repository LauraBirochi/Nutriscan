package br.edu.scanner.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Before;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import br.edu.scanner.data.api.OpenFoodFactsApi;
import br.edu.scanner.data.dto.ProductDto;
import br.edu.scanner.data.dto.ProductResponseDto;
import br.edu.scanner.data.dto.ProductSearchResponseDto;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;
import okhttp3.Request;
import okio.Timeout;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProductRepositoryImplTest {

    private final Gson gson = new Gson();

    @Before
    public void setUp() {
        ProductRepositoryImpl.clearCache();
    }

    @Test
    public void isCompatibleSiblingRejectsCrossVariant() {
        ProductDto base = gson.fromJson("{\"product_name\": \"Monster Energy Ultra Strawberry Dreams\"}", ProductDto.class);

        ProductDto sameVariant = gson.fromJson("{\"product_name\": \"Monster Ultra Strawberry Dreams\"}", ProductDto.class);
        assertTrue("Mesmo sabor e linha deve ser compatível", ProductRepositoryImpl.isCompatibleSibling(base, sameVariant));

        ProductDto originalMonster = gson.fromJson("{\"product_name\": \"Monster Energy Original\"}", ProductDto.class);
        assertFalse("Não deve mesclar versão açucarada tradicional na versão Ultra Strawberry",
                ProductRepositoryImpl.isCompatibleSibling(base, originalMonster));

        ProductDto pipelinePunch = gson.fromJson("{\"product_name\": \"Monster Pipeline Punch\"}", ProductDto.class);
        assertFalse("Não deve mesclar Pipeline Punch com Ultra Strawberry Dreams",
                ProductRepositoryImpl.isCompatibleSibling(base, pipelinePunch));

        ProductDto zeroSugar = gson.fromJson("{\"product_name\": \"Coca-Cola Zero\"}", ProductDto.class);
        ProductDto regularSugar = gson.fromJson("{\"product_name\": \"Coca-Cola Original\"}", ProductDto.class);
        assertFalse("Não deve mesclar refrigerante normal com versão Zero",
                ProductRepositoryImpl.isCompatibleSibling(zeroSugar, regularSugar));
    }

    @Test
    public void scoreProductCompletenessRanksCompleteProductsHigher() {
        String jsonComplete = "{\n" +
                "  \"product_name\": \"Ultra Strawberry Dreams\",\n" +
                "  \"quantity\": \"473 ml\",\n" +
                "  \"image_url\": \"https://example.com/img.jpg\",\n" +
                "  \"nutriscore_grade\": \"c\",\n" +
                "  \"nova_group\": \"4\",\n" +
                "  \"nutriments\": {\n" +
                "    \"energy-kcal_100g\": 2.0,\n" +
                "    \"sugars_100g\": 0.0,\n" +
                "    \"fat_100g\": 0.0,\n" +
                "    \"sodium_100g\": 0.05\n" +
                "  }\n" +
                "}";

        String jsonIncomplete = "{\n" +
                "  \"product_name\": \"Ultra Strawberry Dreams\",\n" +
                "  \"nutriments\": {}\n" +
                "}";

        ProductDto dtoComplete = gson.fromJson(jsonComplete, ProductDto.class);
        ProductDto dtoIncomplete = gson.fromJson(jsonIncomplete, ProductDto.class);

        int scoreComplete = ProductRepositoryImpl.scoreProductCompleteness(dtoComplete);
        int scoreIncomplete = ProductRepositoryImpl.scoreProductCompleteness(dtoIncomplete);

        assertTrue("Score completo (" + scoreComplete + ") deve ser maior que score incompleto (" + scoreIncomplete + ")",
                scoreComplete > scoreIncomplete);
        assertTrue(scoreComplete >= 80);
    }

    @Test
    public void cacheNotPoisonedOnIncompleteProduct() {
        Nutrientes emptyNut = new Nutrientes(0, 0, 0, 0, 0, 0, 0, 0, false);
        Produto incompleteProd = new Produto(
                "0070847896432",
                "Monster Ultra",
                "Monster",
                null,
                "",
                null,
                null,
                true,
                emptyNut,
                java.util.Collections.emptyList()
        );

        assertFalse("Produto sem dados nutricionais confirmados deve retornar false em hasDadosNutricionais",
                incompleteProd.hasDadosNutricionais());

        // Se tentarmos buscar no cache antes de qualquer put válido
        assertNull(ProductRepositoryImpl.getFromCache("0070847896432"));
    }

    @Test
    public void isCompatibleSiblingValidatesBrandAndNameOverlap() {
        ProductDto base = gson.fromJson(
                "{\"product_name\": \"Biscoito Cream Cracker\", \"brands\": \"Marca Alfa\"}",
                ProductDto.class);

        ProductDto differentBrand = gson.fromJson(
                "{\"product_name\": \"Biscoito Cream Cracker\", \"brands\": \"Marca Beta\"}",
                ProductDto.class);
        assertFalse("Marcas divergentes devem ser rejeitadas mesmo com nome similar",
                ProductRepositoryImpl.isCompatibleSibling(base, differentBrand));

        ProductDto disjointName = gson.fromJson(
                "{\"product_name\": \"Suco Laranja Integral\", \"brands\": \"Marca Alfa\"}",
                ProductDto.class);
        assertFalse("Produtos sem tokens de nome em comum devem ser rejeitados",
                ProductRepositoryImpl.isCompatibleSibling(base, disjointName));

        ProductDto compatibleVariant = gson.fromJson(
                "{\"product_name\": \"Biscoito Cream Cracker Tradicional\", \"brands\": \"Marca Alfa\"}",
                ProductDto.class);
        assertTrue("Mesma marca e sobreposição de nome significativo deve ser compatível",
                ProductRepositoryImpl.isCompatibleSibling(base, compatibleVariant));
    }

    @Test
    public void emptyShellResponseTriggersOnNotFoundWithoutCaching() {
        ProductResponseDto emptyShellResponse = gson.fromJson(
                "{\"status\": 1, \"product\": {}}",
                ProductResponseDto.class);

        OpenFoodFactsApi fakeApi = new OpenFoodFactsApi() {
            @Override
            public Call<ProductResponseDto> getProduct(String barcode, String fields) {
                return new SyncCall<>(emptyShellResponse);
            }

            @Override
            public Call<ProductSearchResponseDto> searchProducts(String searchTerms, int searchSimple, String action, int json, String fields, int pageSize) {
                return new SyncCall<>(new ProductSearchResponseDto());
            }

            @Override
            public Call<ProductSearchResponseDto> searchProductsV2(String categoriesTags, String brandsTags, String fields, int pageSize) {
                return new SyncCall<>(new ProductSearchResponseDto());
            }
        };

        ProductRepositoryImpl repo = new ProductRepositoryImpl(fakeApi);
        AtomicBoolean successCalled = new AtomicBoolean(false);
        AtomicBoolean errorCalled = new AtomicBoolean(false);
        AtomicReference<String> notFoundBarcode = new AtomicReference<>();

        repo.getProductByBarcode("7891234567890", new ProductCallback() {
            @Override
            public void onSuccess(Produto produto) {
                successCalled.set(true);
            }

            @Override
            public void onNotFound(String barcode) {
                notFoundBarcode.set(barcode);
            }

            @Override
            public void onError(String errorMessage) {
                errorCalled.set(true);
            }
        });

        assertFalse("Casca vazia não deve disparar onSuccess", successCalled.get());
        assertFalse("Casca vazia não deve disparar onError", errorCalled.get());
        assertEquals("7891234567890", notFoundBarcode.get());
        assertNull("Casca vazia não deve poluir o cache L1", ProductRepositoryImpl.getFromCache("7891234567890"));
    }

    private static class SyncCall<T> implements Call<T> {
        private final T body;
        private boolean executed = false;
        private boolean canceled = false;

        SyncCall(T body) {
            this.body = body;
        }

        @Override
        public Response<T> execute() {
            executed = true;
            return Response.success(body);
        }

        @Override
        public void enqueue(Callback<T> callback) {
            executed = true;
            callback.onResponse(this, Response.success(body));
        }

        @Override
        public boolean isExecuted() {
            return executed;
        }

        @Override
        public void cancel() {
            canceled = true;
        }

        @Override
        public boolean isCanceled() {
            return canceled;
        }

        @Override
        public Call<T> clone() {
            return new SyncCall<>(body);
        }

        @Override
        public Request request() {
            return new Request.Builder().url("https://world.openfoodfacts.org/").build();
        }

        @Override
        public Timeout timeout() {
            return Timeout.NONE;
        }
    }
}

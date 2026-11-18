package br.edu.scanner.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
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
            public Call<ProductSearchResponseDto> searchProductsV2(String categoriesTags, String brandsTags, String sortBy, String fields, int pageSize) {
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

    @Test
    public void cascadeSkipsSlowLegacySearchWhenCriticalAnvisaDataAlreadyPresent() {
        // Produto já possui nome e nutrientes ANVISA, mas falta nova_group
        ProductResponseDto partialWithAnvisa = gson.fromJson(
                "{\"status\": 1, \"product\": {" +
                        "\"code\": \"7891000100103\"," +
                        "\"product_name\": \"Biscoito Integral Teste\"," +
                        "\"brands\": \"Marca Teste\"," +
                        "\"brands_tags\": [\"marca-teste\"]," +
                        "\"categories_tags\": [\"en:biscuits\"]," +
                        "\"nutriscore_grade\": \"b\"," +
                        "\"nutriments\": {\"sugars_100g\": 5.0, \"saturated-fat_100g\": 1.0, \"sodium_100g\": 0.2}" +
                        "}}",
                ProductResponseDto.class);

        AtomicInteger v2Count = new AtomicInteger(0);
        AtomicInteger legacyCount = new AtomicInteger(0);
        AtomicReference<Produto> resultRef = new AtomicReference<>();

        OpenFoodFactsApi fakeApi = new OpenFoodFactsApi() {
            @Override
            public Call<ProductResponseDto> getProduct(String barcode, String fields) {
                return new SyncCall<>(partialWithAnvisa);
            }

            @Override
            public Call<ProductSearchResponseDto> searchProducts(String searchTerms, int searchSimple, String action, int json, String fields, int pageSize) {
                legacyCount.incrementAndGet();
                return new SyncCall<>(new ProductSearchResponseDto());
            }

            @Override
            public Call<ProductSearchResponseDto> searchProductsV2(String categoriesTags, String brandsTags, String sortBy, String fields, int pageSize) {
                v2Count.incrementAndGet();
                assertEquals("unique_scans_n", sortBy);
                assertTrue("Busca v2 deve respeitar page_size reduzido (<= 15)", pageSize <= 15);
                return new SyncCall<>(new ProductSearchResponseDto());
            }
        };

        ProductRepositoryImpl repo = new ProductRepositoryImpl(fakeApi);
        repo.getProductByBarcode("7891000100103", new ProductCallback() {
            @Override
            public void onSuccess(Produto produto) {
                resultRef.set(produto);
            }

            @Override
            public void onNotFound(String barcode) {}

            @Override
            public void onError(String errorMessage) {}
        });

        assertEquals("Deve executar busca v2 por categoria+marca e ampliar apenas por marca", 2, v2Count.get());
        assertEquals("Não deve cair para busca textual lenta quando dados ANVISA já estão presentes", 0, legacyCount.get());
        assertNotNull("Deve entregar produto mesmo com novaGroup ausente", resultRef.get());
        assertNull("NOVA continua nulo para UI exibir 'Não informada'", resultRef.get().getNovaGroup());
    }

    @Test
    public void cascadeFailureOrTimeoutStillDeliversBaseProductAndUsesPartialCache() {
        // Produto sem nutrientes e sem tags -> dispara busca textual lenta quando crítico falta
        ProductResponseDto partialWithoutNutrients = gson.fromJson(
                "{\"status\": 1, \"product\": {" +
                        "\"code\": \"7891000222333\"," +
                        "\"product_name\": \"Produto Sem Tabela\"," +
                        "\"brands\": \"Marca Teste\"" +
                        "}}",
                ProductResponseDto.class);

        AtomicInteger getProductCalls = new AtomicInteger(0);
        AtomicInteger legacyCalls = new AtomicInteger(0);
        AtomicReference<Produto> resultRef = new AtomicReference<>();
        AtomicBoolean errorCalled = new AtomicBoolean(false);

        OpenFoodFactsApi fakeApi = new OpenFoodFactsApi() {
            @Override
            public Call<ProductResponseDto> getProduct(String barcode, String fields) {
                getProductCalls.incrementAndGet();
                return new SyncCall<>(partialWithoutNutrients);
            }

            @Override
            public Call<ProductSearchResponseDto> searchProducts(String searchTerms, int searchSimple, String action, int json, String fields, int pageSize) {
                legacyCalls.incrementAndGet();
                return new FailingCall<>(new IOException("Timeout na busca em cascata"));
            }

            @Override
            public Call<ProductSearchResponseDto> searchProductsV2(String categoriesTags, String brandsTags, String sortBy, String fields, int pageSize) {
                return new FailingCall<>(new IOException("Timeout v2"));
            }
        };

        ProductRepositoryImpl repo = new ProductRepositoryImpl(fakeApi);
        ProductCallback callback = new ProductCallback() {
            @Override
            public void onSuccess(Produto produto) {
                resultRef.set(produto);
            }

            @Override
            public void onNotFound(String barcode) {}

            @Override
            public void onError(String errorMessage) {
                errorCalled.set(true);
            }
        };

        repo.getProductByBarcode("7891000222333", callback);

        assertFalse("Timeout na cascata não deve gerar onError quando o produto base já existe", errorCalled.get());
        assertNotNull("Deve entregar o produto base com campos nulos para 'Não informada'", resultRef.get());
        assertEquals(1, getProductCalls.get());
        assertEquals(1, legacyCalls.get());
        assertNull("MEMORY_CACHE L1 principal não deve ser poluído com produto sem nutrientes",
                ProductRepositoryImpl.getFromCache("7891000222333"));
        assertTrue("Cache temporário de cascata esgotada deve evitar repetir buscas imediatas",
                repo.hasCachedProduct("7891000222333"));

        // Segunda leitura imediata do mesmo código não deve bater na rede novamente
        resultRef.set(null);
        repo.getProductByBarcode("7891000222333", callback);
        assertNotNull(resultRef.get());
        assertEquals("Segunda leitura deve ser atendida pelo cache temporário", 1, getProductCalls.get());
        assertEquals(1, legacyCalls.get());
    }

    @Test
    public void zeroBudgetSkipsCascadeImmediatelyAndDeliversPartialProduct() {
        ProductResponseDto partialDto = gson.fromJson(
                "{\"status\": 1, \"product\": {\"code\": \"7891000999888\", \"product_name\": \"Produto Rápido\"}}",
                ProductResponseDto.class);

        AtomicInteger searchCalls = new AtomicInteger(0);
        AtomicReference<Produto> resultRef = new AtomicReference<>();

        OpenFoodFactsApi fakeApi = new OpenFoodFactsApi() {
            @Override
            public Call<ProductResponseDto> getProduct(String barcode, String fields) {
                return new SyncCall<>(partialDto);
            }

            @Override
            public Call<ProductSearchResponseDto> searchProducts(String searchTerms, int searchSimple, String action, int json, String fields, int pageSize) {
                searchCalls.incrementAndGet();
                return new SyncCall<>(new ProductSearchResponseDto());
            }

            @Override
            public Call<ProductSearchResponseDto> searchProductsV2(String categoriesTags, String brandsTags, String sortBy, String fields, int pageSize) {
                searchCalls.incrementAndGet();
                return new SyncCall<>(new ProductSearchResponseDto());
            }
        };

        ProductRepositoryImpl repo = new ProductRepositoryImpl(fakeApi, Runnable::run, Runnable::run, 0L);
        repo.getProductByBarcode("7891000999888", new ProductCallback() {
            @Override
            public void onSuccess(Produto produto) {
                resultRef.set(produto);
            }

            @Override
            public void onNotFound(String barcode) {}

            @Override
            public void onError(String errorMessage) {}
        });

        assertEquals("Com orçamento 0ms nenhuma busca extra deve ser disparada", 0, searchCalls.get());
        assertNotNull(resultRef.get());
        assertEquals("Produto Rápido", resultRef.get().getNome());
    }

    @Test
    public void cocaCola200mlRetrievesNutriScoreFromBrandFallbackWhenCategoryIsMissingOrLocal() {
        // Caso real observado no OFF Brasil: Coca-Cola 200ml com nome e açúcar cadastrados,
        // nutriscore_grade "unknown", brands_tags com maiúsculas e categories_tags ausente.
        ProductResponseDto coca200ml = gson.fromJson(
                "{\"status\": 1, \"product\": {" +
                        "\"code\": \"7894900010534\"," +
                        "\"product_name\": \"Refrigerante Coca-Cola Original 200ml\"," +
                        "\"brands\": \"Coca-Cola\"," +
                        "\"brands_tags\": [\"Coca-Cola\"]," +
                        "\"nutriscore_grade\": \"unknown\"," +
                        "\"quantity\": \"200ml\"," +
                        "\"nutriments\": {\"energy-kcal_100g\": 42.5, \"sugars_100g\": 10.5}" +
                        "}}",
                ProductResponseDto.class);

        ProductSearchResponseDto canonicalSearchResponse = gson.fromJson(
                "{\"products\": [" +
                        "{\"code\": \"7894900010015\", \"product_name\": \"Coca Cola LT 350ml\", " +
                        "\"brands\": \"Coca-Cola\", \"nutriscore_grade\": \"e\", \"nova_group\": \"4\", " +
                        "\"quantity\": \"350 ml\"}" +
                        "]}",
                ProductSearchResponseDto.class);

        AtomicReference<String> capturedBrandTag = new AtomicReference<>();
        AtomicReference<String> capturedCategoryTag = new AtomicReference<>("UNSET");
        AtomicReference<Produto> resultRef = new AtomicReference<>();

        OpenFoodFactsApi fakeApi = new OpenFoodFactsApi() {
            @Override
            public Call<ProductResponseDto> getProduct(String barcode, String fields) {
                return new SyncCall<>(coca200ml);
            }

            @Override
            public Call<ProductSearchResponseDto> searchProducts(String searchTerms, int searchSimple, String action, int json, String fields, int pageSize) {
                return new SyncCall<>(new ProductSearchResponseDto());
            }

            @Override
            public Call<ProductSearchResponseDto> searchProductsV2(String categoriesTags, String brandsTags, String sortBy, String fields, int pageSize) {
                capturedCategoryTag.set(categoriesTags);
                capturedBrandTag.set(brandsTags);
                return new SyncCall<>(canonicalSearchResponse);
            }
        };

        ProductRepositoryImpl repo = new ProductRepositoryImpl(fakeApi);
        repo.getProductByBarcode("7894900010534", new ProductCallback() {
            @Override
            public void onSuccess(Produto produto) {
                resultRef.set(produto);
            }

            @Override
            public void onNotFound(String barcode) {}

            @Override
            public void onError(String errorMessage) {}
        });

        assertNull("Sem categories_tags deve buscar na v2 apenas por marca", capturedCategoryTag.get());
        assertEquals("Tag de marca deve ser normalizada em minúsculas", "coca-cola", capturedBrandTag.get());
        assertNotNull(resultRef.get());
        assertEquals("Deve recuperar Nutri-Score E do irmão canônico", "E", resultRef.get().getNutriScore());
        assertEquals("Deve recuperar NOVA 4 do irmão canônico", "4", resultRef.get().getNovaGroup());
    }

    private static class FailingCall<T> implements Call<T> {
        private final Throwable error;
        private boolean executed = false;
        private boolean canceled = false;

        FailingCall(Throwable error) {
            this.error = error;
        }

        @Override
        public Response<T> execute() {
            executed = true;
            throw new RuntimeException(error);
        }

        @Override
        public void enqueue(Callback<T> callback) {
            executed = true;
            callback.onFailure(this, error);
        }

        @Override
        public boolean isExecuted() { return executed; }

        @Override
        public void cancel() { canceled = true; }

        @Override
        public boolean isCanceled() { return canceled; }

        @Override
        public Call<T> clone() { return new FailingCall<>(error); }

        @Override
        public Request request() { return new Request.Builder().url("https://world.openfoodfacts.org/").build(); }

        @Override
        public Timeout timeout() { return Timeout.NONE; }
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

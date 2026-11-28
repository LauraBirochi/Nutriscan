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
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.ResponseBody;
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
    public void nameOnlyProductWithoutNutrientsOrClassificationsTriggersOnNotFound() {
        ProductResponseDto nameOnlyResponse = gson.fromJson(
                "{\"status\": 1, \"product\": {" +
                        "\"code\": \"7899999888877\"," +
                        "\"product_name\": \"Produto Apenas Com Nome\"," +
                        "\"brands\": \"Marca Isolada\"," +
                        "\"nutriscore_grade\": \"unknown\"," +
                        "\"nutriments\": {}" +
                        "}}",
                ProductResponseDto.class);

        OpenFoodFactsApi fakeApi = new OpenFoodFactsApi() {
            @Override
            public Call<ProductResponseDto> getProduct(String barcode, String fields) {
                return new SyncCall<>(nameOnlyResponse);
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
        AtomicReference<String> notFoundBarcode = new AtomicReference<>();

        repo.getProductByBarcode("7899999888877", new ProductCallback() {
            @Override
            public void onSuccess(Produto produto) {
                successCalled.set(true);
            }

            @Override
            public void onNotFound(String barcode) {
                notFoundBarcode.set(barcode);
            }

            @Override
            public void onError(String errorMessage) {}
        });

        assertFalse("Produto sem nutrientes e sem classificações não deve disparar onSuccess mesmo tendo nome",
                successCalled.get());
        assertEquals("7899999888877", notFoundBarcode.get());
        assertFalse("Produto rejeitado não deve ficar em cache", repo.hasCachedProduct("7899999888877"));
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
        // Produto com NOVA 4 mas sem nutrientes -> dispara cascata quando crítico falta e entrega parcial pois tem classificação
        ProductResponseDto partialWithoutNutrients = gson.fromJson(
                "{\"status\": 1, \"product\": {" +
                        "\"code\": \"7891000222333\"," +
                        "\"product_name\": \"Produto Sem Tabela\"," +
                        "\"brands\": \"Marca Teste\"," +
                        "\"nova_group\": \"4\"" +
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
        assertFalse("Falha de rede na cascata não deve poluir o EXHAUSTED_CASCADE_CACHE, permitindo novas tentativas",
                repo.hasCachedProduct("7891000222333"));

        // Quando a cascata responde com HTTP 200 (sem irmãos válidos), aí sim deve gravar no cache temporário
        OpenFoodFactsApi empty200Api = new OpenFoodFactsApi() {
            @Override
            public Call<ProductResponseDto> getProduct(String barcode, String fields) {
                getProductCalls.incrementAndGet();
                return new SyncCall<>(partialWithoutNutrients);
            }

            @Override
            public Call<ProductSearchResponseDto> searchProducts(String searchTerms, int searchSimple, String action, int json, String fields, int pageSize) {
                legacyCalls.incrementAndGet();
                return new SyncCall<>(new ProductSearchResponseDto());
            }

            @Override
            public Call<ProductSearchResponseDto> searchProductsV2(String categoriesTags, String brandsTags, String sortBy, String fields, int pageSize) {
                return new SyncCall<>(new ProductSearchResponseDto());
            }
        };

        ProductRepositoryImpl repoWith200 = new ProductRepositoryImpl(empty200Api);
        resultRef.set(null);
        repoWith200.getProductByBarcode("7891000222333", callback);
        assertNotNull(resultRef.get());
        assertEquals(2, getProductCalls.get());
        assertTrue("Cache temporário de cascata esgotada com HTTP 200 deve evitar repetir buscas imediatas",
                repoWith200.hasCachedProduct("7891000222333"));

        // Leitura subsequente após cascata HTTP 200 vazia não deve bater na rede novamente
        resultRef.set(null);
        repoWith200.getProductByBarcode("7891000222333", callback);
        assertNotNull(resultRef.get());
        assertEquals("Leitura seguinte após HTTP 200 vazio deve ser atendida pelo cache temporário", 2, getProductCalls.get());
    }

    @Test
    public void v2Http503AdvancesToLegacySearchAndDoesNotPolluteCacheWhenLegacyAlsoReturns503() {
        ProductResponseDto scannedBaconzitos = gson.fromJson(
                "{\"status\": 1, \"product\": {" +
                        "\"code\": \"7892840822774\"," +
                        "\"product_name\": \"Baconzitos\"," +
                        "\"brands\": \"Elma Chips\"," +
                        "\"brands_tags\": [\"Elma Chips\"]," +
                        "\"nova_group\": \"4\"" +
                        "}}",
                ProductResponseDto.class);

        AtomicInteger v2Calls = new AtomicInteger(0);
        AtomicInteger legacyCalls = new AtomicInteger(0);
        AtomicReference<Produto> resultRef = new AtomicReference<>();

        OpenFoodFactsApi http503Api = new OpenFoodFactsApi() {
            @Override
            public Call<ProductResponseDto> getProduct(String barcode, String fields) {
                return new SyncCall<>(scannedBaconzitos);
            }

            @Override
            public Call<ProductSearchResponseDto> searchProducts(String searchTerms, int searchSimple, String action, int json, String fields, int pageSize) {
                legacyCalls.incrementAndGet();
                return new HttpErrorCall<>(503);
            }

            @Override
            public Call<ProductSearchResponseDto> searchProductsV2(String categoriesTags, String brandsTags, String sortBy, String fields, int pageSize) {
                v2Calls.incrementAndGet();
                return new HttpErrorCall<>(503);
            }
        };

        ProductRepositoryImpl repo = new ProductRepositoryImpl(http503Api);
        repo.getProductByBarcode("7892840822774", new ProductCallback() {
            @Override
            public void onSuccess(Produto produto) {
                resultRef.set(produto);
            }

            @Override
            public void onNotFound(String barcode) {}

            @Override
            public void onError(String errorMessage) {}
        });

        assertEquals("Deve tentar a busca v2 pela marca slugificada", 1, v2Calls.get());
        assertEquals("Quando v2 retorna HTTP 503, deve avançar para o fallback de busca por termo", 1, legacyCalls.get());
        assertNotNull("Deve entregar o produto parcial caso possua classificação válida", resultRef.get());
        assertFalse("Resposta HTTP 503 não deve poluir o EXHAUSTED_CASCADE_CACHE",
                repo.hasCachedProduct("7892840822774"));
    }

    @Test
    public void zeroBudgetSkipsCascadeImmediatelyAndDeliversPartialProduct() {
        ProductResponseDto partialDto = gson.fromJson(
                "{\"status\": 1, \"product\": {\"code\": \"7891000999888\", \"product_name\": \"Produto Rápido\", \"nova_group\": \"3\"}}",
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

    @Test
    public void baconzitosCascadeFindsCompleteSiblingWithMultiWordBrandTag() {
        ProductResponseDto scannedBaconzitos = gson.fromJson(
                "{\"status\": 1, \"product\": {" +
                        "\"code\": \"7892840822774\"," +
                        "\"product_name\": \"Baconzitos\"," +
                        "\"brands\": \"Elma Chips\"," +
                        "\"brands_tags\": [\"Elma Chips\"]" +
                        "}}",
                ProductResponseDto.class);

        ProductSearchResponseDto elmaChipsCatalog = gson.fromJson(
                "{\"products\": [" +
                        "{\"code\": \"7892840000001\", \"product_name\": \"Ovinhos Amendoim 160g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"d\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 520.0, \"sugars_100g\": 4.0, \"fat_100g\": 30.0, \"saturated-fat_100g\": 6.0, \"sodium_100g\": 0.65}}," +
                        "{\"code\": \"7892840000002\", \"product_name\": \"Cheetos Requeijao 140g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"d\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 480.0, \"sugars_100g\": 2.0, \"fat_100g\": 22.0, \"saturated-fat_100g\": 4.0, \"sodium_100g\": 0.58}}," +
                        "{\"code\": \"7892840000003\", \"product_name\": \"Fandangos Queijo 140g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"c\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 440.0, \"sugars_100g\": 1.0, \"fat_100g\": 14.0, \"saturated-fat_100g\": 2.5, \"sodium_100g\": 0.52}}," +
                        "{\"code\": \"7892840000004\", \"product_name\": \"Fandangos Presunto 140g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"c\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 442.0, \"sugars_100g\": 1.0, \"fat_100g\": 14.2, \"saturated-fat_100g\": 2.6, \"sodium_100g\": 0.55}}," +
                        "{\"code\": \"7892840000005\", \"product_name\": \"Doritos Queijo Nacho 140g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"d\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 496.0, \"sugars_100g\": 2.5, \"fat_100g\": 25.0, \"saturated-fat_100g\": 3.8, \"sodium_100g\": 0.59}}," +
                        "{\"code\": \"7892840000006\", \"product_name\": \"Ruffles Original 92g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"d\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 540.0, \"sugars_100g\": 0.5, \"fat_100g\": 35.0, \"saturated-fat_100g\": 15.0, \"sodium_100g\": 0.51}}," +
                        "{\"code\": \"7892840255442\", \"product_name\": \"Baconzitos 42g\", \"brands\": \"Elma Chips\", \"brands_tags\": [\"elma-chips\"], \"categories_tags\": [\"en:puffed-salty-snacks\"], \"quantity\": \"42g\", \"nutriscore_grade\": \"e\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 492.0, \"sugars_100g\": 0.0, \"fat_100g\": 26.8, \"saturated-fat_100g\": 12.4, \"sodium_100g\": 1.072}}," +
                        "{\"code\": \"7892840000008\", \"product_name\": \"Stiksy Salgadinho Trigo 90g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"d\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 410.0, \"sugars_100g\": 3.0, \"fat_100g\": 8.0, \"saturated-fat_100g\": 1.5, \"sodium_100g\": 0.90}}," +
                        "{\"code\": \"7892840000009\", \"product_name\": \"Cebolitos 110g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"d\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 488.0, \"sugars_100g\": 2.0, \"fat_100g\": 24.0, \"saturated-fat_100g\": 4.2, \"sodium_100g\": 0.68}}," +
                        "{\"code\": \"7892840000010\", \"product_name\": \"Pingo d Ouro Bacon 90g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"e\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 470.0, \"sugars_100g\": 1.5, \"fat_100g\": 21.0, \"saturated-fat_100g\": 9.5, \"sodium_100g\": 0.88}}," +
                        "{\"code\": \"7892840000011\", \"product_name\": \"Sensacoes Peito de Peru 80g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"d\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 510.0, \"sugars_100g\": 3.0, \"fat_100g\": 29.0, \"saturated-fat_100g\": 4.5, \"sodium_100g\": 0.54}}," +
                        "{\"code\": \"7892840000012\", \"product_name\": \"Doritos Sweet Chili Picante 140g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"d\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 490.0, \"sugars_100g\": 5.0, \"fat_100g\": 24.0, \"saturated-fat_100g\": 3.5, \"sodium_100g\": 0.62}}," +
                        "{\"code\": \"7892840000013\", \"product_name\": \"Batata Palha Tradicional 120g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"d\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 550.0, \"sugars_100g\": 0.5, \"fat_100g\": 36.0, \"saturated-fat_100g\": 16.0, \"sodium_100g\": 0.45}}," +
                        "{\"code\": \"7892840000014\", \"product_name\": \"Cheetos Bola Queijo Suico 140g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"d\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 485.0, \"sugars_100g\": 2.2, \"fat_100g\": 23.0, \"saturated-fat_100g\": 4.1, \"sodium_100g\": 0.60}}," +
                        "{\"code\": \"7892840000015\", \"product_name\": \"Ruffles Churrasco 92g\", \"brands\": \"Elma Chips\", \"nutriscore_grade\": \"d\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 535.0, \"sugars_100g\": 1.8, \"fat_100g\": 34.0, \"saturated-fat_100g\": 14.5, \"sodium_100g\": 0.57}}" +
                        "]}",
                ProductSearchResponseDto.class);

        AtomicReference<String> capturedBrandTag = new AtomicReference<>();
        AtomicReference<String> capturedCategoryTag = new AtomicReference<>("UNSET");
        AtomicInteger legacyCalls = new AtomicInteger(0);
        AtomicReference<Produto> resultRef = new AtomicReference<>();

        OpenFoodFactsApi fakeApi = new OpenFoodFactsApi() {
            @Override
            public Call<ProductResponseDto> getProduct(String barcode, String fields) {
                return new SyncCall<>(scannedBaconzitos);
            }

            @Override
            public Call<ProductSearchResponseDto> searchProducts(String searchTerms, int searchSimple, String action, int json, String fields, int pageSize) {
                legacyCalls.incrementAndGet();
                return new SyncCall<>(new ProductSearchResponseDto());
            }

            @Override
            public Call<ProductSearchResponseDto> searchProductsV2(String categoriesTags, String brandsTags, String sortBy, String fields, int pageSize) {
                capturedCategoryTag.set(categoriesTags);
                capturedBrandTag.set(brandsTags);
                return new SyncCall<>(elmaChipsCatalog);
            }
        };

        ProductRepositoryImpl repo = new ProductRepositoryImpl(fakeApi);
        repo.getProductByBarcode("7892840822774", new ProductCallback() {
            @Override
            public void onSuccess(Produto produto) {
                resultRef.set(produto);
            }

            @Override
            public void onNotFound(String barcode) {}

            @Override
            public void onError(String errorMessage) {}
        });

        assertNull("Sem categorias no produto base, categoriesTags deve ser null", capturedCategoryTag.get());
        assertEquals("Tag de marca composta deve ser slugificada com hífen", "elma-chips", capturedBrandTag.get());
        assertEquals("Não deve recorrer ao endpoint legado /cgi/search.pl quando v2 resolve o irmão", 0, legacyCalls.get());

        Produto result = resultRef.get();
        assertNotNull(result);
        assertEquals("Baconzitos", result.getNome());
        assertEquals("E", result.getNutriScore());
        assertEquals("4", result.getNovaGroup());
        assertTrue(result.hasDadosNutricionais());
        assertEquals(492.0, result.getNutrientes().getValorEnergeticoKcal(), 0.01);
        assertEquals(12.4, result.getNutrientes().getGordurasSaturadasG(), 0.01);
        assertEquals(1072.0, result.getNutrientes().getSodioMg(), 0.01);
    }

    @Test
    public void isCompatibleSiblingRejectsDifferentSnackFlavorsAndPackageStopwords() {
        ProductDto fandangosQueijo = gson.fromJson(
                "{\"product_name\": \"Salgadinho Fandangos Queijo Pacote 140g\", \"brands\": \"Elma Chips\"}",
                ProductDto.class);
        ProductDto fandangosPresunto = gson.fromJson(
                "{\"product_name\": \"Salgadinho Fandangos Presunto Pacote 140g\", \"brands\": \"Elma Chips\"}",
                ProductDto.class);
        assertFalse("Sabores divergentes (Queijo vs Presunto) devem ser rejeitados mesmo na mesma linha Fandangos",
                ProductRepositoryImpl.isCompatibleSibling(fandangosQueijo, fandangosPresunto));

        ProductDto cheetosPackage = gson.fromJson(
                "{\"product_name\": \"Cheetos Lua Pacote 140g\", \"brands\": \"Elma Chips\"}",
                ProductDto.class);
        ProductDto rufflesPackage = gson.fromJson(
                "{\"product_name\": \"Ruffles Original Pacote 140g\", \"brands\": \"Elma Chips\"}",
                ProductDto.class);
        assertFalse("Produtos distintos que compartilham apenas 'Pacote 140g' devem ser rejeitados",
                ProductRepositoryImpl.isCompatibleSibling(cheetosPackage, rufflesPackage));
    }

    @Test
    public void cascadeQueriesCategoryInV2WhenBrandIsMissingOnScannedProduct() {
        ProductResponseDto baconzitosWithoutBrand = gson.fromJson(
                "{\"status\": 1, \"product\": {" +
                        "\"code\": \"7892840823450\"," +
                        "\"product_name\": \"Baconzitos\"," +
                        "\"categories_tags\": [\"pt:Puffed wheat snacks\"]" +
                        "}}",
                ProductResponseDto.class);

        ProductSearchResponseDto categorySearchResponse = gson.fromJson(
                "{\"products\": [" +
                        "{\"code\": \"7892840255442\", \"product_name\": \"Baconzitos 42g\", \"brands\": \"Elma Chips\", \"brands_tags\": [\"Elma Chips\"], \"quantity\": \"42g\", \"nutriscore_grade\": \"e\", \"nova_group\": \"4\", \"nutriments\": {\"energy-kcal_100g\": 492.0, \"sugars_100g\": 0.0, \"fat_100g\": 26.8, \"saturated-fat_100g\": 12.4, \"sodium_100g\": 1.072}}" +
                        "]}",
                ProductSearchResponseDto.class);

        AtomicReference<String> capturedCategoryTag = new AtomicReference<>();
        AtomicReference<String> capturedBrandTag = new AtomicReference<>("UNSET");
        AtomicInteger legacyCalls = new AtomicInteger(0);
        AtomicReference<Produto> resultRef = new AtomicReference<>();

        OpenFoodFactsApi fakeApi = new OpenFoodFactsApi() {
            @Override
            public Call<ProductResponseDto> getProduct(String barcode, String fields) {
                return new SyncCall<>(baconzitosWithoutBrand);
            }

            @Override
            public Call<ProductSearchResponseDto> searchProducts(String searchTerms, int searchSimple, String action, int json, String fields, int pageSize) {
                legacyCalls.incrementAndGet();
                return new SyncCall<>(new ProductSearchResponseDto());
            }

            @Override
            public Call<ProductSearchResponseDto> searchProductsV2(String categoriesTags, String brandsTags, String sortBy, String fields, int pageSize) {
                capturedCategoryTag.set(categoriesTags);
                capturedBrandTag.set(brandsTags);
                return new SyncCall<>(categorySearchResponse);
            }
        };

        ProductRepositoryImpl repo = new ProductRepositoryImpl(fakeApi);
        repo.getProductByBarcode("7892840823450", new ProductCallback() {
            @Override
            public void onSuccess(Produto produto) {
                resultRef.set(produto);
            }

            @Override
            public void onNotFound(String barcode) {}

            @Override
            public void onError(String errorMessage) {}
        });

        assertEquals("Tag de categoria local deve ser slugificada com hífen e minúsculas",
                "pt:puffed-wheat-snacks", capturedCategoryTag.get());
        assertNull("Quando produto base não possui marca, deve consultar v2 por categoria com brandsTags null",
                capturedBrandTag.get());
        assertEquals("Não deve acionar /cgi/search.pl quando v2 por categoria resolve o produto", 0, legacyCalls.get());
        assertNotNull(resultRef.get());
        assertEquals("Elma Chips", resultRef.get().getMarca());
        assertEquals("E", resultRef.get().getNutriScore());
        assertEquals("4", resultRef.get().getNovaGroup());
    }

    private static class HttpErrorCall<T> implements Call<T> {
        private final int statusCode;
        private boolean executed = false;
        private boolean canceled = false;

        HttpErrorCall(int statusCode) {
            this.statusCode = statusCode;
        }

        @Override
        public Response<T> execute() {
            executed = true;
            return Response.error(
                    statusCode,
                    ResponseBody.create("Service Unavailable", MediaType.parse("text/plain"))
            );
        }

        @Override
        public void enqueue(Callback<T> callback) {
            executed = true;
            callback.onResponse(this, execute());
        }

        @Override
        public boolean isExecuted() { return executed; }

        @Override
        public void cancel() { canceled = true; }

        @Override
        public boolean isCanceled() { return canceled; }

        @Override
        public Call<T> clone() { return new HttpErrorCall<>(statusCode); }

        @Override
        public Request request() { return new Request.Builder().url("https://world.openfoodfacts.org/").build(); }

        @Override
        public Timeout timeout() { return Timeout.NONE; }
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

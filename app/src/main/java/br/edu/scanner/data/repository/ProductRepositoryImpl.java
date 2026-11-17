package br.edu.scanner.data.repository;

import android.util.Log;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import br.edu.scanner.data.api.ApiClient;
import br.edu.scanner.data.api.OpenFoodFactsApi;
import br.edu.scanner.data.dto.NutrimentsDto;
import br.edu.scanner.data.dto.ProductDto;
import br.edu.scanner.data.dto.ProductResponseDto;
import br.edu.scanner.data.dto.ProductSearchResponseDto;
import br.edu.scanner.data.mapper.ProductMapper;
import br.edu.scanner.model.Produto;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Implementação do repositório de produtos com tolerância a falhas, cache em memória L1,
 * suporte dual EAN-13 / UPC-A e reconsulta em cascata (Smart Sibling Fallback).
 */
public class ProductRepositoryImpl implements ProductRepository {

    private static final String TAG = "ProductRepository";

    private static final String REQUEST_FIELDS =
            "code,product_name,product_name_pt,product_name_en,product_name_es," +
            "generic_name,generic_name_pt,generic_name_en,brands,brands_tags,image_url,image_front_url," +
            "image_nutrition_url,nutrient_levels," +
            "categories,categories_tags,quantity,serving_size,serving_quantity," +
            "nutrition_data_per,nutrition_data_prepared_per,nutriscore_grade,nova_group,nutriments," +
            "ingredients_text,ingredients_text_pt,ingredients_text_es,ingredients_text_en";

    private static final Set<String> STOPWORDS = new HashSet<>(Arrays.asList(
            "com", "sem", "para", "por", "das", "dos", "the", "and", "with", "for", "sabor", "tipo", "marca"
    ));

    // P-04: Cache L1 em memória (LRU) thread-safe e desacoplado de APIs nativas do Android (Clean Architecture)
    private static final int MEMORY_CACHE_SIZE = 50;
    private static final java.util.Map<String, Produto> MEMORY_CACHE =
            Collections.synchronizedMap(new java.util.LinkedHashMap<String, Produto>(MEMORY_CACHE_SIZE, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<String, Produto> eldest) {
                    return size() > MEMORY_CACHE_SIZE;
                }
            });

    private static volatile ProductRepositoryImpl sInstance;

    // P-06: Controle de requisições ativas para cancelamento no ciclo de vida
    private final List<Call<?>> activeCalls = new CopyOnWriteArrayList<>();

    private final OpenFoodFactsApi api;

    private ProductRepositoryImpl() {
        this(ApiClient.getApi());
    }

    public ProductRepositoryImpl(OpenFoodFactsApi api) {
        this.api = api;
    }

    public static ProductRepositoryImpl getInstance() {
        if (sInstance == null) {
            synchronized (ProductRepositoryImpl.class) {
                if (sInstance == null) {
                    sInstance = new ProductRepositoryImpl();
                }
            }
        }
        return sInstance;
    }

    public static Produto getFromCache(String barcode) {
        if (barcode == null) return null;
        return MEMORY_CACHE.get(barcode);
    }

    public static void clearCache() {
        MEMORY_CACHE.clear();
    }

    @Override
    public boolean hasCachedProduct(String barcode) {
        return findCachedProduct(barcode) != null;
    }

    private static Produto findCachedProduct(String barcode) {
        if (barcode == null) return null;
        String sanitizedBarcode = barcode.trim();
        if (sanitizedBarcode.isEmpty()) return null;

        Produto cached = MEMORY_CACHE.get(sanitizedBarcode);
        if (cached == null && sanitizedBarcode.length() == 12) {
            cached = MEMORY_CACHE.get("0" + sanitizedBarcode);
        } else if (cached == null && sanitizedBarcode.length() == 13 && sanitizedBarcode.startsWith("0")) {
            cached = MEMORY_CACHE.get(sanitizedBarcode.substring(1));
        }
        return cached;
    }

    @Override
    public void getProductByBarcode(String barcode, ProductCallback callback) {
        if (barcode == null || barcode.trim().isEmpty()) {
            if (callback != null) {
                callback.onError("Código de barras inválido ou vazio.");
            }
            return;
        }

        String sanitizedBarcode = barcode.trim();

        // P-04: Verificação no Cache L1 de memória (zero latência de rede)
        Produto cached = findCachedProduct(sanitizedBarcode);

        if (cached != null) {
            Log.d(TAG, "Cache L1 HIT para [" + sanitizedBarcode + "]");
            if (callback != null) {
                callback.onSuccess(cached);
            }
            return;
        }

        // P-03: Predição de normalização de código (Fast-path):
        // Códigos UPC-A (12 dígitos) são armazenados no OFF predominantemente no padrão EAN-13 com '0' na frente.
        String primaryBarcode;
        String fallbackBarcode;

        if (sanitizedBarcode.length() == 12) {
            primaryBarcode = "0" + sanitizedBarcode;
            fallbackBarcode = sanitizedBarcode;
        } else if (sanitizedBarcode.length() == 13 && sanitizedBarcode.startsWith("0")) {
            primaryBarcode = sanitizedBarcode;
            fallbackBarcode = sanitizedBarcode.substring(1);
        } else {
            primaryBarcode = sanitizedBarcode;
            fallbackBarcode = null;
        }

        fetchProductWithFallback(sanitizedBarcode, primaryBarcode, fallbackBarcode, callback);
    }

    @Override
    public void cancelPendingRequests() {
        for (Call<?> call : activeCalls) {
            if (!call.isCanceled()) {
                call.cancel();
            }
        }
        activeCalls.clear();
    }

    private void fetchProductWithFallback(
            String originalBarcode,
            String currentBarcode,
            String fallbackBarcode,
            ProductCallback callback
    ) {
        Call<ProductResponseDto> call = api.getProduct(currentBarcode, REQUEST_FIELDS);
        activeCalls.add(call);

        call.enqueue(new Callback<ProductResponseDto>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProductResponseDto> call,
                    @NonNull Response<ProductResponseDto> response
            ) {
                activeCalls.remove(call);
                if (callback == null) return;
                if (call.isCanceled()) return;

                if (response.isSuccessful() && response.body() != null && response.body().isFound()) {
                    ProductDto productDto = response.body().getProduct();
                    Log.i(TAG, "OFF Resposta para [" + currentBarcode + "]: nome='" + productDto.getProductName() +
                            "', marca='" + productDto.getBrands() + "', categorias='" + productDto.getCategories() +
                            "', isFullyClassified=" + productDto.isFullyClassified());

                    // Se faltar classificação completa (ANVISA, Nutri-Score, NOVA, nome ou contexto), tenta enriquecer com reconsulta em cascata
                    if (!productDto.isFullyClassified()) {
                        Log.i(TAG, "Produto [" + currentBarcode + "] sem classificação completa. Acionando reconsulta em cascata...");
                        trySmartSiblingFallback(originalBarcode, currentBarcode, fallbackBarcode, productDto, callback);
                    } else {
                        deliverSuccess(originalBarcode, currentBarcode, fallbackBarcode, productDto, callback);
                    }
                } else if (fallbackBarcode != null) {
                    Log.i(TAG, "Produto não encontrado para [" + currentBarcode + "]. Tentando fallback [" + fallbackBarcode + "]");
                    fetchProductWithFallback(originalBarcode, fallbackBarcode, null, callback);
                } else if (response.code() == 404 || (response.body() != null && !response.body().isFound())) {
                    Log.w(TAG, "Produto 404/Não Encontrado para [" + currentBarcode + "]");
                    callback.onNotFound(originalBarcode);
                } else {
                    Log.e(TAG, "Erro HTTP " + response.code() + " para [" + currentBarcode + "]");
                    callback.onError("Erro na resposta do servidor (HTTP " + response.code() + ").");
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<ProductResponseDto> call,
                    @NonNull Throwable t
            ) {
                activeCalls.remove(call);
                if (callback == null) return;

                if (call.isCanceled()) {
                    Log.d(TAG, "Requisição cancelada para [" + currentBarcode + "]");
                    return;
                }

                if (fallbackBarcode != null) {
                    Log.w(TAG, "Falha de rede para [" + currentBarcode + "]. Tentando fallback [" + fallbackBarcode + "]");
                    fetchProductWithFallback(originalBarcode, fallbackBarcode, null, callback);
                    return;
                }

                Log.e(TAG, "Erro na chamada da API para o código [" + currentBarcode + "]: " + t.getMessage(), t);

                if (t instanceof IOException) {
                    callback.onError("Falha de conexão: " + (t.getMessage() != null ? t.getMessage() : "Verifique sua rede."));
                } else {
                    callback.onError("Erro ao processar dados: " + t.getMessage());
                }
            }
        });
    }

    /**
     * Reconsulta em Cascata (Smart Sibling Fallback):
     * Busca no catálogo do Open Food Facts outros registros do mesmo produto (irmãos canônicos)
     * para herdar tabela nutricional e atributos completos quando o código escaneado estiver incompleto.
     * Utiliza a API v2 estruturada como caminho preferencial quando há tags de categoria e marca,
     * com fallback automático para a busca textual legada (cgi/search.pl).
     */
    private void trySmartSiblingFallback(
            String originalBarcode,
            String currentBarcode,
            String fallbackBarcode,
            ProductDto baseProduct,
            ProductCallback callback
    ) {
        String brandTag = extractFirstTag(baseProduct.getBrandsTags());
        String categoryTag = extractLastSpecificTag(baseProduct.getCategoriesTags());
        String searchTerm = buildSearchTerm(baseProduct);

        if (brandTag != null && categoryTag != null) {
            executeV2SiblingSearch(originalBarcode, currentBarcode, fallbackBarcode, baseProduct,
                    categoryTag, brandTag, searchTerm, true, callback);
            return;
        }

        if (searchTerm == null || searchTerm.trim().isEmpty()) {
            Log.w(TAG, "Cascata abortada: nenhum termo de busca pôde ser extraído do produto base.");
            deliverSuccess(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, callback);
            return;
        }

        executeLegacySiblingSearch(originalBarcode, currentBarcode, fallbackBarcode, baseProduct,
                searchTerm, categoryTag, brandTag, callback);
    }

    private void executeV2SiblingSearch(
            String originalBarcode,
            String currentBarcode,
            String fallbackBarcode,
            ProductDto baseProduct,
            String categoryTag,
            String brandTag,
            String fallbackSearchTerm,
            boolean allowLegacyFallback,
            ProductCallback callback
    ) {
        Log.i(TAG, "Executando reconsulta v2 para [" + currentBarcode + "] (cat=" + categoryTag + ", brand=" + brandTag + ")");
        Call<ProductSearchResponseDto> searchCall = api.searchProductsV2(
                categoryTag,
                brandTag,
                REQUEST_FIELDS,
                25
        );
        activeCalls.add(searchCall);

        searchCall.enqueue(new Callback<ProductSearchResponseDto>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProductSearchResponseDto> call,
                    @NonNull Response<ProductSearchResponseDto> response
            ) {
                activeCalls.remove(call);
                if (call.isCanceled()) return;

                boolean mergedAny = false;
                if (response.isSuccessful() && response.body() != null && response.body().getProducts() != null) {
                    mergedAny = mergeCompatibleSiblings(baseProduct, response.body().getProducts());
                }

                if ((!mergedAny || !baseProduct.isFullyClassified())
                        && allowLegacyFallback
                        && fallbackSearchTerm != null
                        && !fallbackSearchTerm.trim().isEmpty()) {
                    executeLegacySiblingSearch(originalBarcode, currentBarcode, fallbackBarcode,
                            baseProduct, fallbackSearchTerm, null, null, callback);
                    return;
                }

                deliverSuccess(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, callback);
            }

            @Override
            public void onFailure(
                    @NonNull Call<ProductSearchResponseDto> call,
                    @NonNull Throwable t
            ) {
                activeCalls.remove(call);
                if (call.isCanceled()) return;
                Log.w(TAG, "Falha na reconsulta v2: " + t.getMessage());

                if (allowLegacyFallback && fallbackSearchTerm != null && !fallbackSearchTerm.trim().isEmpty()) {
                    executeLegacySiblingSearch(originalBarcode, currentBarcode, fallbackBarcode,
                            baseProduct, fallbackSearchTerm, null, null, callback);
                } else {
                    deliverSuccess(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, callback);
                }
            }
        });
    }

    private void executeLegacySiblingSearch(
            String originalBarcode,
            String currentBarcode,
            String fallbackBarcode,
            ProductDto baseProduct,
            String searchTerm,
            String fallbackCategoryTag,
            String fallbackBrandTag,
            ProductCallback callback
    ) {
        Log.i(TAG, "Executando reconsulta textual para [" + currentBarcode + "] com termo: \"" + searchTerm + "\"");
        Call<ProductSearchResponseDto> searchCall = api.searchProducts(
                searchTerm,
                1,
                "process",
                1,
                REQUEST_FIELDS,
                25
        );
        activeCalls.add(searchCall);

        searchCall.enqueue(new Callback<ProductSearchResponseDto>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProductSearchResponseDto> call,
                    @NonNull Response<ProductSearchResponseDto> response
            ) {
                activeCalls.remove(call);
                if (call.isCanceled()) return;

                if (response.isSuccessful() && response.body() != null && response.body().getProducts() != null) {
                    mergeCompatibleSiblings(baseProduct, response.body().getProducts());
                } else {
                    Log.w(TAG, "Resposta de busca textual vazia ou indisponível (HTTP " + response.code() + ").");
                    if (fallbackCategoryTag != null || fallbackBrandTag != null) {
                        executeV2SiblingSearch(originalBarcode, currentBarcode, fallbackBarcode,
                                baseProduct, fallbackCategoryTag, fallbackBrandTag, null, false, callback);
                        return;
                    }
                }

                deliverSuccess(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, callback);
            }

            @Override
            public void onFailure(
                    @NonNull Call<ProductSearchResponseDto> call,
                    @NonNull Throwable t
            ) {
                activeCalls.remove(call);
                if (call.isCanceled()) return;
                Log.w(TAG, "Falha na chamada da reconsulta textual: " + t.getMessage());

                if (fallbackCategoryTag != null || fallbackBrandTag != null) {
                    executeV2SiblingSearch(originalBarcode, currentBarcode, fallbackBarcode,
                            baseProduct, fallbackCategoryTag, fallbackBrandTag, null, false, callback);
                    return;
                }
                deliverSuccess(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, callback);
            }
        });
    }

    private boolean mergeCompatibleSiblings(ProductDto baseProduct, List<ProductDto> siblings) {
        if (siblings == null || siblings.isEmpty()) {
            return false;
        }
        Log.i(TAG, "Cascata retornou " + siblings.size() + " irmãos candidatos.");
        List<ProductDto> compatibleSiblings = new ArrayList<>();

        for (ProductDto sibling : siblings) {
            if (sibling.getCode() != null && sibling.getCode().equals(baseProduct.getCode())) {
                continue;
            }
            if (isCompatibleSibling(baseProduct, sibling)) {
                compatibleSiblings.add(sibling);
            }
        }

        if (compatibleSiblings.isEmpty()) {
            return false;
        }

        Collections.sort(compatibleSiblings, (a, b) ->
                Integer.compare(scoreProductCompleteness(b), scoreProductCompleteness(a)));

        for (ProductDto sibling : compatibleSiblings) {
            baseProduct.mergeFromSibling(sibling);
            if (baseProduct.isFullyClassified()) {
                break;
            }
        }
        return true;
    }

    private static String extractFirstTag(List<String> tags) {
        if (tags == null || tags.isEmpty()) return null;
        String first = tags.get(0);
        return (first != null && !first.trim().isEmpty()) ? first.trim() : null;
    }

    private static String extractLastSpecificTag(List<String> tags) {
        if (tags == null || tags.isEmpty()) return null;
        for (int i = tags.size() - 1; i >= 0; i--) {
            String tag = tags.get(i);
            if (tag != null && !tag.trim().isEmpty()) {
                return tag.trim();
            }
        }
        return null;
    }

    /**
     * Verifica se o irmão candidato realmente pertence à mesma variante do produto base.
     * Exige compatibilidade de marca (quando disponível), sobreposição mínima de tokens
     * significativos do nome e ausência de divergência em palavras-chave críticas de linha/sabor.
     */
    public static boolean isCompatibleSibling(ProductDto base, ProductDto candidate) {
        if (base == null || candidate == null) return false;
        if (!base.hasValidName() || !candidate.hasValidName()) return false;

        String baseName = normalizeText(base.getProductName());
        String candName = normalizeText(candidate.getProductName());
        if (baseName.isEmpty() || candName.isEmpty()) return false;

        // 1. Validação de marca quando ambos informam marca
        String baseBrand = normalizeText(base.getBrands());
        String candBrand = normalizeText(candidate.getBrands());
        if (!baseBrand.isEmpty() && !candBrand.isEmpty() && !hasBrandOverlap(baseBrand, candBrand)) {
            return false;
        }

        // 2. Palavras-chave críticas que NUNCA podem divergir entre base e irmão
        String[] criticalTokens = {
                "zero", "diet", "light", "sugar free", "sem acucar",
                "ultra", "pipeline", "mango", "loco", "punch", "strawberry",
                "watermelon", "gold", "paradise", "violet", "rosa", "mule",
                "rehab", "hydro", "assault", "khaos", "pacific"
        };

        for (String token : criticalTokens) {
            boolean baseHas = baseName.contains(token);
            boolean candHas = candName.contains(token);
            if (baseHas != candHas) {
                return false;
            }
        }

        // 3. Sobreposição mínima de ao menos um token significativo do nome
        return hasSignificantNameOverlap(baseName, candName);
    }

    private static boolean hasBrandOverlap(String baseBrand, String candBrand) {
        String baseCompact = baseBrand.replace(" ", "");
        String candCompact = candBrand.replace(" ", "");
        if (baseCompact.length() >= 4 && candCompact.length() >= 4
                && (baseCompact.contains(candCompact) || candCompact.contains(baseCompact))) {
            return true;
        }
        Set<String> baseTokens = extractTokens(baseBrand, 2);
        Set<String> candTokens = extractTokens(candBrand, 2);
        for (String token : baseTokens) {
            if (candTokens.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasSignificantNameOverlap(String baseName, String candName) {
        Set<String> baseTokens = extractTokens(baseName, 3);
        Set<String> candTokens = extractTokens(candName, 3);
        if (baseTokens.isEmpty() || candTokens.isEmpty()) {
            return baseName.equals(candName);
        }
        for (String token : baseTokens) {
            if (candTokens.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static Set<String> extractTokens(String normalizedText, int minLength) {
        Set<String> tokens = new HashSet<>();
        for (String part : normalizedText.split("\\s+")) {
            if (part.length() >= minLength && !STOPWORDS.contains(part)) {
                tokens.add(part);
            }
        }
        return tokens;
    }

    private static String normalizeText(String input) {
        if (input == null) return "";
        String normalized = java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFD);
        normalized = normalized.replaceAll("\\p{M}", ""); // Remove acentos
        normalized = normalized.toLowerCase(Locale.ROOT);
        // Remove pontuações e plurais comuns
        normalized = normalized.replaceAll("[^a-z0-9\\s]", " ");
        return normalized.replaceAll("\\s+", " ").trim();
    }

    /**
     * Calcula uma pontuação de completude e qualidade para ordenar os irmãos da API.
     */
    public static int scoreProductCompleteness(ProductDto dto) {
        if (dto == null) return 0;
        int score = 0;

        NutrimentsDto nut = dto.getNutriments();
        if (nut != null) {
            if (nut.hasMeaningfulAnvisaNutrients()) {
                score += 40;
            } else if (nut.hasAnvisaCoreNutrients()) {
                score += 25;
            }
            if (nut.getEnergyKcal100g() != null && nut.getEnergyKcal100g() > 0) {
                score += 10;
            }
        }

        if (dto.hasNutriScore()) {
            score += 20;
        }
        if (dto.hasNovaGroup()) {
            score += 15;
        }
        if (dto.hasPhysicalContext()) {
            score += 10;
        }
        if (dto.getImageUrl() != null && !dto.getImageUrl().trim().isEmpty()) {
            score += 5;
        }

        return score;
    }

    private String buildSearchTerm(ProductDto dto) {
        String name = dto.hasValidName() ? dto.getProductName() : null;
        String brand = (dto.getBrands() != null && !dto.getBrands().trim().isEmpty()) ? dto.getBrands() : null;

        if (name != null && brand != null && !name.toLowerCase(Locale.ROOT).contains(brand.toLowerCase(Locale.ROOT))) {
            return brand + " " + name;
        }
        if (name != null) {
            return name;
        }
        if (brand != null) {
            return brand;
        }
        if (dto.getCategories() != null && !dto.getCategories().trim().isEmpty()) {
            return dto.getCategories();
        }
        return null;
    }

    private void deliverSuccess(
            String originalBarcode,
            String currentBarcode,
            String fallbackBarcode,
            ProductDto productDto,
            ProductCallback callback
    ) {
        // Rejeita registros "casca vazia" (status: 1 sem nome válido, sem nutrientes e sem classificações)
        if (!productDto.hasValidName()
                && !productDto.hasValidNutrients()
                && !productDto.hasNutriScore()
                && !productDto.hasNovaGroup()) {
            Log.w(TAG, "Registro casca vazia rejeitado para [" + currentBarcode + "]");
            if (callback != null) {
                callback.onNotFound(originalBarcode);
            }
            return;
        }

        Produto produto = ProductMapper.toDomain(productDto);

        // P-04 / Proteção do Cache L1:
        // Só grava no cache se o produto possuir dados nutricionais válidos
        // Produtos degradados por falha temporária de rede continuam exigindo nova busca
        if (produto.hasDadosNutricionais()) {
            MEMORY_CACHE.put(originalBarcode, produto);
            MEMORY_CACHE.put(currentBarcode, produto);
            if (fallbackBarcode != null) {
                MEMORY_CACHE.put(fallbackBarcode, produto);
            }
        }

        if (callback != null) {
            callback.onSuccess(produto);
        }
    }
}

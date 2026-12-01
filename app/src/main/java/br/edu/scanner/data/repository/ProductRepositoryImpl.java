package br.edu.scanner.data.repository;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import br.edu.scanner.data.api.ApiClient;
import br.edu.scanner.data.api.OpenFoodFactsApi;
import br.edu.scanner.data.dto.NutrimentsDto;
import br.edu.scanner.data.dto.ProductDto;
import br.edu.scanner.data.dto.ProductResponseDto;
import br.edu.scanner.data.dto.ProductSearchResponseDto;
import br.edu.scanner.data.mapper.ProductMapper;
import br.edu.scanner.model.Produto;
import okio.Timeout;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Implementação do repositório de produtos com tolerância a falhas, cache em memória L1,
 * suporte dual EAN-13 / UPC-A e reconsulta em cascata limitada por orçamento de tempo (Smart Sibling Fallback).
 */
public class ProductRepositoryImpl implements ProductRepository {

    private static final String TAG = "ProductRepository";

    private static final String REQUEST_FIELDS =
            "code,product_name,product_name_pt,product_name_en,product_name_es," +
            "generic_name,generic_name_pt,generic_name_en,brands,brands_tags,image_url,image_front_url," +
            "image_front_small_url,image_nutrition_url,nutrient_levels," +
            "categories,categories_tags,quantity,serving_size,serving_quantity," +
            "nutrition_data_per,nutrition_data_prepared_per,nutriscore_grade,nova_group,nutriments," +
            "ingredients_text,ingredients_text_pt,ingredients_text_es,ingredients_text_en";

    // Payload reduzido para busca em lote de irmãos (evita tráfego redundante de textos longos em 4 idiomas)
    private static final String SIBLING_SEARCH_FIELDS =
            "code,product_name,product_name_pt,product_name_en,product_name_es," +
            "generic_name,generic_name_pt,generic_name_en,brands,brands_tags,image_url,image_front_url," +
            "image_front_small_url,image_nutrition_url,nutrient_levels," +
            "categories,categories_tags,quantity,serving_size,serving_quantity," +
            "nutrition_data_per,nutrition_data_prepared_per,nutriscore_grade,nova_group,nutriments," +
            "ingredients_text,ingredients_text_pt";

    private static final int SIBLING_PAGE_SIZE = 15;
    private static final long DEFAULT_CASCADE_TIMEOUT_MS = 6000L;
    private static final long MIN_CASCADE_REMAINING_MS = 300L;
    private static final long EXHAUSTED_CASCADE_TTL_MS = 10 * 60 * 1000L; // 10 minutos
    private static final String V2_SORT_BY = "unique_scans_n";

    private static final Pattern DIACRITICS_PATTERN = Pattern.compile("\\p{M}");
    private static final Pattern NON_ALNUM_PATTERN = Pattern.compile("[^a-z0-9\\s]");
    private static final Pattern MULTI_SPACE_PATTERN = Pattern.compile("\\s+");
    private static final Pattern TAXONOMY_PREFIX_PATTERN = Pattern.compile("^([a-z]{2,3}):(.*)$");
    private static final Pattern MEASURE_TOKEN_PATTERN = Pattern.compile("^\\d+(g|gr|kg|mg|ml|l|oz)?$");

    private static final Set<String> GENERIC_ROOT_CATEGORIES = new HashSet<>(Arrays.asList(
            "en:beverages",
            "en:beverages-and-beverages-preparations",
            "en:foods",
            "en:plant-based-foods-and-beverages",
            "en:plant-based-foods"
    ));

    private static final Set<String> STOPWORDS = new HashSet<>(Arrays.asList(
            "com", "sem", "para", "por", "das", "dos", "the", "and", "with", "for",
            "sabor", "tipo", "marca", "pacote", "embalagem", "economica", "unidade", "gramas"
    ));

    // P-04: Cache L1 em memória (LRU) thread-safe para produtos completos
    private static final int MEMORY_CACHE_SIZE = 50;
    private static final Map<String, Produto> MEMORY_CACHE =
            Collections.synchronizedMap(new LinkedHashMap<String, Produto>(MEMORY_CACHE_SIZE, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Produto> eldest) {
                    return size() > MEMORY_CACHE_SIZE;
                }
            });

    // Cache de curta duração (TTL) para produtos que já esgotaram a cascata e saíram com campos parciais
    private static final int EXHAUSTED_CACHE_SIZE = 30;
    private static final Map<String, CachedPartialEntry> EXHAUSTED_CASCADE_CACHE =
            Collections.synchronizedMap(new LinkedHashMap<String, CachedPartialEntry>(EXHAUSTED_CACHE_SIZE, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CachedPartialEntry> eldest) {
                    return size() > EXHAUSTED_CACHE_SIZE;
                }
            });

    private static final class CachedPartialEntry {
        final Produto produto;
        final long expiresAtMs;

        CachedPartialEntry(Produto produto, long expiresAtMs) {
            this.produto = produto;
            this.expiresAtMs = expiresAtMs;
        }
    }

    private static volatile ProductRepositoryImpl sInstance;

    // P-06: Controle de requisições ativas e geração para cancelamento limpo no ciclo de vida
    private final List<Call<?>> activeCalls = new CopyOnWriteArrayList<>();
    private final AtomicLong requestGeneration = new AtomicLong(0L);

    private final OpenFoodFactsApi api;
    private final Executor cpuExecutor;
    private final Executor callbackExecutor;
    private final long cascadeTimeoutMs;

    private ProductRepositoryImpl() {
        this(
                ApiClient.getApi(),
                createBackgroundCpuExecutor(),
                createMainThreadExecutor(),
                DEFAULT_CASCADE_TIMEOUT_MS
        );
    }

    public ProductRepositoryImpl(OpenFoodFactsApi api) {
        this(api, Runnable::run, Runnable::run, DEFAULT_CASCADE_TIMEOUT_MS);
    }

    public ProductRepositoryImpl(
            OpenFoodFactsApi api,
            Executor cpuExecutor,
            Executor callbackExecutor,
            long cascadeTimeoutMs
    ) {
        this.api = api;
        this.cpuExecutor = cpuExecutor != null ? cpuExecutor : Runnable::run;
        this.callbackExecutor = callbackExecutor != null ? callbackExecutor : Runnable::run;
        this.cascadeTimeoutMs = cascadeTimeoutMs;
    }

    private static Executor createBackgroundCpuExecutor() {
        return Executors.newFixedThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "NutriScan-CascadeCPU");
            thread.setDaemon(true);
            thread.setPriority(Thread.NORM_PRIORITY - 1);
            return thread;
        });
    }

    private static Executor createMainThreadExecutor() {
        return runnable -> {
            Looper mainLooper = Looper.getMainLooper();
            if (mainLooper != null) {
                if (mainLooper.getThread() == Thread.currentThread()) {
                    runnable.run();
                } else {
                    new Handler(mainLooper).post(runnable);
                }
            } else {
                runnable.run();
            }
        };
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
        EXHAUSTED_CASCADE_CACHE.clear();
    }

    public static void removeFromCache(String barcode) {
        if (barcode == null) return;
        String sanitized = barcode.trim();
        if (sanitized.isEmpty()) return;
        MEMORY_CACHE.remove(sanitized);
        EXHAUSTED_CASCADE_CACHE.remove(sanitized);
        if (sanitized.length() == 12) {
            MEMORY_CACHE.remove("0" + sanitized);
            EXHAUSTED_CASCADE_CACHE.remove("0" + sanitized);
        } else if (sanitized.length() == 13 && sanitized.startsWith("0")) {
            String withoutZero = sanitized.substring(1);
            MEMORY_CACHE.remove(withoutZero);
            EXHAUSTED_CASCADE_CACHE.remove(withoutZero);
        }
    }

    @Override
    public boolean hasCachedProduct(String barcode) {
        return findCachedProduct(barcode) != null;
    }

    private static Produto findCachedProduct(String barcode) {
        if (barcode == null) return null;
        String sanitizedBarcode = barcode.trim();
        if (sanitizedBarcode.isEmpty()) return null;

        Produto cached = getFromMemoryOrPartialCache(sanitizedBarcode);
        if (cached == null && sanitizedBarcode.length() == 12) {
            cached = getFromMemoryOrPartialCache("0" + sanitizedBarcode);
        } else if (cached == null && sanitizedBarcode.length() == 13 && sanitizedBarcode.startsWith("0")) {
            cached = getFromMemoryOrPartialCache(sanitizedBarcode.substring(1));
        }
        return cached;
    }

    private static Produto getFromMemoryOrPartialCache(String key) {
        Produto full = MEMORY_CACHE.get(key);
        if (full != null) {
            return full;
        }
        CachedPartialEntry partial = EXHAUSTED_CASCADE_CACHE.get(key);
        if (partial != null) {
            if (System.currentTimeMillis() <= partial.expiresAtMs) {
                return partial.produto;
            }
            EXHAUSTED_CASCADE_CACHE.remove(key);
        }
        return null;
    }

    @Override
    public void getProductByBarcode(String barcode, ProductCallback callback) {
        if (barcode == null || barcode.trim().isEmpty()) {
            if (callback != null) {
                callbackExecutor.execute(() -> callback.onError("Código de barras inválido ou vazio."));
            }
            return;
        }

        String sanitizedBarcode = barcode.trim();

        // P-04: Verificação no Cache L1 de memória e cache de cascata esgotada (zero latência de rede)
        Produto cached = findCachedProduct(sanitizedBarcode);
        if (cached != null) {
            Log.d(TAG, "Cache HIT para [" + sanitizedBarcode + "]");
            if (callback != null) {
                callbackExecutor.execute(() -> callback.onSuccess(cached));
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

        long callGeneration = requestGeneration.get();
        fetchProductWithFallback(sanitizedBarcode, primaryBarcode, fallbackBarcode, callGeneration, callback);
    }

    @Override
    public void cancelPendingRequests() {
        requestGeneration.incrementAndGet();
        for (Call<?> call : activeCalls) {
            if (!call.isCanceled()) {
                call.cancel();
            }
        }
        activeCalls.clear();
    }

    private boolean isRequestCancelled(Call<?> call, long callGeneration) {
        return (call != null && call.isCanceled()) || requestGeneration.get() != callGeneration;
    }

    private void fetchProductWithFallback(
            String originalBarcode,
            String currentBarcode,
            String fallbackBarcode,
            long callGeneration,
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
                if (callback == null || isRequestCancelled(call, callGeneration)) return;

                if (response.isSuccessful() && response.body() != null && response.body().isFound()) {
                    ProductDto productDto = response.body().getProduct();
                    Log.i(TAG, "OFF Resposta para [" + currentBarcode + "]: nome='" + productDto.getProductName() +
                            "', marca='" + productDto.getBrands() + "', categorias='" + productDto.getCategories() +
                            "', isFullyClassified=" + productDto.isFullyClassified());

                    // Se faltar classificação completa, aciona reconsulta em cascata com prazo máximo curto
                    if (!productDto.isFullyClassified()) {
                        Log.i(TAG, "Produto [" + currentBarcode + "] incompleto. Acionando cascata limitada (" + cascadeTimeoutMs + "ms)...");
                        trySmartSiblingFallback(originalBarcode, currentBarcode, fallbackBarcode, productDto, callGeneration, callback);
                    } else {
                        deliverSuccessAsync(originalBarcode, currentBarcode, fallbackBarcode, productDto, false, callGeneration, callback);
                    }
                } else if (fallbackBarcode != null) {
                    Log.i(TAG, "Produto não encontrado para [" + currentBarcode + "]. Tentando fallback [" + fallbackBarcode + "]");
                    fetchProductWithFallback(originalBarcode, fallbackBarcode, null, callGeneration, callback);
                } else if (response.code() == 404 || (response.body() != null && !response.body().isFound())) {
                    Log.w(TAG, "Produto 404/Não Encontrado para [" + currentBarcode + "]");
                    callbackExecutor.execute(() -> {
                        if (!isRequestCancelled(null, callGeneration)) {
                            callback.onNotFound(originalBarcode);
                        }
                    });
                } else {
                    Log.e(TAG, "Erro HTTP " + response.code() + " para [" + currentBarcode + "]");
                    int code = response.code();
                    callbackExecutor.execute(() -> {
                        if (!isRequestCancelled(null, callGeneration)) {
                            callback.onError("Erro na resposta do servidor (HTTP " + code + ").");
                        }
                    });
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<ProductResponseDto> call,
                    @NonNull Throwable t
            ) {
                activeCalls.remove(call);
                if (callback == null || isRequestCancelled(call, callGeneration)) {
                    Log.d(TAG, "Requisição cancelada para [" + currentBarcode + "]");
                    return;
                }

                if (fallbackBarcode != null) {
                    Log.w(TAG, "Falha de rede para [" + currentBarcode + "]. Tentando fallback [" + fallbackBarcode + "]");
                    fetchProductWithFallback(originalBarcode, fallbackBarcode, null, callGeneration, callback);
                    return;
                }

                Log.e(TAG, "Erro na chamada da API para o código [" + currentBarcode + "]: " + t.getMessage(), t);

                String message = (t instanceof IOException)
                        ? "Falha de conexão: " + (t.getMessage() != null ? t.getMessage() : "Verifique sua rede.")
                        : "Erro ao processar dados: " + t.getMessage();
                callbackExecutor.execute(() -> {
                    if (!isRequestCancelled(null, callGeneration)) {
                        callback.onError(message);
                    }
                });
            }
        });
    }

    /**
     * Reconsulta em Cascata com Orçamento de Tempo (Bounded Smart Sibling Fallback):
     * Tenta completar campos ausentes em até {@code cascadeTimeoutMs} ms antes de entregar
     * o produto para a UI (onde nulos serão exibidos como "Não informada").
     * Evita travar o usuário na busca textual lenta (/cgi/search.pl) quando os dados essenciais
     * (nome e nutrientes ANVISA) já estão disponíveis.
     */
    private void trySmartSiblingFallback(
            String originalBarcode,
            String currentBarcode,
            String fallbackBarcode,
            ProductDto baseProduct,
            long callGeneration,
            ProductCallback callback
    ) {
        long cascadeDeadlineMs = System.currentTimeMillis() + cascadeTimeoutMs;
        if (cascadeTimeoutMs <= 0) {
            deliverSuccessAsync(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, false, callGeneration, callback);
            return;
        }

        String brandTag = extractBestBrandTag(baseProduct);
        String categoryTag = extractBestCategoryTag(baseProduct.getCategoriesTags());
        String searchTerm = buildSearchTerm(baseProduct);
        boolean allowSlowLegacySearch = !baseProduct.hasCriticalData();

        if (brandTag != null || categoryTag != null) {
            executeV2SiblingSearch(originalBarcode, currentBarcode, fallbackBarcode, baseProduct,
                    categoryTag, brandTag, searchTerm, allowSlowLegacySearch,
                    cascadeDeadlineMs, callGeneration, callback);
            return;
        }

        if (allowSlowLegacySearch && searchTerm != null && !searchTerm.trim().isEmpty()) {
            executeLegacySiblingSearch(originalBarcode, currentBarcode, fallbackBarcode, baseProduct,
                    searchTerm, cascadeDeadlineMs, callGeneration, callback);
            return;
        }

        Log.i(TAG, "Cascata ignorada: dados essenciais já presentes ou sem tags de marca/categoria para reconsulta v2.");
        deliverSuccessAsync(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, true, callGeneration, callback);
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
            long cascadeDeadlineMs,
            long callGeneration,
            ProductCallback callback
    ) {
        long remainingMs = cascadeDeadlineMs - System.currentTimeMillis();
        if (remainingMs <= MIN_CASCADE_REMAINING_MS) {
            Log.i(TAG, "Prazo da cascata atingido antes da busca v2. Entregando produto parcial com fallback.");
            deliverSuccessAsync(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, false, callGeneration, callback);
            return;
        }

        Log.i(TAG, "Executando reconsulta v2 para [" + currentBarcode + "] (cat=" + categoryTag + ", brand=" + brandTag + ", budget=" + remainingMs + "ms)");
        Call<ProductSearchResponseDto> searchCall = api.searchProductsV2(
                categoryTag,
                brandTag,
                V2_SORT_BY,
                SIBLING_SEARCH_FIELDS,
                SIBLING_PAGE_SIZE
        );
        applyRemainingTimeout(searchCall, remainingMs);
        activeCalls.add(searchCall);

        searchCall.enqueue(new Callback<ProductSearchResponseDto>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProductSearchResponseDto> call,
                    @NonNull Response<ProductSearchResponseDto> response
            ) {
                activeCalls.remove(call);
                if (isRequestCancelled(call, callGeneration)) return;

                if (!response.isSuccessful()) {
                    Log.w(TAG, "Reconsulta v2 retornou HTTP " + response.code() + " para [" + currentBarcode + "]. Avançando para fallback.");
                    handleV2SearchFailure(originalBarcode, currentBarcode, fallbackBarcode,
                            baseProduct, categoryTag, brandTag, fallbackSearchTerm,
                            allowLegacyFallback, cascadeDeadlineMs, callGeneration, callback);
                    return;
                }

                List<ProductDto> candidates = response.body() != null
                        ? response.body().getProducts()
                        : null;

                cpuExecutor.execute(() -> {
                    if (isRequestCancelled(call, callGeneration)) return;

                    boolean mergedAny = mergeCompatibleSiblings(baseProduct, candidates);
                    long timeLeft = cascadeDeadlineMs - System.currentTimeMillis();

                    // Se a busca com categoria específica não preencheu Nutri-Score/NOVA/dados críticos,
                    // amplia na própria API v2 filtrando apenas pela marca (se disponível ou herdada de irmão).
                    String resolvedBrandTag = brandTag != null ? brandTag : extractBestBrandTag(baseProduct);
                    boolean stillNeedsKeyClassification = !baseProduct.hasNutriScore()
                            || !baseProduct.hasNovaGroup()
                            || !baseProduct.hasCriticalData();
                    if (categoryTag != null
                            && resolvedBrandTag != null
                            && stillNeedsKeyClassification
                            && timeLeft > MIN_CASCADE_REMAINING_MS) {
                        executeV2SiblingSearch(originalBarcode, currentBarcode, fallbackBarcode,
                                baseProduct, null, resolvedBrandTag, fallbackSearchTerm, allowLegacyFallback,
                                cascadeDeadlineMs, callGeneration, callback);
                        return;
                    }

                    if ((!mergedAny || !baseProduct.isFullyClassified())
                            && allowLegacyFallback
                            && !baseProduct.hasCriticalData()
                            && timeLeft > MIN_CASCADE_REMAINING_MS
                            && fallbackSearchTerm != null
                            && !fallbackSearchTerm.trim().isEmpty()) {
                        executeLegacySiblingSearch(originalBarcode, currentBarcode, fallbackBarcode,
                                baseProduct, fallbackSearchTerm,
                                cascadeDeadlineMs, callGeneration, callback);
                        return;
                    }

                    deliverProductNow(originalBarcode, currentBarcode, fallbackBarcode,
                            baseProduct, true, callGeneration, callback);
                });
            }

            @Override
            public void onFailure(
                    @NonNull Call<ProductSearchResponseDto> call,
                    @NonNull Throwable t
            ) {
                activeCalls.remove(call);
                if (isRequestCancelled(call, callGeneration)) return;
                Log.w(TAG, "Reconsulta v2 finalizada sem dados (" + t.getMessage() + ").");
                handleV2SearchFailure(originalBarcode, currentBarcode, fallbackBarcode,
                        baseProduct, categoryTag, brandTag, fallbackSearchTerm,
                        allowLegacyFallback, cascadeDeadlineMs, callGeneration, callback);
            }
        });
    }

    private void handleV2SearchFailure(
            String originalBarcode,
            String currentBarcode,
            String fallbackBarcode,
            ProductDto baseProduct,
            String categoryTag,
            String brandTag,
            String fallbackSearchTerm,
            boolean allowLegacyFallback,
            long cascadeDeadlineMs,
            long callGeneration,
            ProductCallback callback
    ) {
        long timeLeft = cascadeDeadlineMs - System.currentTimeMillis();
        if (categoryTag != null && brandTag != null && timeLeft > MIN_CASCADE_REMAINING_MS) {
            executeV2SiblingSearch(originalBarcode, currentBarcode, fallbackBarcode,
                    baseProduct, null, brandTag, fallbackSearchTerm, allowLegacyFallback,
                    cascadeDeadlineMs, callGeneration, callback);
            return;
        }
        if (allowLegacyFallback
                && !baseProduct.hasCriticalData()
                && timeLeft > MIN_CASCADE_REMAINING_MS
                && fallbackSearchTerm != null
                && !fallbackSearchTerm.trim().isEmpty()) {
            executeLegacySiblingSearch(originalBarcode, currentBarcode, fallbackBarcode,
                    baseProduct, fallbackSearchTerm,
                    cascadeDeadlineMs, callGeneration, callback);
        } else {
            deliverSuccessAsync(originalBarcode, currentBarcode, fallbackBarcode,
                    baseProduct, false, callGeneration, callback);
        }
    }

    private void executeLegacySiblingSearch(
            String originalBarcode,
            String currentBarcode,
            String fallbackBarcode,
            ProductDto baseProduct,
            String searchTerm,
            long cascadeDeadlineMs,
            long callGeneration,
            ProductCallback callback
    ) {
        long remainingMs = cascadeDeadlineMs - System.currentTimeMillis();
        if (remainingMs <= MIN_CASCADE_REMAINING_MS) {
            Log.i(TAG, "Prazo da cascata atingido antes da busca textual. Entregando produto parcial.");
            deliverSuccessAsync(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, false, callGeneration, callback);
            return;
        }

        Log.i(TAG, "Executando reconsulta textual para [" + currentBarcode + "] (budget=" + remainingMs + "ms)");
        Call<ProductSearchResponseDto> searchCall = api.searchProducts(
                searchTerm,
                1,
                "process",
                1,
                SIBLING_SEARCH_FIELDS,
                SIBLING_PAGE_SIZE
        );
        applyRemainingTimeout(searchCall, remainingMs);
        activeCalls.add(searchCall);

        searchCall.enqueue(new Callback<ProductSearchResponseDto>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProductSearchResponseDto> call,
                    @NonNull Response<ProductSearchResponseDto> response
            ) {
                activeCalls.remove(call);
                if (isRequestCancelled(call, callGeneration)) return;

                if (!response.isSuccessful()) {
                    Log.w(TAG, "Reconsulta textual retornou HTTP " + response.code() + " para [" + currentBarcode + "].");
                    deliverSuccessAsync(originalBarcode, currentBarcode, fallbackBarcode,
                            baseProduct, false, callGeneration, callback);
                    return;
                }

                List<ProductDto> candidates = response.body() != null
                        ? response.body().getProducts()
                        : null;

                cpuExecutor.execute(() -> {
                    if (isRequestCancelled(call, callGeneration)) return;
                    mergeCompatibleSiblings(baseProduct, candidates);
                    deliverProductNow(originalBarcode, currentBarcode, fallbackBarcode,
                            baseProduct, true, callGeneration, callback);
                });
            }

            @Override
            public void onFailure(
                    @NonNull Call<ProductSearchResponseDto> call,
                    @NonNull Throwable t
            ) {
                activeCalls.remove(call);
                if (isRequestCancelled(call, callGeneration)) return;
                Log.w(TAG, "Reconsulta textual finalizada sem dados (" + t.getMessage() + ").");
                deliverSuccessAsync(originalBarcode, currentBarcode, fallbackBarcode,
                        baseProduct, false, callGeneration, callback);
            }
        });
    }

    private void applyRemainingTimeout(Call<?> call, long remainingMs) {
        if (call == null || remainingMs <= 0) {
            return;
        }
        try {
            Timeout timeout = call.timeout();
            if (timeout != null && timeout != Timeout.NONE) {
                timeout.timeout(remainingMs, TimeUnit.MILLISECONDS);
            }
        } catch (Exception ignored) {
            // Ignora mocks de Call sem timeout mutável
        }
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

        String normalizedBaseName = baseProduct.hasValidName() ? normalizeText(baseProduct.getProductName()) : "";
        Set<String> baseTokens = extractTokens(normalizedBaseName, 3);

        Collections.sort(compatibleSiblings, (a, b) ->
                Double.compare(
                        computeSiblingRankScore(normalizedBaseName, baseTokens, b),
                        computeSiblingRankScore(normalizedBaseName, baseTokens, a)
                ));

        for (ProductDto sibling : compatibleSiblings) {
            baseProduct.mergeFromSibling(sibling);
            if (baseProduct.isFullyClassified()) {
                break;
            }
        }
        return true;
    }

    private static double computeSiblingRankScore(
            String normalizedBaseName,
            Set<String> baseTokens,
            ProductDto candidate
    ) {
        double completeness = scoreProductCompleteness(candidate);
        if (candidate == null || !candidate.hasValidName()) {
            return completeness;
        }
        String candName = normalizeText(candidate.getProductName());
        if (candName.isEmpty()) {
            return completeness;
        }
        Set<String> candTokens = extractTokens(candName, 3);
        double lexicalBonus = 0.0;
        if (!baseTokens.isEmpty() && !candTokens.isEmpty()) {
            int intersection = 0;
            for (String token : baseTokens) {
                if (candTokens.contains(token)) {
                    intersection++;
                }
            }
            int union = baseTokens.size() + candTokens.size() - intersection;
            if (union > 0) {
                lexicalBonus = ((double) intersection / union) * 15.0;
            }
        }
        if (!normalizedBaseName.isEmpty() && normalizedBaseName.equals(candName)) {
            lexicalBonus += 2.0;
        }
        return completeness + lexicalBonus;
    }

    private static String toTaxonomySlug(String rawTag) {
        return toTaxonomySlug(rawTag, false);
    }

    private static String toTaxonomySlug(String rawTag, boolean keepLanguagePrefix) {
        if (rawTag == null) return "";
        String trimmed = rawTag.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) return "";

        String prefix = null;
        String valuePart = trimmed;
        Matcher matcher = TAXONOMY_PREFIX_PATTERN.matcher(trimmed);
        if (matcher.matches()) {
            String candidatePrefix = matcher.group(1);
            valuePart = matcher.group(2);
            if (keepLanguagePrefix && !"xx".equals(candidatePrefix)) {
                prefix = candidatePrefix;
            }
        }

        String slug = normalizeText(valuePart).replace(" ", "-");
        if (slug.isEmpty()) {
            return "";
        }
        return prefix != null ? prefix + ":" + slug : slug;
    }

    private static String extractBestBrandTag(ProductDto dto) {
        if (dto == null) return null;
        List<String> tags = dto.getBrandsTags();
        if (tags != null && !tags.isEmpty()) {
            for (String tag : tags) {
                String slug = toTaxonomySlug(tag);
                if (!slug.isEmpty()) {
                    return slug;
                }
            }
        }
        String rawBrands = dto.getBrands();
        if (rawBrands != null && !rawBrands.trim().isEmpty()) {
            String primaryBrand = rawBrands.split(",")[0];
            String slug = toTaxonomySlug(primaryBrand);
            if (!slug.isEmpty()) {
                return slug;
            }
        }
        return null;
    }

    private static String extractBestCategoryTag(List<String> tags) {
        if (tags == null || tags.isEmpty()) return null;
        // Prefere tag padronizada em inglês mais específica para maximizar matches no catálogo global
        for (int i = tags.size() - 1; i >= 0; i--) {
            String tag = tags.get(i);
            if (tag != null) {
                String clean = toTaxonomySlug(tag, true);
                if (clean.startsWith("en:") && !GENERIC_ROOT_CATEGORIES.contains(clean)) {
                    return clean;
                }
            }
        }
        for (int i = tags.size() - 1; i >= 0; i--) {
            String tag = tags.get(i);
            if (tag != null && !tag.trim().isEmpty()) {
                String slug = toTaxonomySlug(tag, true);
                if (!slug.isEmpty() && !GENERIC_ROOT_CATEGORIES.contains(slug)) {
                    return slug;
                }
            }
        }
        return null;
    }

    /**
     * Verifica se o irmão candidato realmente pertence à mesma variante do produto base.
     */
    public static boolean isCompatibleSibling(ProductDto base, ProductDto candidate) {
        if (base == null || candidate == null) return false;
        if (!base.hasValidName() || !candidate.hasValidName()) return false;

        String baseName = normalizeText(base.getProductName());
        String candName = normalizeText(candidate.getProductName());
        if (baseName.isEmpty() || candName.isEmpty()) return false;

        String baseBrand = normalizeText(base.getBrands());
        String candBrand = normalizeText(candidate.getBrands());
        if (!baseBrand.isEmpty() && !candBrand.isEmpty() && !hasBrandOverlap(baseBrand, candBrand)) {
            return false;
        }

        String[] criticalTokens = {
                // Restrições e variantes nutricionais
                "zero", "diet", "light", "sugar free", "sem acucar", "sem lactose", "integral", "vegano",
                // Linhas e sabores de bebidas/energéticos
                "ultra", "pipeline", "mango", "loco", "punch", "strawberry",
                "watermelon", "gold", "paradise", "violet", "rosa", "mule",
                "rehab", "hydro", "assault", "khaos", "pacific",
                // Sabores críticos de alimentos e snacks brasileiros
                "queijo", "presunto", "requeijao", "churrasco", "picante", "pimenta", "cebola", "pizza", "chocolate", "morango", "baunilha"
        };

        for (String token : criticalTokens) {
            boolean baseHas = baseName.contains(token);
            boolean candHas = candName.contains(token);
            if (baseHas != candHas) {
                return false;
            }
        }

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
        for (String part : MULTI_SPACE_PATTERN.split(normalizedText)) {
            if (part.length() >= minLength
                    && !STOPWORDS.contains(part)
                    && !MEASURE_TOKEN_PATTERN.matcher(part).matches()) {
                tokens.add(part);
            }
        }
        return tokens;
    }

    private static String normalizeText(String input) {
        if (input == null) return "";
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD);
        normalized = DIACRITICS_PATTERN.matcher(normalized).replaceAll("");
        normalized = normalized.toLowerCase(Locale.ROOT);
        normalized = NON_ALNUM_PATTERN.matcher(normalized).replaceAll(" ");
        return MULTI_SPACE_PATTERN.matcher(normalized).replaceAll(" ").trim();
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

    private void deliverSuccessAsync(
            String originalBarcode,
            String currentBarcode,
            String fallbackBarcode,
            ProductDto productDto,
            boolean cascadeAttempted,
            long callGeneration,
            ProductCallback callback
    ) {
        cpuExecutor.execute(() -> {
            if (isRequestCancelled(null, callGeneration)) return;
            deliverProductNow(originalBarcode, currentBarcode, fallbackBarcode,
                    productDto, cascadeAttempted, callGeneration, callback);
        });
    }

    private void deliverProductNow(
            String originalBarcode,
            String currentBarcode,
            String fallbackBarcode,
            ProductDto productDto,
            boolean cascadeAttempted,
            long callGeneration,
            ProductCallback callback
    ) {
        if (isRequestCancelled(null, callGeneration)) return;

        Produto produto = ProductMapper.toDomain(productDto);

        // Rejeita registros onde 100% dos campos visíveis seriam "Não informado" (mesmo que possuam nome ou proteínas isoladas)
        if (produto == null || !produto.hasConteudoInformativo()) {
            if (fallbackBarcode != null) {
                Log.i(TAG, "Registro sem conteúdo informativo visível para [" + currentBarcode + "]. Tentando fallback [" + fallbackBarcode + "]");
                fetchProductWithFallback(originalBarcode, fallbackBarcode, null, callGeneration, callback);
                return;
            }
            Log.w(TAG, "Registro sem conteúdo informativo visível rejeitado para [" + currentBarcode + "]");
            if (callback != null) {
                callbackExecutor.execute(() -> {
                    if (!isRequestCancelled(null, callGeneration)) {
                        callback.onNotFound(originalBarcode);
                    }
                });
            }
            return;
        }

        // P-04 / Proteção do Cache L1:
        // Só grava no MEMORY_CACHE se o produto possuir dados nutricionais válidos.
        // Produtos que esgotaram a cascata e permaneceram parciais vão para o cache temporário (TTL)
        // para não repetir chamadas caras em re-escaneamentos imediatos.
        if (produto.hasDadosNutricionais()) {
            MEMORY_CACHE.put(originalBarcode, produto);
            MEMORY_CACHE.put(currentBarcode, produto);
            EXHAUSTED_CASCADE_CACHE.remove(originalBarcode);
            EXHAUSTED_CASCADE_CACHE.remove(currentBarcode);
            if (fallbackBarcode != null) {
                MEMORY_CACHE.put(fallbackBarcode, produto);
                EXHAUSTED_CASCADE_CACHE.remove(fallbackBarcode);
            }
        } else if (cascadeAttempted) {
            long expiresAt = System.currentTimeMillis() + EXHAUSTED_CASCADE_TTL_MS;
            CachedPartialEntry partialEntry = new CachedPartialEntry(produto, expiresAt);
            EXHAUSTED_CASCADE_CACHE.put(originalBarcode, partialEntry);
            EXHAUSTED_CASCADE_CACHE.put(currentBarcode, partialEntry);
            if (fallbackBarcode != null) {
                EXHAUSTED_CASCADE_CACHE.put(fallbackBarcode, partialEntry);
            }
        }

        if (callback != null) {
            callbackExecutor.execute(() -> {
                if (!isRequestCancelled(null, callGeneration)) {
                    callback.onSuccess(produto);
                }
            });
        }
    }
}

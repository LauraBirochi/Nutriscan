package br.edu.scanner.data.repository;

import android.util.Log;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import br.edu.scanner.data.api.ApiClient;
import br.edu.scanner.data.api.OpenFoodFactsApi;
import br.edu.scanner.data.dto.ProductDto;
import br.edu.scanner.data.dto.ProductResponseDto;
import br.edu.scanner.data.dto.ProductSearchResponseDto;
import br.edu.scanner.data.mapper.ProductMapper;
import br.edu.scanner.model.Produto;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Implementação padrão do repositório utilizando a API pública do Open Food Facts.
 * Inclui:
 *  - Cache L1 em memória (LRU).
 *  - Normalização e predição de código UPC/EAN.
 *  - Reconsulta em cascata (Smart Sibling Fallback) para enriquecimento de dados nutricionais.
 */
public class ProductRepositoryImpl implements ProductRepository {

    private static final String TAG = "ProductRepository";

    private static final String REQUEST_FIELDS =
            "code,product_name,product_name_pt,product_name_en,product_name_es," +
            "generic_name,generic_name_pt,generic_name_en,brands,brands_tags,image_url,image_front_url," +
            "categories,categories_tags,nutriments,nutriscore_grade,nova_group,quantity";

    // P-04: Cache L1 em memória (LRU) para resposta instantânea (0ms) em rescaneamentos
    private static final int MEMORY_CACHE_SIZE = 50;
    private static final android.util.LruCache<String, Produto> MEMORY_CACHE =
            new android.util.LruCache<>(MEMORY_CACHE_SIZE);

    // P-06: Controle de requisições ativas para cancelamento no ciclo de vida
    private final List<Call<?>> activeCalls = new CopyOnWriteArrayList<>();

    private final OpenFoodFactsApi api;

    public ProductRepositoryImpl() {
        this(ApiClient.getApi());
    }

    public ProductRepositoryImpl(OpenFoodFactsApi api) {
        this.api = api;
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
        Produto cached = MEMORY_CACHE.get(sanitizedBarcode);
        if (cached == null && sanitizedBarcode.length() == 12) {
            cached = MEMORY_CACHE.get("0" + sanitizedBarcode);
        } else if (cached == null && sanitizedBarcode.length() == 13 && sanitizedBarcode.startsWith("0")) {
            cached = MEMORY_CACHE.get(sanitizedBarcode.substring(1));
        }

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

                if (response.isSuccessful() && response.body() != null && response.body().isFound()) {
                    ProductDto productDto = response.body().getProduct();
                    Log.i(TAG, "OFF Resposta para [" + currentBarcode + "]: nome='" + productDto.getProductName() +
                            "', marca='" + productDto.getBrands() + "', categorias='" + productDto.getCategories() +
                            "', isFullyClassified=" + productDto.isFullyClassified());

                    // Se faltar classificação completa (ANVISA, Nutri-Score ou NOVA) ou nome, tenta enriquecer com reconsulta em cascata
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
     */
    private void trySmartSiblingFallback(
            String originalBarcode,
            String currentBarcode,
            String fallbackBarcode,
            ProductDto baseProduct,
            ProductCallback callback
    ) {
        String searchTerm = buildSearchTerm(baseProduct);
        Log.i(TAG, "Cascata iniciada para [" + currentBarcode + "]. Termo de busca: '" + searchTerm + "'");
        if (searchTerm == null || searchTerm.trim().isEmpty()) {
            Log.w(TAG, "Cascata abortada: nenhum termo de busca pôde ser extraído do produto base.");
            deliverSuccess(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, callback);
            return;
        }

        Log.i(TAG, "Executando reconsulta em cascata com termo: \"" + searchTerm + "\"");
        Call<ProductSearchResponseDto> searchCall = api.searchProducts(
                searchTerm,
                1,
                "process",
                1,
                REQUEST_FIELDS,
                5
        );
        activeCalls.add(searchCall);

        searchCall.enqueue(new Callback<ProductSearchResponseDto>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProductSearchResponseDto> call,
                    @NonNull Response<ProductSearchResponseDto> response
            ) {
                activeCalls.remove(call);
                if (response.isSuccessful() && response.body() != null && response.body().getProducts() != null) {
                    List<ProductDto> siblings = response.body().getProducts();
                    Log.i(TAG, "Cascata retornou " + siblings.size() + " irmãos.");
                    ProductDto bestSibling = null;

                    for (ProductDto sibling : siblings) {
                        // Ignora o mesmo produto se estiver incompleto
                        if (sibling.getCode() != null && sibling.getCode().equals(baseProduct.getCode())) {
                            continue;
                        }
                        // Prioridade 1: Irmão plenamente classificado (ANVISA + Nutri-Score/NOVA)
                        if (sibling.isFullyClassified()) {
                            bestSibling = sibling;
                            break;
                        }
                        // Prioridade 2: Irmão com pelo menos a tríade da ANVISA
                        if (sibling.hasAnvisaNutrients() && bestSibling == null) {
                            bestSibling = sibling;
                        } else if (sibling.hasValidNutrients() && bestSibling == null) {
                            bestSibling = sibling;
                        }
                    }

                    if (bestSibling != null) {
                        Log.i(TAG, "Reconsulta em cascata bem-sucedida! Herdados dados do irmão [" +
                                bestSibling.getCode() + "] - " + bestSibling.getProductName());
                        baseProduct.mergeFromSibling(bestSibling);
                    } else {
                        Log.w(TAG, "Nenhum irmão canônico com classificação superior encontrado na busca.");
                    }
                } else {
                    Log.w(TAG, "Resposta de busca em cascata vazia ou sem produtos.");
                }
                deliverSuccess(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, callback);
            }

            @Override
            public void onFailure(
                    @NonNull Call<ProductSearchResponseDto> call,
                    @NonNull Throwable t
            ) {
                activeCalls.remove(call);
                Log.w(TAG, "Falha na chamada da reconsulta em cascata: " + t.getMessage() + ". Entregando produto base.");
                deliverSuccess(originalBarcode, currentBarcode, fallbackBarcode, baseProduct, callback);
            }
        });
    }

    private String buildSearchTerm(ProductDto dto) {
        String name = dto.hasValidName() ? dto.getProductName() : null;
        String brand = (dto.getBrands() != null && !dto.getBrands().trim().isEmpty()) ? dto.getBrands() : null;

        if (name != null && brand != null && !name.toLowerCase().contains(brand.toLowerCase())) {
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
        Produto produto = ProductMapper.toDomain(productDto);

        // Salva no Cache L1 em memória sob todas as chaves associadas
        MEMORY_CACHE.put(originalBarcode, produto);
        MEMORY_CACHE.put(currentBarcode, produto);
        if (fallbackBarcode != null) {
            MEMORY_CACHE.put(fallbackBarcode, produto);
        }

        callback.onSuccess(produto);
    }
}

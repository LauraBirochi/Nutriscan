package br.edu.scanner.data.api;

import java.util.concurrent.TimeUnit;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Provedor do cliente HTTP e da instância do Retrofit para a API do Open Food Facts.
 */
public final class ApiClient {

    private static final String USER_AGENT = "Nutriscan - Android - Version 1.0 - (https://github.com/LauraBirochi/Nutriscan)";
    private static volatile OpenFoodFactsApi instance;
    private static volatile OkHttpClient glideOkHttpClient;

    private static volatile java.io.File cacheDirectory;

    private ApiClient() {
        // Singleton
    }

    /**
     * Inicializa o diretório de cache HTTP em disco do OkHttp (P-04).
     */
    public static void initCache(java.io.File cacheDir) {
        cacheDirectory = cacheDir;
        synchronized (ApiClient.class) {
            instance = null; // Reinicia para recriar o cliente com cache configurado
            glideOkHttpClient = null;
        }
    }

    /**
     * Fornece um OkHttpClient configurado com timeouts de 15s, ResilientDns e User-Agent
     * dedicado para o carregamento de imagens no Glide.
     */
    public static OkHttpClient getGlideOkHttpClient() {
        if (glideOkHttpClient == null) {
            synchronized (ApiClient.class) {
                if (glideOkHttpClient == null) {
                    Interceptor userAgentInterceptor = chain -> {
                        Request original = chain.request();
                        Request request = original.newBuilder()
                                .header("User-Agent", USER_AGENT)
                                .build();
                        return chain.proceed(request);
                    };

                    OkHttpClient.Builder builder = new OkHttpClient.Builder()
                            .dns(new ResilientDns())
                            .connectTimeout(15, TimeUnit.SECONDS)
                            .readTimeout(15, TimeUnit.SECONDS)
                            .writeTimeout(15, TimeUnit.SECONDS)
                            .retryOnConnectionFailure(true)
                            .addInterceptor(userAgentInterceptor);

                    if (cacheDirectory != null) {
                        java.io.File imageHttpCacheDir = new java.io.File(cacheDirectory, "glide_http_cache");
                        long cacheSize = 25L * 1024 * 1024; // 25 MB de cache para imagens
                        builder.cache(new okhttp3.Cache(imageHttpCacheDir, cacheSize));
                    }

                    glideOkHttpClient = builder.build();
                }
            }
        }
        return glideOkHttpClient;
    }

    public static OpenFoodFactsApi getApi() {
        if (instance == null) {
            synchronized (ApiClient.class) {
                if (instance == null) {
                    instance = createRetrofit().create(OpenFoodFactsApi.class);
                }
            }
        }
        return instance;
    }

    private static Retrofit createRetrofit() {
        // Interceptor para adicionar o cabeçalho User-Agent obrigatório pelas diretrizes do Open Food Facts
        Interceptor userAgentInterceptor = chain -> {
            Request original = chain.request();
            Request request = original.newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .build();
            return chain.proceed(request);
        };

        // P-02: Level.BASIC registra método, URL, código HTTP e duração em ms
        // sem serializar o corpo do JSON em strings, eliminando alto GC churn e gargalos de I/O.
        HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
        loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.BASIC);

        OkHttpClient.Builder okClientBuilder = new OkHttpClient.Builder()
                .dns(new ResilientDns())
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .addInterceptor(userAgentInterceptor)
                .addInterceptor(loggingInterceptor);

        // P-04: Cache em disco de 10 MB para requisições HTTP
        if (cacheDirectory != null) {
            java.io.File httpCacheDir = new java.io.File(cacheDirectory, "http_cache");
            long cacheSize = 10L * 1024 * 1024; // 10 MB
            okClientBuilder.cache(new okhttp3.Cache(httpCacheDir, cacheSize));
        }

        OkHttpClient okHttpClient = okClientBuilder.build();

        return new Retrofit.Builder()
                .baseUrl(OpenFoodFactsApi.BASE_URL)
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
    }
}

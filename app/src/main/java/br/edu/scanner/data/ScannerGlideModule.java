package br.edu.scanner.data;

import android.content.Context;

import androidx.annotation.NonNull;

import com.bumptech.glide.Glide;
import com.bumptech.glide.Registry;
import com.bumptech.glide.annotation.GlideModule;
import com.bumptech.glide.integration.okhttp3.OkHttpUrlLoader;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.module.AppGlideModule;

import java.io.InputStream;

import br.edu.scanner.data.api.ApiClient;

/**
 * Módulo customizado do Glide que integra o cliente OkHttp resiliente do NutriScan,
 * fornecendo timeout de 15 segundos, DNS resiliente com fallback, re-tentativas automáticas
 * e cache HTTP em disco para downloads de fotos do catálogo.
 */
@GlideModule
public final class ScannerGlideModule extends AppGlideModule {

    @Override
    public void registerComponents(@NonNull Context context, @NonNull Glide glide, @NonNull Registry registry) {
        registry.replace(
                GlideUrl.class,
                InputStream.class,
                new OkHttpUrlLoader.Factory(ApiClient.getGlideOkHttpClient())
        );
    }

    @Override
    public boolean isManifestParsingEnabled() {
        return false;
    }
}

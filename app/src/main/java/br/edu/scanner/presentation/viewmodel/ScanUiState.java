package br.edu.scanner.presentation.viewmodel;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.concurrent.atomic.AtomicBoolean;

import br.edu.scanner.model.Produto;

/**
 * Estado imutável da tela de escaneamento de código de barras.
 */
public class ScanUiState {

    public enum Status {
        IDLE,
        LOADING,
        SUCCESS,
        NOT_FOUND,
        ERROR,
        NO_NETWORK
    }

    private final Status status;
    private final String barcode;
    private final Produto produto;
    private final String errorMessage;
    private final AtomicBoolean feedbackConsumed = new AtomicBoolean(false);

    private ScanUiState(
            @NonNull Status status,
            @Nullable String barcode,
            @Nullable Produto produto,
            @Nullable String errorMessage
    ) {
        this.status = status;
        this.barcode = barcode;
        this.produto = produto;
        this.errorMessage = errorMessage;
    }

    public static ScanUiState idle() {
        return new ScanUiState(Status.IDLE, null, null, null);
    }

    public static ScanUiState loading(@NonNull String barcode) {
        return new ScanUiState(Status.LOADING, barcode, null, null);
    }

    public static ScanUiState success(@NonNull Produto produto) {
        return new ScanUiState(Status.SUCCESS, produto.getEan(), produto, null);
    }

    public static ScanUiState notFound(@Nullable String barcode) {
        return new ScanUiState(Status.NOT_FOUND, barcode, null, null);
    }

    public static ScanUiState error(@Nullable String barcode, @Nullable String errorMessage) {
        return new ScanUiState(Status.ERROR, barcode, null, errorMessage);
    }

    public static ScanUiState noNetwork() {
        return new ScanUiState(Status.NO_NETWORK, null, null, null);
    }

    @NonNull
    public Status getStatus() {
        return status;
    }

    @Nullable
    public String getBarcode() {
        return barcode;
    }

    @Nullable
    public Produto getProduto() {
        return produto;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    /**
     * Consome o evento único de feedback associado a este estado (ex.: exibição de Toast ou agendamento de timer),
     * impedindo reemissão após recriação da Activity.
     */
    public boolean consumeFeedbackEvent() {
        return feedbackConsumed.compareAndSet(false, true);
    }
}

package br.edu.scanner.analysis;

import androidx.annotation.NonNull;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;

import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Implementação de {@link ImageAnalysis.Analyzer} que integra o Google ML Kit Barcode Scanning.
 *
 * Responsabilidades únicas desta classe (SRP):
 *  - Receber frames brutos da câmera via CameraX.
 *  - Processar os frames com o ML Kit em thread de background.
 *  - Validar matematicamente o dígito verificador EAN via {@link EanValidator}.
 *  - Notificar o listener apenas para o primeiro código válido detectado (debounce).
 *  - Garantir o fechamento de {@link ImageProxy} em todos os caminhos de execução.
 *
 * Performance:
 *  - Restringe formatos para reduzir tempo de inferência por frame.
 *  - {@link AtomicBoolean} previne múltiplos disparos concorrentes sem custo de sincronização.
 *  - Toda a análise ocorre na thread do executor passado ao {@link ImageAnalysis}, nunca na Main Thread.
 */
public class BarcodeAnalyzer implements ImageAnalysis.Analyzer {

    private final BarcodeScanner scanner;
    private final BarcodeListener listener;

    /**
     * Flag atômica de debounce: ao detectar o primeiro código válido, para de processar frames
     * até que o chamador chame {@link #resume()} explicitamente (ex: ao fechar o dialog de resultado).
     */
    private final AtomicBoolean isPaused = new AtomicBoolean(false);

    /**
     * Número de detecções consecutivas necessárias para confirmar um código de barras 1D linear.
     * Elimina leituras fantasmas (phantom reads) causadas por reflexos metálicos (glare) e curvatura em latas cilíndricas.
     */
    private static final int REQUIRED_CONSECUTIVE_FRAMES = 2;
    private static final long CANDIDATE_TIMEOUT_MS = 800L;

    private String lastCandidateBarcode = null;
    private int consecutiveFrames = 0;
    private long lastCandidateTimestamp = 0L;

    BarcodeAnalyzer(@NonNull BarcodeScanner scanner, @NonNull BarcodeListener listener) {
        this.scanner = scanner;
        this.listener = listener;
    }

    /**
     * @param listener Callback que será invocado na Main Thread quando um código válido for detectado.
     */
    public BarcodeAnalyzer(@NonNull BarcodeListener listener) {
        this(createDefaultScanner(), listener);
    }

    private static BarcodeScanner createDefaultScanner() {
        // Restringir formatos melhora a latência de inferência por frame.
        // Apenas códigos de barras comerciais (EAN/UPC) são incluídos, evitando falsos disparos de QR Codes ou Code 128.
        BarcodeScannerOptions options = new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                        Barcode.FORMAT_EAN_13,
                        Barcode.FORMAT_EAN_8,
                        Barcode.FORMAT_UPC_A,
                        Barcode.FORMAT_UPC_E
                )
                .build();
        return BarcodeScanning.getClient(options);
    }

    @Override
    public void analyze(@NonNull ImageProxy imageProxy) {
        // Debounce: se já detectou um código, ignora frames seguintes até resume().
        if (isPaused.get()) {
            imageProxy.close();
            return;
        }

        android.media.Image mediaImage = imageProxy.getImage();
        if (mediaImage == null) {
            imageProxy.close();
            return;
        }

        InputImage image = InputImage.fromMediaImage(
                mediaImage,
                imageProxy.getImageInfo().getRotationDegrees()
        );

        scanner.process(image)
                .addOnSuccessListener(barcodes -> {
                    for (Barcode barcode : barcodes) {
                        String raw = barcode.getRawValue();
                        if (raw == null || raw.isEmpty()) continue;

                        // Validação matemática adicional do dígito verificador EAN.
                        // Nota: if-else em vez de switch expression para compatibilidade com Java 11.
                        boolean isValid;
                        int format = barcode.getFormat();
                        if (format == Barcode.FORMAT_EAN_13) {
                            isValid = EanValidator.isValidEan13(raw);
                        } else if (format == Barcode.FORMAT_UPC_A) {
                            isValid = EanValidator.isValidUpcA(raw);
                        } else if (format == Barcode.FORMAT_EAN_8) {
                            isValid = EanValidator.isValidEan8(raw);
                        } else {
                            isValid = EanValidator.isNumeric(raw);
                        }

                        if (!isValid) continue;

                        synchronized (this) {
                            long now = System.currentTimeMillis();
                            if (raw.equals(lastCandidateBarcode) && (now - lastCandidateTimestamp) <= CANDIDATE_TIMEOUT_MS) {
                                consecutiveFrames++;
                            } else {
                                lastCandidateBarcode = raw;
                                consecutiveFrames = 1;
                            }
                            lastCandidateTimestamp = now;

                            if (consecutiveFrames >= REQUIRED_CONSECUTIVE_FRAMES) {
                                if (isPaused.compareAndSet(false, true)) {
                                    lastCandidateBarcode = null;
                                    consecutiveFrames = 0;
                                    listener.onBarcodeDetected(raw, barcode.getFormat());
                                    break;
                                }
                            }
                        }
                    }
                })
                .addOnCompleteListener(task -> {
                    // CRÍTICO (CameraX): ImageProxy DEVE ser fechado em todos os caminhos,
                    // incluindo sucesso, falha e cancelamento — caso contrário o pipeline
                    // de frames trava e a PreviewView congela.
                    imageProxy.close();
                });
    }

    /**
     * Pausa manualmente a análise de frames.
     */
    public void pause() {
        synchronized (this) {
            lastCandidateBarcode = null;
            consecutiveFrames = 0;
            isPaused.set(true);
        }
    }

    /**
     * Retoma a análise de frames após o usuário dispensar o resultado.
     * Deve ser chamado pela Activity ao fechar o diálogo/resultado de escaneamento.
     */
    public void resume() {
        synchronized (this) {
            lastCandidateBarcode = null;
            consecutiveFrames = 0;
            lastCandidateTimestamp = 0L;
            isPaused.set(false);
        }
    }

    /**
     * Libera os recursos nativos do {@link BarcodeScanner}.
     * Deve ser chamado quando o analisador não for mais utilizado (ex: onDestroy da Activity).
     */
    public void close() {
        scanner.close();
    }
}

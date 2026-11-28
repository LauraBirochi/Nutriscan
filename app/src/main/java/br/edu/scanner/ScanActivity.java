package br.edu.scanner;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.Log;
import android.util.Size;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraControl;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import androidx.lifecycle.ViewModelProvider;

import br.edu.scanner.analysis.BarcodeAnalyzer;
import br.edu.scanner.analysis.BarcodeListener;
import br.edu.scanner.data.NetworkHelper;
import br.edu.scanner.model.Produto;
import br.edu.scanner.presentation.viewmodel.AppViewModelFactory;
import br.edu.scanner.presentation.viewmodel.ScanUiState;
import br.edu.scanner.presentation.viewmodel.ScanViewModel;

public class ScanActivity extends BaseActivity implements BarcodeListener {

    private static final String TAG = "ScanActivity";

    private ImageView buttonBack;
    private FrameLayout buttonTorch;
    private Button buttonScan;
    private PreviewView previewView;
    private View scanFrame;
    private FrameLayout overlayFeedback;
    private ImageView ivScanSuccessCheck;
    private ProgressBar scanProgress;
    private TextView textScanStatus;
    private TextView textScanSubStatus;
    private TextView textScanInstruction;
    private View viewScreenSuccessBorder;

    private Camera camera;
    private boolean isTorchOn = false;

    private ScanViewModel viewModel;
    private boolean hasNavigated = false;

    // Timeout de detecção quando a câmera aponta para um objeto sem código de barras válido
    private static final long SCAN_DETECTION_TIMEOUT_MS = 10_000L;
    private final android.os.Handler scanTimeoutHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable scanTimeoutRunnable = () -> {
        if ((viewModel == null || !viewModel.isLoading()) && !isFinishing() && !isDestroyed()) {
            if (textScanInstruction != null) {
                textScanInstruction.setText("Nenhum código de barras identificado. Aproxime o código EAN ou ajuste o foco.");
            }
            Toast.makeText(ScanActivity.this,
                    "Nenhum código de barras detectado até agora. Posicione o código dentro da moldura.",
                    Toast.LENGTH_LONG).show();
        }
    };
    private final Runnable resumeAnalyzerRunnable = this::resumeAnalyzerWithTimeout;
    private final Runnable errorRecoveryRunnable = () -> {
        if (!isFinishing() && !isDestroyed()) {
            if (viewModel != null) {
                viewModel.resetToIdle(false);
            }
            resumeAnalyzerWithTimeout();
        }
    };

    /**
     * Executor dedicado para análise de frames do ML Kit.
     * Nunca executa na Main Thread — criado aqui e encerrado em onDestroy().
     *
     * Performance: Single thread é suficiente pois o CameraX usa
     * STRATEGY_KEEP_ONLY_LATEST, descartando frames que chegam mais rápido
     * do que a inferência processa.
     */
    private ExecutorService analysisExecutor;

    /** Referência ao analisador para poder chamar resume() e close(). */
    private BarcodeAnalyzer barcodeAnalyzer;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    startCamera();
                } else {
                    Toast.makeText(this,
                            getString(R.string.permission_camera_required),
                            Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_scan);

        viewModel = new ViewModelProvider(this, AppViewModelFactory.getInstance(this))
                .get(ScanViewModel.class);
        viewModel.getUiState().observe(this, this::renderUiState);

        // Executor criado antes do bind da câmera.
        analysisExecutor = Executors.newSingleThreadExecutor();
        barcodeAnalyzer = new BarcodeAnalyzer(this);

        applySystemBarsPadding(findViewById(R.id.main), true);

        buttonBack          = findViewById(R.id.buttonBack);
        buttonTorch         = findViewById(R.id.buttonTorch);
        buttonScan          = findViewById(R.id.buttonScan);
        previewView         = findViewById(R.id.previewView);
        scanFrame           = findViewById(R.id.scanFrame);
        overlayFeedback     = findViewById(R.id.overlayFeedback);
        ivScanSuccessCheck  = findViewById(R.id.ivScanSuccessCheck);
        scanProgress        = findViewById(R.id.scanProgress);
        textScanStatus      = findViewById(R.id.textScanStatus);
        textScanSubStatus   = findViewById(R.id.textScanSubStatus);
        textScanInstruction = findViewById(R.id.textScanInstruction);
        viewScreenSuccessBorder = findViewById(R.id.viewScreenSuccessBorder);

        if (buttonBack != null) {
            buttonBack.setOnClickListener(v -> finish());
        }

        if (buttonTorch != null) {
            buttonTorch.setOnClickListener(v -> toggleTorch());
        }

        // Botão manual de scan: limpa cooldown, oculta feedback e retoma a análise.
        if (buttonScan != null) {
            buttonScan.setOnClickListener(v -> {
                if (viewModel.isLoading()) {
                    Toast.makeText(this, "Consulta já em andamento...", Toast.LENGTH_SHORT).show();
                    return;
                }
                scanTimeoutHandler.removeCallbacks(errorRecoveryRunnable);
                hideScreenSuccessBorder();
                viewModel.resetToIdle(true);
                Toast.makeText(this, getString(R.string.scan_analyzing), Toast.LENGTH_SHORT).show();
                if (barcodeAnalyzer != null) {
                    barcodeAnalyzer.resume();
                }
                startScanTimeout();
            });
        }

        checkCameraPermissionAndStart();
    }

    // -----------------------------------------------------------------------
    // BarcodeListener — chamado pelo BarcodeAnalyzer quando um código é lido
    // -----------------------------------------------------------------------

    @Override
    public void onBarcodeDetected(String rawValue, int format) {
        if (viewModel == null || hasNavigated) {
            return;
        }

        boolean accepted = viewModel.onBarcodeDetected(rawValue, NetworkHelper.isNetworkAvailable(this));
        if (!accepted) {
            if (!viewModel.isLoading() && barcodeAnalyzer != null) {
                barcodeAnalyzer.resume();
            }
            return;
        }

        Log.i(TAG, "CÓDIGO DETECTADO PELA CÂMERA: " + rawValue + " (formato: " + format + ")");
        cancelScanTimeout();
        scanTimeoutHandler.removeCallbacks(errorRecoveryRunnable);
        triggerHapticFeedback();
        showScreenSuccessBorder();

        // Pausa a câmera imediatamente para evitar processamento de frames em paralelo
        pauseAnalyzer();
    }

    private void pauseAnalyzer() {
        if (barcodeAnalyzer != null) {
            barcodeAnalyzer.pause();
        }
    }

    private void renderUiState(ScanUiState state) {
        if (state == null || isFinishing() || isDestroyed()) {
            return;
        }

        switch (state.getStatus()) {
            case IDLE:
                hideScreenSuccessBorder();
                setScanningUiState(false);
                break;

            case LOADING:
                pauseAnalyzer();
                showBarcodeIdentifiedAnimation();
                break;

            case NO_NETWORK:
                pauseAnalyzer();
                hideScreenSuccessBorder();
                cancelScanTimeout();
                setScanningUiState(false);
                if (state.consumeFeedbackEvent()) {
                    Toast.makeText(ScanActivity.this,
                            "Sem conexão com a internet. Verifique o Wi-Fi ou Dados Móveis do aparelho.",
                            Toast.LENGTH_LONG).show();
                    scanTimeoutHandler.removeCallbacks(errorRecoveryRunnable);
                    scanTimeoutHandler.postDelayed(errorRecoveryRunnable, 3000L);
                }
                break;

            case SUCCESS:
                if (hasNavigated) {
                    return;
                }
                Produto produto = state.getProduto();
                if (produto == null) {
                    return;
                }
                hasNavigated = true;
                cancelScanTimeout();
                setScanningUiState(false);

                Log.d(TAG, "Produto obtido: " + produto.getNome() +
                        " | Marca: " + produto.getMarca() +
                        " | Alertas ANVISA: " + produto.getAlertas().size());

                Intent intent = ProductDetailActivity.newIntent(ScanActivity.this, produto, true);
                startActivity(intent);
                finish();
                break;

            case NOT_FOUND:
                pauseAnalyzer();
                hideScreenSuccessBorder();
                cancelScanTimeout();
                String barcode = state.getBarcode() != null ? state.getBarcode() : "";
                Log.w(TAG, "Produto não encontrado para código: " + barcode);

                showTerminalOverlayFeedback(
                        "Produto não encontrado",
                        "Código " + barcode
                                + " sem cadastro completo.\nAponte para outro item e toque em ESCANEAR CÓDIGO."
                );
                if (scanFrame != null) {
                    scanFrame.setBackgroundResource(R.drawable.scan_frame);
                    scanFrame.setAlpha(1.0f);
                }
                if (textScanInstruction != null) {
                    textScanInstruction.setText("Toque em 'ESCANEAR CÓDIGO' para ler outro produto");
                }
                if (state.consumeFeedbackEvent()) {
                    Toast.makeText(ScanActivity.this,
                            "Produto não encontrado na base de dados.",
                            Toast.LENGTH_LONG).show();
                }
                break;

            case ERROR:
                pauseAnalyzer();
                hideScreenSuccessBorder();
                cancelScanTimeout();
                Log.e(TAG, "Erro na API: " + state.getErrorMessage());
                showTerminalOverlayFeedback(
                        "Não foi possível carregar",
                        "Tente novamente em instantes"
                );
                if (state.consumeFeedbackEvent()) {
                    Toast.makeText(ScanActivity.this,
                            "Erro ao consultar produto. Tente novamente.",
                            Toast.LENGTH_LONG).show();

                    // Aguarda 2.5s de cooldown antes de tentar ler novamente
                    scanTimeoutHandler.removeCallbacks(errorRecoveryRunnable);
                    scanTimeoutHandler.postDelayed(errorRecoveryRunnable, 2500L);
                }
                break;
        }
    }

    private void triggerHapticFeedback() {
        if (!PreferencesHelper.isVibrationEnabled(this)) {
            Log.d(TAG, "Vibração ao escanear ignorada (desativada nas configurações do app).");
            return;
        }

        try {
            Vibrator vibrator = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vibratorManager = (VibratorManager) getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vibratorManager != null) {
                    vibrator = vibratorManager.getDefaultVibrator();
                }
            }
            if (vibrator == null) {
                vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            }

            if (vibrator != null && vibrator.hasVibrator()) {
                VibrationEffect effect = VibrationEffect.createOneShot(130, 255);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    try {
                        // USAGE_ALARM ignora supressões de som de notificação do sistema
                        VibrationAttributes attributes = new VibrationAttributes.Builder()
                                .setUsage(VibrationAttributes.USAGE_ALARM)
                                .build();
                        vibrator.vibrate(effect, attributes);
                    } catch (Exception ex) {
                        // Fallback sem attributes caso a OEM restrinja USAGE_ALARM
                        vibrator.vibrate(effect);
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(effect);
                } else {
                    vibrator.vibrate(130);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Falha ao acionar motor físico de vibração", e);
        }

        // Fallback háptico na View
        runOnUiThread(() -> {
            View target = scanFrame != null ? scanFrame : previewView;
            if (target != null) {
                target.performHapticFeedback(
                        HapticFeedbackConstants.CONFIRM,
                        HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                );
            }
        });
    }

    private void showBarcodeIdentifiedAnimation() {
        if (scanFrame != null) {
            scanFrame.setBackgroundResource(R.drawable.scan_frame_success);
            scanFrame.setAlpha(1.0f);
        }
        if (textScanInstruction != null) {
            textScanInstruction.setText("Código lido! Consultando produto...");
        }
        if (overlayFeedback != null) {
            overlayFeedback.animate().cancel();
            overlayFeedback.setVisibility(View.VISIBLE);
            overlayFeedback.setAlpha(0f);
            overlayFeedback.animate().alpha(1f).setDuration(180).start();
        }
        if (scanProgress != null) {
            scanProgress.setVisibility(View.GONE);
        }
        if (textScanStatus != null) {
            textScanStatus.setText("Código identificado!");
        }
        if (textScanSubStatus != null) {
            textScanSubStatus.setText("Preparando busca...");
        }
        if (ivScanSuccessCheck != null) {
            ivScanSuccessCheck.animate().cancel();
            ivScanSuccessCheck.setVisibility(View.VISIBLE);
            ivScanSuccessCheck.setAlpha(0f);
            ivScanSuccessCheck.setScaleX(0.5f);
            ivScanSuccessCheck.setScaleY(0.5f);
            ivScanSuccessCheck.animate()
                    .alpha(1f)
                    .scaleX(1.15f)
                    .scaleY(1.15f)
                    .setDuration(220)
                    .withEndAction(() -> {
                        if (ivScanSuccessCheck != null) {
                            ivScanSuccessCheck.animate()
                                    .scaleX(1.0f)
                                    .scaleY(1.0f)
                                    .setDuration(80)
                                    .withEndAction(this::transitionToSearchingUi)
                                    .start();
                        }
                    })
                    .start();
        } else {
            transitionToSearchingUi();
        }
    }

    private void transitionToSearchingUi() {
        if (ivScanSuccessCheck != null) {
            ivScanSuccessCheck.animate()
                    .alpha(0f)
                    .scaleX(0.7f)
                    .scaleY(0.7f)
                    .setDuration(150)
                    .withEndAction(() -> {
                        if (ivScanSuccessCheck != null) {
                            ivScanSuccessCheck.setVisibility(View.GONE);
                        }
                        if (scanProgress != null) {
                            scanProgress.setVisibility(View.VISIBLE);
                            scanProgress.setAlpha(0f);
                            scanProgress.animate().alpha(1f).setDuration(150).start();
                        }
                        if (textScanStatus != null) {
                            textScanStatus.setText("Buscando produto...");
                        }
                        if (textScanSubStatus != null) {
                            textScanSubStatus.setText("Consultando tabela nutricional");
                        }
                    })
                    .start();
        } else {
            if (scanProgress != null) {
                scanProgress.setVisibility(View.VISIBLE);
            }
        }
    }

    private void setScanningUiState(boolean loading) {
        if (!loading) {
            if (overlayFeedback != null) {
                overlayFeedback.animate().cancel();
                overlayFeedback.setVisibility(View.GONE);
                overlayFeedback.setAlpha(1.0f);
            }
            if (ivScanSuccessCheck != null) {
                ivScanSuccessCheck.animate().cancel();
                ivScanSuccessCheck.setVisibility(View.GONE);
            }
            if (scanProgress != null) {
                scanProgress.animate().cancel();
                scanProgress.setVisibility(View.GONE);
            }
        }
        if (scanFrame != null) {
            scanFrame.setBackgroundResource(R.drawable.scan_frame);
            scanFrame.setAlpha(loading ? 0.35f : 1.0f);
        }
        if (textScanInstruction != null) {
            textScanInstruction.setText(loading
                    ? "Consultando informações do produto..."
                    : "Aponte a câmera para o código de barras");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hasNavigated = false;
        scanTimeoutHandler.removeCallbacks(errorRecoveryRunnable);
        ScanUiState currentState = viewModel != null ? viewModel.getUiState().getValue() : null;
        if (currentState != null
                && (currentState.getStatus() == ScanUiState.Status.LOADING
                || currentState.getStatus() == ScanUiState.Status.NOT_FOUND)) {
            pauseAnalyzer();
            return;
        }
        if (viewModel != null) {
            viewModel.resetToIdle(false);
        } else {
            setScanningUiState(false);
        }
        // Delay suave de 500ms para estabilização da visualização antes de retomar a análise de frames (A-01)
        if (barcodeAnalyzer != null) {
            scanTimeoutHandler.removeCallbacks(resumeAnalyzerRunnable);
            scanTimeoutHandler.postDelayed(resumeAnalyzerRunnable, 500);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        scanTimeoutHandler.removeCallbacks(resumeAnalyzerRunnable);
        scanTimeoutHandler.removeCallbacks(errorRecoveryRunnable);
        cancelScanTimeout();
        hideScreenSuccessBorder();
    }

    private void showScreenSuccessBorder() {
        if (viewScreenSuccessBorder == null) return;
        viewScreenSuccessBorder.animate().cancel();
        viewScreenSuccessBorder.setAlpha(0f);
        viewScreenSuccessBorder.setVisibility(View.VISIBLE);
        viewScreenSuccessBorder.animate()
                .alpha(1.0f)
                .setDuration(120)
                .withEndAction(() -> {
                    if (viewScreenSuccessBorder != null) {
                        viewScreenSuccessBorder.animate()
                                .alpha(0.7f)
                                .setDuration(250)
                                .start();
                    }
                })
                .start();
    }

    private void hideScreenSuccessBorder() {
        if (viewScreenSuccessBorder == null
                || viewScreenSuccessBorder.getVisibility() != View.VISIBLE) {
            return;
        }
        viewScreenSuccessBorder.animate().cancel();
        viewScreenSuccessBorder.animate()
                .alpha(0f)
                .setDuration(150)
                .withEndAction(() -> {
                    if (viewScreenSuccessBorder != null) {
                        viewScreenSuccessBorder.setVisibility(View.GONE);
                    }
                })
                .start();
    }

    private void startScanTimeout() {
        cancelScanTimeout();
        scanTimeoutHandler.postDelayed(scanTimeoutRunnable, SCAN_DETECTION_TIMEOUT_MS);
    }

    private void cancelScanTimeout() {
        scanTimeoutHandler.removeCallbacks(scanTimeoutRunnable);
    }

    /** Cancela animações residuais da confirmação e exibe mensagem de falha/não encontrado no overlay. */
    private void showTerminalOverlayFeedback(String status, String subStatus) {
        if (ivScanSuccessCheck != null) {
            ivScanSuccessCheck.animate().cancel();
            ivScanSuccessCheck.setVisibility(View.GONE);
        }
        if (scanProgress != null) {
            scanProgress.animate().cancel();
            scanProgress.setVisibility(View.GONE);
        }
        if (overlayFeedback != null) {
            overlayFeedback.animate().cancel();
            overlayFeedback.setVisibility(View.VISIBLE);
            overlayFeedback.setAlpha(1.0f);
        }
        if (textScanStatus != null) {
            textScanStatus.setText(status);
        }
        if (textScanSubStatus != null) {
            textScanSubStatus.setText(subStatus);
        }
    }

    private void resumeAnalyzerWithTimeout() {
        if (!isFinishing() && !isDestroyed() && barcodeAnalyzer != null) {
            barcodeAnalyzer.resume();
            startScanTimeout();
        }
    }

    // -----------------------------------------------------------------------
    // CameraX
    // -----------------------------------------------------------------------

    private void checkCameraPermissionAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                bindCameraUseCases(cameraProvider);
            } catch (ExecutionException | InterruptedException e) {
                Log.e(TAG, "Erro ao iniciar CameraX: " + e.getMessage(), e);
                Toast.makeText(this,
                        getString(R.string.camera_start_error),
                        Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bindCameraUseCases(@NonNull ProcessCameraProvider cameraProvider) {
        if (isDestroyed() || isFinishing()) return;

        cameraProvider.unbindAll();

        // UseCase 1: Preview — visualização ao vivo na PreviewView.
        Preview preview = new Preview.Builder().build();

        // P-01: ResolutionSelector forçando 720p (1280x720) como resolução ideal.
        // Elimina o processamento de frames em 1080p/4K, reduzindo consumo de CPU e latência em ~70%.
        ResolutionSelector resolutionSelector = new ResolutionSelector.Builder()
                .setResolutionStrategy(new ResolutionStrategy(
                        new Size(1280, 720),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                ))
                .build();

        // UseCase 2: ImageAnalysis — inferência ML Kit em background.
        // STRATEGY_KEEP_ONLY_LATEST descarta frames acumulados se a inferência
        // do frame anterior ainda não terminou, evitando crescimento descontrolado
        // do buffer e consumo excessivo de memória.
        ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setResolutionSelector(resolutionSelector)
                .build();

        // A análise ocorre no analysisExecutor (thread de background), nunca na Main Thread.
        imageAnalysis.setAnalyzer(analysisExecutor, barcodeAnalyzer);

        CameraSelector cameraSelector = new CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                .build();

        if (previewView != null) {
            preview.setSurfaceProvider(previewView.getSurfaceProvider());
        }

        try {
            // Bind simultâneo de Preview + ImageAnalysis ao ciclo de vida da Activity.
            camera = cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);
        } catch (Exception e) {
            Log.e(TAG, "Falha ao vincular câmera ao ciclo de vida: " + e.getMessage(), e);
            Toast.makeText(this,
                    getString(R.string.camera_bind_error),
                    Toast.LENGTH_SHORT).show();
        }
    }

    // -----------------------------------------------------------------------
    // Lanterna
    // -----------------------------------------------------------------------

    private void toggleTorch() {
        if (camera == null) {
            Toast.makeText(this, getString(R.string.torch_not_available), Toast.LENGTH_SHORT).show();
            return;
        }

        // Checagem de hardware: nem todos os dispositivos possuem unidade de flash.
        if (!camera.getCameraInfo().hasFlashUnit()) {
            Toast.makeText(this, getString(R.string.torch_not_available), Toast.LENGTH_SHORT).show();
            return;
        }

        CameraControl cameraControl = camera.getCameraControl();
        isTorchOn = !isTorchOn;
        cameraControl.enableTorch(isTorchOn);

        String status = isTorchOn
                ? getString(R.string.torch_on)
                : getString(R.string.torch_off);
        Toast.makeText(this, status, Toast.LENGTH_SHORT).show();
    }

    // -----------------------------------------------------------------------
    // Lifecycle — liberação de recursos
    // -----------------------------------------------------------------------

    @Override
    protected void onDestroy() {
        super.onDestroy();
        scanTimeoutHandler.removeCallbacksAndMessages(null);

        // Encerra o executor de análise de frames, liberando a thread de background.
        if (analysisExecutor != null) {
            analysisExecutor.shutdown();
        }

        // Libera os recursos nativos do BarcodeScanner do ML Kit.
        if (barcodeAnalyzer != null) {
            barcodeAnalyzer.close();
        }
    }
}

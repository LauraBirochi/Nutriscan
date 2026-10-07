package br.edu.scanner;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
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
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.common.Barcode;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import br.edu.scanner.analysis.BarcodeAnalyzer;
import br.edu.scanner.analysis.BarcodeListener;
import br.edu.scanner.data.repository.ProductCallback;
import br.edu.scanner.data.repository.ProductRepository;
import br.edu.scanner.data.repository.ProductRepositoryImpl;
import br.edu.scanner.model.Produto;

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

    private Camera camera;
    private boolean isTorchOn = false;

    // P-06: Flag para controle estrito de concorrência e evitar disparos simultâneos
    private volatile boolean isLoading = false;

    private ProductRepository productRepository;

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

        productRepository = new ProductRepositoryImpl();

        // Executor criado antes do bind da câmera.
        analysisExecutor = Executors.newSingleThreadExecutor();
        barcodeAnalyzer = new BarcodeAnalyzer(this);

        View mainView = findViewById(R.id.main);
        if (mainView != null) {
            int initialPaddingLeft   = mainView.getPaddingLeft();
            int initialPaddingTop    = mainView.getPaddingTop();
            int initialPaddingRight  = mainView.getPaddingRight();
            int initialPaddingBottom = mainView.getPaddingBottom();

            ViewCompat.setOnApplyWindowInsetsListener(mainView, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(
                        initialPaddingLeft   + systemBars.left,
                        initialPaddingTop    + systemBars.top,
                        initialPaddingRight  + systemBars.right,
                        initialPaddingBottom + systemBars.bottom
                );
                return insets;
            });
        }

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

        if (buttonBack != null) {
            buttonBack.setOnClickListener(v -> finish());
        }

        if (buttonTorch != null) {
            buttonTorch.setOnClickListener(v -> toggleTorch());
        }

        // Botão manual de scan: retoma a análise caso o analisador esteja pausado.
        if (buttonScan != null) {
            buttonScan.setOnClickListener(v -> {
                if (isLoading) {
                    Toast.makeText(this, "Consulta já em andamento...", Toast.LENGTH_SHORT).show();
                    return;
                }
                setScanningUiState(false);
                Toast.makeText(this, getString(R.string.scan_analyzing), Toast.LENGTH_SHORT).show();
                if (barcodeAnalyzer != null) {
                    barcodeAnalyzer.resume();
                }
            });
        }

        checkCameraPermissionAndStart();
    }

    // -----------------------------------------------------------------------
    // BarcodeListener — chamado pelo BarcodeAnalyzer quando um código é lido
    // -----------------------------------------------------------------------

    @Override
    public void onBarcodeDetected(String rawValue, int format) {
        // P-06: Impede múltiplos disparos concorrentes
        if (isLoading) {
            return;
        }
        isLoading = true;

        // P-05: Feedback tátil instantâneo (<15ms)
        triggerHapticFeedback();

        // Pausa a câmera imediatamente para evitar processamento de frames em paralelo
        if (barcodeAnalyzer != null) {
            barcodeAnalyzer.pause();
        }

        // O callback pode chegar de uma thread de background — garante UI na Main Thread.
        runOnUiThread(() -> {
            Log.i(TAG, "CÓDIGO DETECTADO PELA CÂMERA: " + rawValue + " (formato: " + format + ")");

            // Feedback visual imediato: animação de confirmação e sobreposição
            showBarcodeIdentifiedAnimation();

            if (!br.edu.scanner.data.NetworkHelper.isNetworkAvailable(ScanActivity.this)) {
                setScanningUiState(false);
                isLoading = false;
                Toast.makeText(ScanActivity.this,
                        "Sem conexão com a internet. Verifique o Wi-Fi ou Dados Móveis do aparelho.",
                        Toast.LENGTH_LONG).show();

                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                    if (barcodeAnalyzer != null && !isFinishing() && !isDestroyed()) {
                        barcodeAnalyzer.resume();
                    }
                }, 3000);
                return;
            }

            productRepository.getProductByBarcode(rawValue, new ProductCallback() {
                @Override
                public void onSuccess(Produto produto) {
                    runOnUiThread(() -> {
                        setScanningUiState(false);
                        isLoading = false;
                        if (isFinishing() || isDestroyed()) return;

                        Log.d(TAG, "Produto obtido: " + produto.getNome() +
                                " | Marca: " + produto.getMarca() +
                                " | Alertas ANVISA: " + produto.getAlertas().size());

                        Intent intent = ProductDetailActivity.newIntent(ScanActivity.this, produto);
                        startActivity(intent);
                    });
                }

                @Override
                public void onNotFound(String barcode) {
                    runOnUiThread(() -> {
                        isLoading = false;
                        if (isFinishing() || isDestroyed()) return;

                        Log.w(TAG, "Produto não encontrado");
                        if (textScanStatus != null) {
                            textScanStatus.setText("Produto não cadastrado");
                        }
                        if (textScanSubStatus != null) {
                            textScanSubStatus.setText("Tente apontar para outro item");
                        }
                        if (scanProgress != null) {
                            scanProgress.setVisibility(View.GONE);
                        }
                        Toast.makeText(ScanActivity.this,
                                "Produto não encontrado na base de dados.",
                                Toast.LENGTH_LONG).show();

                        // Aguarda 2.5s de cooldown antes de tentar ler novamente
                        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                            setScanningUiState(false);
                            if (barcodeAnalyzer != null && !isFinishing() && !isDestroyed()) {
                                barcodeAnalyzer.resume();
                            }
                        }, 2500);
                    });
                }

                @Override
                public void onError(String errorMessage) {
                    runOnUiThread(() -> {
                        isLoading = false;
                        if (isFinishing() || isDestroyed()) return;

                        Log.e(TAG, "Erro na API: " + errorMessage);
                        if (textScanStatus != null) {
                            textScanStatus.setText("Não foi possível carregar");
                        }
                        if (textScanSubStatus != null) {
                            textScanSubStatus.setText("Tente novamente em instantes");
                        }
                        if (scanProgress != null) {
                            scanProgress.setVisibility(View.GONE);
                        }
                        Toast.makeText(ScanActivity.this,
                                "Erro ao consultar produto. Tente novamente.",
                                Toast.LENGTH_LONG).show();

                        // Aguarda 2.5s de cooldown antes de tentar ler novamente
                        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                            setScanningUiState(false);
                            if (barcodeAnalyzer != null && !isFinishing() && !isDestroyed()) {
                                barcodeAnalyzer.resume();
                            }
                        }, 2500);
                    });
                }
            });
        });
    }

    private void triggerHapticFeedback() {
        if (!PreferencesHelper.isVibrationEnabled(this)) {
            return;
        }

        // Aciona o motor de vibração físico do dispositivo diretamente
        try {
            Vibrator vibrator;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vibratorManager = (VibratorManager) getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                vibrator = vibratorManager != null ? vibratorManager.getDefaultVibrator() : null;
            } else {
                vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            }

            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(70, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    vibrator.vibrate(70);
                }
            }
        } catch (Exception ignored) {
        }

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
        isLoading = false;
        setScanningUiState(false);
        if (barcodeAnalyzer != null) {
            barcodeAnalyzer.resume();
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

        // P-06: Cancela requisições ativas de rede para evitar vazamento
        if (productRepository != null) {
            productRepository.cancelPendingRequests();
        }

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

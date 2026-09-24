package br.edu.scanner;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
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

public class ScanActivity extends BaseActivity implements BarcodeListener {

    private static final String TAG = "ScanActivity";

    private ImageView buttonBack;
    private FrameLayout buttonTorch;
    private Button buttonScan;
    private PreviewView previewView;

    private Camera camera;
    private boolean isTorchOn = false;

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

        buttonBack  = findViewById(R.id.buttonBack);
        buttonTorch = findViewById(R.id.buttonTorch);
        buttonScan  = findViewById(R.id.buttonScan);
        previewView = findViewById(R.id.previewView);

        if (buttonBack != null) {
            buttonBack.setOnClickListener(v -> finish());
        }

        if (buttonTorch != null) {
            buttonTorch.setOnClickListener(v -> toggleTorch());
        }

        // Botão manual de scan: retoma a análise caso o analisador esteja pausado.
        if (buttonScan != null) {
            buttonScan.setOnClickListener(v -> {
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
        // O callback pode chegar de uma thread de background — garante UI na Main Thread.
        runOnUiThread(() -> {
            String message = getString(R.string.barcode_detected, rawValue);
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            Log.d(TAG, "Código detectado: " + rawValue + " (formato: " + format + ")");

            // TODO (Fase 2): Abrir BottomSheetDialog com os detalhes do produto
            // via Open Food Facts API passando rawValue como argumento.
        });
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

        // UseCase 2: ImageAnalysis — inferência ML Kit em background.
        // STRATEGY_KEEP_ONLY_LATEST descarta frames acumulados se a inferência
        // do frame anterior ainda não terminou, evitando crescimento descontrolado
        // do buffer e consumo excessivo de memória.
        ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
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

package br.edu.scanner;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import br.edu.scanner.analysis.NutritionOcrParser;
import br.edu.scanner.model.Nutrientes;

public class OcrScanActivity extends BaseActivity {

    private static final String TAG = "OcrScanActivity";
    public static final String EXTRA_NUTRIENTES_RESULT = "extra_nutrientes";

    private ImageView buttonBack;
    private PreviewView ocrPreviewView;
    private View ocrScanFrame;
    private ProgressBar ocrProgress;
    private Button buttonCaptureOcr;

    private ImageCapture imageCapture;
    private TextRecognizer textRecognizer;
    private ExecutorService cameraExecutor;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    startCamera();
                } else {
                    Toast.makeText(this,
                            getString(R.string.permission_camera_required),
                            Toast.LENGTH_LONG).show();
                    finish();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ocr_scan);

        cameraExecutor = Executors.newSingleThreadExecutor();
        textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);

        View mainView = findViewById(R.id.main);
        if (mainView != null) {
            int pLeft = mainView.getPaddingLeft();
            int pTop = mainView.getPaddingTop();
            int pRight = mainView.getPaddingRight();
            int pBottom = mainView.getPaddingBottom();

            ViewCompat.setOnApplyWindowInsetsListener(mainView, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(
                        pLeft + systemBars.left,
                        pTop + systemBars.top,
                        pRight + systemBars.right,
                        pBottom + systemBars.bottom
                );
                return insets;
            });
        }

        buttonBack = findViewById(R.id.buttonBack);
        ocrPreviewView = findViewById(R.id.ocrPreviewView);
        ocrScanFrame = findViewById(R.id.ocrScanFrame);
        ocrProgress = findViewById(R.id.ocrProgress);
        buttonCaptureOcr = findViewById(R.id.buttonCaptureOcr);

        if (buttonBack != null) {
            buttonBack.setOnClickListener(v -> finish());
        }

        if (buttonCaptureOcr != null) {
            buttonCaptureOcr.setOnClickListener(v -> captureAndProcessOcr());
        }

        checkCameraPermissionAndStart();
    }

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

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(ocrPreviewView.getSurfaceProvider());

                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build();

                CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture);

            } catch (ExecutionException | InterruptedException e) {
                Log.e(TAG, "Erro ao inicializar câmera para OCR: " + e.getMessage(), e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void captureAndProcessOcr() {
        if (imageCapture == null) return;

        setLoadingState(true);

        imageCapture.takePicture(cameraExecutor, new ImageCapture.OnImageCapturedCallback() {
            @OptIn(markerClass = ExperimentalGetImage.class)
            @Override
            public void onCaptureSuccess(@NonNull ImageProxy imageProxy) {
                android.media.Image mediaImage = imageProxy.getImage();
                if (mediaImage != null) {
                    InputImage inputImage = InputImage.fromMediaImage(
                            mediaImage,
                            imageProxy.getImageInfo().getRotationDegrees()
                    );

                    textRecognizer.process(inputImage)
                            .addOnSuccessListener(visionText -> {
                                imageProxy.close();
                                String fullText = visionText.getText();
                                Log.d(TAG, "OCR concluído. Texto reconhecido:\n" + fullText);

                                Nutrientes nutrientes = NutritionOcrParser.parse(fullText);

                                runOnUiThread(() -> {
                                    if (nutrientes.getValorEnergeticoKcal() > 0
                                            || nutrientes.getAcucaresTotaisG() > 0
                                            || nutrientes.getGordurasTotaisG() > 0
                                            || nutrientes.getSodioMg() > 0) {

                                        if (ocrScanFrame != null && PreferencesHelper.isVibrationEnabled(OcrScanActivity.this)) {
                                            ocrScanFrame.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                                        }

                                        Toast.makeText(OcrScanActivity.this, "Tabela nutricional identificada com sucesso!", Toast.LENGTH_SHORT).show();

                                        Intent resultIntent = new Intent();
                                        resultIntent.putExtra(EXTRA_NUTRIENTES_RESULT, nutrientes);
                                        setResult(RESULT_OK, resultIntent);
                                        finish();
                                    } else {
                                        setLoadingState(false);
                                        Toast.makeText(OcrScanActivity.this,
                                                "Não foi possível identificar valores na tabela. Tente aproximar ou focar melhor.",
                                                Toast.LENGTH_LONG).show();
                                    }
                                });
                            })
                            .addOnFailureListener(e -> {
                                imageProxy.close();
                                runOnUiThread(() -> {
                                    setLoadingState(false);
                                    Toast.makeText(OcrScanActivity.this, "Falha na leitura: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                });
                            });
                } else {
                    imageProxy.close();
                    runOnUiThread(() -> setLoadingState(false));
                }
            }

            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                runOnUiThread(() -> {
                    setLoadingState(false);
                    Toast.makeText(OcrScanActivity.this, "Erro ao capturar imagem: " + exception.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void setLoadingState(boolean loading) {
        if (ocrProgress != null) {
            ocrProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        }
        if (buttonCaptureOcr != null) {
            buttonCaptureOcr.setEnabled(!loading);
            buttonCaptureOcr.setText(loading ? "Lendo Rótulo..." : "Ler Tabela Nutricional");
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
        if (textRecognizer != null) {
            textRecognizer.close();
        }
    }
}

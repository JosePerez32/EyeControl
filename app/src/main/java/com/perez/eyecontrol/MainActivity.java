package com.perez.eyecontrol;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ImageFormat;
import android.media.Image;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutionException;
import java.util.List;

// Añade estos imports
import com.perez.eyecontrol.EyeGestureClassifier.EyeGesture;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;


public class MainActivity extends AppCompatActivity {
    private static final int CAMERA_PERMISSION_CODE = 100;
    private static final String TAG = "EyeControl";

    private PreviewView previewView;
    private TextView statusText;
    private FaceLandmarkDetector faceDetector;
    private EyeGestureClassifier gestureClassifier;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        previewView = findViewById(R.id.previewView);
        statusText = findViewById(R.id.statusText);

        // Inicializar detector nativo
        try {
            faceDetector = new FaceLandmarkDetector(this);
            gestureClassifier = new EyeGestureClassifier();
            Log.i(TAG, "Detectores inicializados correctamente");
        } catch (IOException e) {
            Log.e(TAG, "Error cargando modelo: " + e.getMessage());
            Toast.makeText(this, "Error cargando modelo de detección", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        // Pedir permisos de cámara
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_CODE);
        } else {
            startCamera();
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setTargetResolution(new android.util.Size(640, 480))
                        .build();

                imageAnalysis.setAnalyzer(ContextCompat.getMainExecutor(this),
                        image -> {
                            long startTime = System.currentTimeMillis();
                            processImage(image);
                            long endTime = System.currentTimeMillis();
                            Log.d(TAG, "Tiempo procesamiento: " + (endTime - startTime) + "ms");
                        });

                CameraSelector cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA;

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);

                Log.i(TAG, "Cámara iniciada correctamente");

            } catch (ExecutionException | InterruptedException e) {
                Log.e(TAG, "Error iniciando cámara: " + e.getMessage());
                Toast.makeText(this, "Error iniciando cámara", Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void processImage(ImageProxy image) {
        try {
            // Convertir ImageProxy a Bitmap
            Bitmap bitmap = imageProxyToBitmap(image);
            if (bitmap == null) {
                image.close();
                return;
            }

            // Detectar landmarks faciales
            List<NormalizedLandmark> landmarks = faceDetector.detect(bitmap);

            if (landmarks != null && !landmarks.isEmpty()) {
                // Clasificar gestos oculares
                EyeGesture detected = gestureClassifier.classify(landmarks);

                runOnUiThread(() -> {
                    updateUI(detected);
                    executeAction(detected);
                });
            }

        } catch (Exception e) {
            Log.e(TAG, "Error procesando imagen: " + e.getMessage());
        } finally {
            image.close();
        }
    }

    private Bitmap imageProxyToBitmap(ImageProxy image) {
        ImageProxy.PlaneProxy[] planes = image.getPlanes();  // ← Cambiado
        ByteBuffer yBuffer = planes[0].getBuffer();
        ByteBuffer uBuffer = planes[1].getBuffer();
        ByteBuffer vBuffer = planes[2].getBuffer();

        int ySize = yBuffer.remaining();
        int uSize = uBuffer.remaining();
        int vSize = vBuffer.remaining();

        byte[] nv21 = new byte[ySize + uSize + vSize];

        yBuffer.get(nv21, 0, ySize);
        vBuffer.get(nv21, ySize, vSize);
        uBuffer.get(nv21, ySize + vSize, uSize);

        android.graphics.YuvImage yuvImage = new android.graphics.YuvImage(
                nv21, ImageFormat.NV21, image.getWidth(), image.getHeight(), null);

        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        yuvImage.compressToJpeg(
                new android.graphics.Rect(0, 0, image.getWidth(), image.getHeight()),
                100, out);

        byte[] imageBytes = out.toByteArray();
        return android.graphics.BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
    }

    private void updateUI(EyeGesture gesture) {
        String text = "Detectado: ";
        switch(gesture) {
            case LOOK_LEFT:
                text += "Mirando izquierda";
                break;
            case LOOK_RIGHT:
                text += "Mirando derecha";
                break;
            case BLINK:
                text += "Parpadeo";
                break;
            case DOUBLE_BLINK:
                text += "Parpadeo doble";
                break;
            default:
                text += "Centro";
        }
        statusText.setText(text);
    }

    private void executeAction(EyeGesture gesture) {
        switch(gesture) {
            case LOOK_LEFT:
                Toast.makeText(this, "❤️ LIKE", Toast.LENGTH_SHORT).show();
                break;
            case LOOK_RIGHT:
                Toast.makeText(this, "⬇️ SIGUIENTE", Toast.LENGTH_SHORT).show();
                break;
            case DOUBLE_BLINK:
                Toast.makeText(this, "⏸️ PAUSA", Toast.LENGTH_SHORT).show();
                break;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_CODE && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            Toast.makeText(this, "Permiso de cámara denegado", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (faceDetector != null) {
            faceDetector.close();
        }
    }
}
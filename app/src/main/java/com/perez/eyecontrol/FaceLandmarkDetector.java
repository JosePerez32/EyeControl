package com.perez.eyecontrol;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.Log;
import androidx.annotation.NonNull;

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.vision.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerOptions;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.framework.image.BitmapImageBuilder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class FaceLandmarkDetector {
    private FaceLandmarker faceLandmarker;
    private static final String TAG = "FaceLandmarkDetector";
    private List<NormalizedLandmark> lastDetectedLandmarks = new ArrayList<>();
    private final Object lock = new Object();

    public FaceLandmarkDetector(Context context) throws IOException {
        initializeDetector(context);
    }

    private void initializeDetector(Context context) throws IOException {
        BaseOptions baseOptions =
                BaseOptions.builder()
                        .setModelAssetPath("face_landmarker.task")
                        .build();

        FaceLandmarkerOptions options = FaceLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setNumFaces(1)
                .setMinFaceDetectionConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .setRunningMode(RunningMode.IMAGE) // ← Cambia a IMAGE
                .build();

        faceLandmarker = FaceLandmarker.createFromOptions(context, options);
    }

    public List<NormalizedLandmark> detect(Bitmap bitmap) {
        if (faceLandmarker == null || bitmap == null) {
            return null;
        }

        try {
            MPImage mpImage = new BitmapImageBuilder(bitmap).build();

            ImageProcessingOptions options = ImageProcessingOptions.builder()
                    .setRotationDegrees(0)
                    .build();

            // Limpiar landmarks anteriores
            synchronized(lock) {
                lastDetectedLandmarks.clear();
            }

            // Detectar de forma síncrona (para simplificar)
            FaceLandmarkerResult result = faceLandmarker.detect(mpImage);

            if (result != null && !result.faceLandmarks().isEmpty()) {
                synchronized(lock) {
                    lastDetectedLandmarks = result.faceLandmarks().get(0);
                }
            }

            return lastDetectedLandmarks;

        } catch (Exception e) {
            Log.e(TAG, "Error detectando: " + e.getMessage());
            return null;
        }
    }


    public void close() {
        if (faceLandmarker != null) {
            faceLandmarker.close();
            Log.i(TAG, "Detector cerrado");
        }
    }
}
package com.perez.eyecontrol;

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import java.util.List;

public class EyeGestureClassifier {

    public enum EyeGesture {
        LOOK_LEFT, LOOK_RIGHT, BLINK, DOUBLE_BLINK, CENTER
    }

    // Variables para detección de parpadeo
    private int blinkCounter = 0;
    private long lastBlinkTime = 0;
    private static final long BLINK_COOLDOWN = 300; // ms
    private static final float EAR_THRESHOLD = 0.2f;

    public EyeGesture classify(List<NormalizedLandmark> landmarks) {
        if (landmarks == null || landmarks.size() < 468) {
            return EyeGesture.CENTER;
        }

        // 1. Detectar parpadeo
        float ear = calculateEAR(landmarks);
        EyeGesture blinkGesture = detectBlink(ear);
        if (blinkGesture != null) {
            return blinkGesture;
        }

        // 2. Detectar dirección de mirada
        return detectGazeDirection(landmarks);
    }

    private float calculateEAR(List<NormalizedLandmark> landmarks) {
        // Índices para Eye Aspect Ratio (EAR)
        // Ojo izquierdo
        float leftEyeVertical1 = distance(landmarks.get(159), landmarks.get(145));
        float leftEyeVertical2 = distance(landmarks.get(158), landmarks.get(153));
        float leftEyeHorizontal = distance(landmarks.get(33), landmarks.get(133));

        // Ojo derecho
        float rightEyeVertical1 = distance(landmarks.get(386), landmarks.get(374));
        float rightEyeVertical2 = distance(landmarks.get(385), landmarks.get(380));
        float rightEyeHorizontal = distance(landmarks.get(362), landmarks.get(263));

        // EAR promedio
        float leftEAR = (leftEyeVertical1 + leftEyeVertical2) / (2.0f * leftEyeHorizontal);
        float rightEAR = (rightEyeVertical1 + rightEyeVertical2) / (2.0f * rightEyeHorizontal);

        return (leftEAR + rightEAR) / 2.0f;
    }

    private EyeGesture detectBlink(float ear) {
        long currentTime = System.currentTimeMillis();

        if (ear < EAR_THRESHOLD) {
            if (currentTime - lastBlinkTime > BLINK_COOLDOWN) {
                blinkCounter++;
                lastBlinkTime = currentTime;

                if (blinkCounter == 2) {
                    blinkCounter = 0;
                    return EyeGesture.DOUBLE_BLINK;
                }
            }
        } else {
            if (blinkCounter == 1 && currentTime - lastBlinkTime > 1000) {
                blinkCounter = 0;
                return EyeGesture.BLINK;
            }
        }

        return null;
    }

    private EyeGesture detectGazeDirection(List<NormalizedLandmark> landmarks) {
        // Índices de MediaPipe para ojos
        int[] leftEyeIndices = {33, 133, 157, 158, 159, 160, 161, 173};
        int[] rightEyeIndices = {362, 263, 384, 385, 386, 387, 388, 466};

        // Calcular centro de ojos
        float leftEyeX = averageX(landmarks, leftEyeIndices);
        float rightEyeX = averageX(landmarks, rightEyeIndices);
        float eyeCenterX = (leftEyeX + rightEyeX) / 2;

        // Umbrales ajustables
        if (eyeCenterX < 0.45) {
            return EyeGesture.LOOK_LEFT;
        } else if (eyeCenterX > 0.55) {
            return EyeGesture.LOOK_RIGHT;
        }

        return EyeGesture.CENTER;
    }

    private float averageX(List<NormalizedLandmark> landmarks, int[] indices) {
        float sum = 0;
        for (int idx : indices) {
            if (idx < landmarks.size()) {
                sum += landmarks.get(idx).x();
            }
        }
        return sum / indices.length;
    }

    private float distance(NormalizedLandmark p1, NormalizedLandmark p2) {
        float dx = p1.x() - p2.x();
        float dy = p1.y() - p2.y();
        float dz = p1.z() - p2.z();
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
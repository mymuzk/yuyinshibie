package com.capswriter;

import com.k2fsa.sherpa.onnx.*;

import java.io.File;

/**
 * Simple test for sherpa-onnx API
 */
public class SimpleSherpaTest {
    static {
        try {
            // Load required native libraries from JNI version
            System.loadLibrary("onnxruntime");
            System.loadLibrary("sherpa-onnx-jni");
            System.out.println("Native libraries loaded successfully");
        } catch (UnsatisfiedLinkError e) {
            System.err.println("Failed to load native libraries: " + e.getMessage());
        }
    }
    
    public static void main(String[] args) {
        try {
            System.out.println("=== Simple Sherpa-ONNX Test ===");
            
            // Check if model files exist (use absolute paths)
            String modelPath = new File("models/paraformer-offline-zh/model.int8.onnx").getAbsolutePath();
            String tokensPath = new File("models/paraformer-offline-zh/tokens.txt").getAbsolutePath();
            
            File modelFile = new File(modelPath);
            File tokensFile = new File(tokensPath);
            
            if (!modelFile.exists()) {
                System.err.println("Model file not found: " + modelPath);
                System.err.println("Current working directory: " + new File(".").getAbsolutePath());
                return;
            }
            
            if (!tokensFile.exists()) {
                System.err.println("Tokens file not found: " + tokensPath);
                return;
            }
            
            System.out.println("Model file size: " + modelFile.length() + " bytes");
            System.out.println("Tokens file size: " + tokensFile.length() + " bytes");
            
            // Create minimal config
            OfflineParaformerModelConfig paraformerConfig = new OfflineParaformerModelConfig.Builder()
                .setModel(modelPath)
                .build();
            
            System.out.println("OK Paraformer config created");
            
            OfflineModelConfig offlineModelConfig = new OfflineModelConfig.Builder()
                .setParaformer(paraformerConfig)
                .setTokens(tokensPath)
                .build();
            
            System.out.println("OK Offline model config created");
            
            // Create minimal recognizer config
            OfflineRecognizerConfig config = new OfflineRecognizerConfig.Builder()
                .setOfflineModelConfig(offlineModelConfig)
                .setDecodingMethod("greedy_search")
                .build();
            
            System.out.println("OK Recognizer config created");
            
            // Create recognizer with config
            OfflineRecognizer recognizer = new OfflineRecognizer(config);
            System.out.println("OK Recognizer created successfully!");
            
            // Test creating stream
            OfflineStream stream = recognizer.createStream();
            System.out.println("OK Stream created successfully!");
            
            // Test with dummy audio data
            float[] dummyAudio = new float[16000]; // 1 second of audio
            for (int i = 0; i < dummyAudio.length; i++) {
                dummyAudio[i] = (float) Math.sin(2 * Math.PI * 440 * i / 16000); // 440Hz tone
            }
            
            stream.acceptWaveform(dummyAudio, 16000);
            System.out.println("OK Audio waveform accepted");
            
            recognizer.decode(stream);
            System.out.println("OK Decoding completed");
            
            OfflineRecognizerResult result = recognizer.getResult(stream);
            if (result != null) {
                System.out.println("OK Recognition result: '" + result.getText() + "'");
                System.out.println("Result tokens: " + result.getTokens().length);
            } else {
                System.out.println("OK Recognition result: null (expected for dummy audio)");
            }
            
            // Cleanup
            stream.release();
            recognizer.release();
            System.out.println("OK Cleanup completed");
            
            System.out.println("\nAll tests passed! Sherpa-ONNX integration is working!");
            
        } catch (Exception e) {
            System.err.println("Test failed: " + e.getMessage());
            e.printStackTrace();
        }
    }
}

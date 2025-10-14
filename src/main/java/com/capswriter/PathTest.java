package com.capswriter;

import java.io.File;

/**
 * Test file paths for sherpa-onnx
 */
public class PathTest {
    public static void main(String[] args) {
        System.out.println("=== Path Verification Test ===");
        
        // Test config file
        String configPath = "sherpa_config.json";
        File configFile = new File(configPath);
        System.out.println("Config file exists: " + configFile.exists());
        System.out.println("Config file absolute path: " + configFile.getAbsolutePath());
        
        // Test model file
        String modelPath = "models/paraformer-offline-zh/model.int8.onnx";
        File modelFile = new File(modelPath);
        System.out.println("Model file exists: " + modelFile.exists());
        System.out.println("Model file absolute path: " + modelFile.getAbsolutePath());
        
        // Test tokens file
        String tokensPath = "models/paraformer-offline-zh/tokens.txt";
        File tokensFile = new File(tokensPath);
        System.out.println("Tokens file exists: " + tokensFile.exists());
        System.out.println("Tokens file absolute path: " + tokensFile.getAbsolutePath());
        
        // Test current working directory
        System.out.println("Current working directory: " + System.getProperty("user.dir"));
    }
}

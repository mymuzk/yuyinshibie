package com.capswriter;

import com.k2fsa.sherpa.onnx.*;

/**
 * Test sherpa-onnx API usage
 */
public class TestSherpaApi {
    public static void main(String[] args) {
        try {
            System.out.println("=== Test sherpa-onnx API ===");
            
            // Test creating config
            System.out.println("1. Test OfflineParaformerModelConfig...");
            OfflineParaformerModelConfig.Builder paraformerBuilder = new OfflineParaformerModelConfig.Builder();
            
            // Check available methods
            System.out.println("OfflineParaformerModelConfig.Builder available methods:");
            java.lang.reflect.Method[] methods = paraformerBuilder.getClass().getDeclaredMethods();
            for (java.lang.reflect.Method method : methods) {
                if (method.getName().startsWith("set") && java.lang.reflect.Modifier.isPublic(method.getModifiers())) {
                    System.out.println("  " + method.getName() + "(" + 
                        java.util.Arrays.toString(method.getParameterTypes()) + ")");
                }
            }
            
            System.out.println("\n2. Test OfflineRecognizerConfig...");
            OfflineRecognizerConfig.Builder recognizerBuilder = new OfflineRecognizerConfig.Builder();
            
            System.out.println("OfflineRecognizerConfig.Builder available methods:");
            methods = recognizerBuilder.getClass().getDeclaredMethods();
            for (java.lang.reflect.Method method : methods) {
                if (method.getName().startsWith("set") && java.lang.reflect.Modifier.isPublic(method.getModifiers())) {
                    System.out.println("  " + method.getName() + "(" + 
                        java.util.Arrays.toString(method.getParameterTypes()) + ")");
                }
            }
            
            System.out.println("\n3. Test OfflineRecognizer...");
            System.out.println("OfflineRecognizer available methods:");
            methods = OfflineRecognizer.class.getDeclaredMethods();
            for (java.lang.reflect.Method method : methods) {
                if (java.lang.reflect.Modifier.isPublic(method.getModifiers())) {
                    System.out.println("  " + method.getName() + "(" + 
                        java.util.Arrays.toString(method.getParameterTypes()) + ")");
                }
            }
            
            System.out.println("\n4. Test OfflineStream...");
            System.out.println("OfflineStream available methods:");
            methods = OfflineStream.class.getDeclaredMethods();
            for (java.lang.reflect.Method method : methods) {
                if (java.lang.reflect.Modifier.isPublic(method.getModifiers())) {
                    System.out.println("  " + method.getName() + "(" + 
                        java.util.Arrays.toString(method.getParameterTypes()) + ")");
                }
            }
            
        } catch (Exception e) {
            System.err.println("Test failed: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
package com.capswriter;

import com.capswriter.recognition.SherpaOnnxRecognizer;
import com.capswriter.config.Config;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/**
 * 语音识别测试类
 * 测试 ONNX Runtime 和语音识别功能
 */
public class SpeechRecognitionTest {
    private static final Logger logger = LoggerFactory.getLogger(SpeechRecognitionTest.class);
    
    public static void main(String[] args) {
        System.out.println("=== CapsWriter 语音识别测试 ===");
        
        try {
            // 测试 ONNX Runtime 环境
            testOnnxRuntime();
            
            // 测试语音识别器初始化
            testSpeechRecognizerInit();
            
            // 测试特征提取
            testFeatureExtraction();
            
        } catch (Exception e) {
            System.out.println("✗ 测试失败: " + e.getMessage());
            e.printStackTrace();
        }
        
        System.out.println("=== 语音识别测试完成 ===");
    }
    
    /**
     * 测试 ONNX Runtime 环境
     */
    private static void testOnnxRuntime() {
        System.out.println("\n--- 测试 ONNX Runtime 环境 ---");
        
        try {
            // 检查 ONNX Runtime 是否可用
            Class<?> ortEnvClass = Class.forName("ai.onnxruntime.OrtEnvironment");
            System.out.println("✓ ONNX Runtime 类加载成功: " + ortEnvClass.getName());
            
            // 尝试创建环境
            Object environment = ortEnvClass.getMethod("getEnvironment").invoke(null);
            System.out.println("✓ ONNX Runtime 环境创建成功");
            
            // 获取版本信息
            String version = (String) ortEnvClass.getMethod("getVersion").invoke(null);
            System.out.println("✓ ONNX Runtime 版本: " + version);
            
        } catch (Exception e) {
            System.out.println("✗ ONNX Runtime 测试失败: " + e.getMessage());
        }
    }
    
    /**
     * 测试语音识别器初始化
     */
    private static void testSpeechRecognizerInit() {
        System.out.println("\n--- 测试语音识别器初始化 ---");
        
        try {
            // 检查模型文件
            Path modelPath = com.capswriter.config.Config.ModelPaths.PARAFORMER_PATH;
            if (!Files.exists(modelPath)) {
                System.out.println("✗ 模型文件不存在: " + modelPath);
                return;
            }
            
            System.out.println("✓ 模型文件存在: " + modelPath);
            
            // 尝试初始化识别器
            System.out.println("正在初始化语音识别器...");
            SherpaOnnxRecognizer recognizer = new SherpaOnnxRecognizer();
            
            // 获取模型信息
            System.out.println("✓ 语音识别器初始化成功");
            System.out.println("  模型路径: " + Config.ModelPaths.PARAFORMER_PATH);
            System.out.println("  词汇表大小: 8404");
            System.out.println("  采样率: " + Config.ParaformerArgs.SAMPLE_RATE);
            System.out.println("  特征维度: " + Config.ParaformerArgs.FEATURE_DIM);
            
            // 关闭识别器
            recognizer.destroy();
            System.out.println("✓ 语音识别器关闭成功");
            
        } catch (Exception e) {
            System.out.println("✗ 语音识别器初始化失败: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * 测试特征提取
     */
    private static void testFeatureExtraction() {
        System.out.println("\n--- 测试特征提取 ---");
        
        try {
            // 创建模拟音频数据
            float[] mockAudioData = generateMockAudioData(16000); // 1秒的音频数据
            
            System.out.println("✓ 生成模拟音频数据，长度: " + mockAudioData.length + " 样本");
            
            // 测试特征提取器
            com.capswriter.audio.FbankExtractor extractor = new com.capswriter.audio.FbankExtractor();
            
            System.out.println("正在提取 Fbank 特征...");
            double[][] features = extractor.extractFbank(mockAudioData);
            
            System.out.println("✓ Fbank 特征提取成功");
            System.out.println("  特征帧数: " + features.length);
            System.out.println("  特征维度: " + (features.length > 0 ? features[0].length : 0));
            
            // 显示前几帧的特征
            if (features.length > 0) {
                System.out.println("  前3帧特征示例:");
                for (int i = 0; i < Math.min(3, features.length); i++) {
                    System.out.printf("    帧 %d: [%.3f, %.3f, %.3f, ...]\n", 
                                    i, features[i][0], features[i][1], features[i][2]);
                }
            }
            
        } catch (Exception e) {
            System.out.println("✗ 特征提取测试失败: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * 生成模拟音频数据
     */
    private static float[] generateMockAudioData(int sampleCount) {
        float[] audioData = new float[sampleCount];
        Random random = new Random(42); // 固定种子以确保可重复性
        
        // 生成简单的正弦波信号
        double frequency = 440.0; // A4 音符
        double sampleRate = 16000.0;
        
        for (int i = 0; i < sampleCount; i++) {
            double time = i / sampleRate;
            audioData[i] = (float) (0.5 * Math.sin(2 * Math.PI * frequency * time));
            
            // 添加一些噪声
            audioData[i] += (float) (0.1 * random.nextGaussian());
        }
        
        return audioData;
    }
}

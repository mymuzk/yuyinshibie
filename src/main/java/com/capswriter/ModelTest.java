package com.capswriter;

import com.capswriter.config.Config;
import com.capswriter.recognition.SherpaOnnxRecognizer;
import com.capswriter.text.HotWordProcessor;
import com.capswriter.text.TextFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 模型测试类
 * 验证模型文件是否正确加载
 */
public class ModelTest {
    private static final Logger logger = LoggerFactory.getLogger(ModelTest.class);
    
    public static void main(String[] args) {
        System.out.println("=== CapsWriter 模型测试 ===");
        
        // 测试模型文件
        testModelFiles();
        
        // 测试热词系统
        testHotWordSystem();
        
        // 测试文本格式化
        testTextFormatting();
        
        System.out.println("=== 模型测试完成 ===");
    }
    
    /**
     * 测试模型文件
     */
    private static void testModelFiles() {
        System.out.println("\n--- 测试模型文件 ---");
        
        // 检查 Paraformer 模型
        Path paraformerModel = Config.ModelPaths.PARAFORMER_PATH;
        Path paraformerTokens = Config.ModelPaths.TOKENS_PATH;
        
        System.out.println("Paraformer 模型路径: " + paraformerModel);
        System.out.println("Paraformer 词汇表路径: " + paraformerTokens);
        
        if (Files.exists(paraformerModel)) {
            try {
                long modelSize = Files.size(paraformerModel);
                System.out.println("✓ Paraformer 模型文件存在，大小: " + (modelSize / 1024 / 1024) + " MB");
            } catch (IOException e) {
                System.out.println("✗ 无法读取模型文件大小: " + e.getMessage());
            }
        } else {
            System.out.println("✗ Paraformer 模型文件不存在");
        }
        
        if (Files.exists(paraformerTokens)) {
            try {
                long tokensCount = Files.lines(paraformerTokens).count();
                System.out.println("✓ Paraformer 词汇表存在，词汇数量: " + tokensCount);
            } catch (IOException e) {
                System.out.println("✗ 无法读取词汇表: " + e.getMessage());
            }
        } else {
            System.out.println("✗ Paraformer 词汇表不存在");
        }
        
        // 检查标点符号模型
        Path puncModelDir = Config.ModelPaths.PUNC_MODEL_DIR;
        System.out.println("标点符号模型目录: " + puncModelDir);
        
        if (Files.exists(puncModelDir)) {
            System.out.println("✓ 标点符号模型目录存在");
            try {
                Files.list(puncModelDir).forEach(file -> {
                    System.out.println("  - " + file.getFileName());
                });
            } catch (IOException e) {
                System.out.println("✗ 无法列出标点符号模型文件: " + e.getMessage());
            }
        } else {
            System.out.println("✗ 标点符号模型目录不存在");
        }
    }
    
    /**
     * 测试热词系统
     */
    private static void testHotWordSystem() {
        System.out.println("\n--- 测试热词系统 ---");
        
        HotWordProcessor processor = new HotWordProcessor();
        
        try {
            // 测试中文热词
            if (Files.exists(Config.Paths.HOT_ZH_FILE)) {
                processor.loadChineseHotWords(Config.Paths.HOT_ZH_FILE);
                System.out.println("✓ 中文热词加载成功");
            } else {
                System.out.println("✗ 中文热词文件不存在: " + Config.Paths.HOT_ZH_FILE);
            }
            
            // 测试英文热词
            if (Files.exists(Config.Paths.HOT_EN_FILE)) {
                processor.loadEnglishHotWords(Config.Paths.HOT_EN_FILE);
                System.out.println("✓ 英文热词加载成功");
            } else {
                System.out.println("✗ 英文热词文件不存在: " + Config.Paths.HOT_EN_FILE);
            }
            
            // 测试热词规则
            if (Files.exists(Config.Paths.HOT_RULE_FILE)) {
                processor.loadHotWordRules(Config.Paths.HOT_RULE_FILE);
                System.out.println("✓ 热词规则加载成功");
            } else {
                System.out.println("✗ 热词规则文件不存在: " + Config.Paths.HOT_RULE_FILE);
            }
            
            // 显示统计信息
            HotWordProcessor.HotWordStats stats = processor.getStats();
            System.out.println("热词统计: " + stats);
            
        } catch (IOException e) {
            System.out.println("✗ 热词系统测试失败: " + e.getMessage());
        }
    }
    
    /**
     * 测试文本格式化
     */
    private static void testTextFormatting() {
        System.out.println("\n--- 测试文本格式化 ---");
        
        TextFormatter formatter = new TextFormatter();
        
        // 测试中英文间隔调整
        String testText1 = "这是test文本";
        String result1 = formatter.adjustSpacing(testText1);
        System.out.println("中英文间隔测试:");
        System.out.println("  输入: " + testText1);
        System.out.println("  输出: " + result1);
        
        // 测试中文数字转换
        String testText2 = "一二三";
        String result2 = formatter.convertChineseNumbers(testText2);
        System.out.println("中文数字转换测试:");
        System.out.println("  输入: " + testText2);
        System.out.println("  输出: " + result2);
        
        // 测试标点符号处理
        String testText3 = "这是测试文本，。";
        String result3 = formatter.processPunctuation(testText3);
        System.out.println("标点符号处理测试:");
        System.out.println("  输入: " + testText3);
        System.out.println("  输出: " + result3);
        
        // 测试完整格式化
        String testText4 = "这是test文本一二三，。";
        String result4 = formatter.formatText(testText4, true, true, true);
        System.out.println("完整格式化测试:");
        System.out.println("  输入: " + testText4);
        System.out.println("  输出: " + result4);
    }
}

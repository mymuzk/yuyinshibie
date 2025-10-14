package com.capswriter;

import com.capswriter.text.TextFormatter;
import com.capswriter.text.HotWordProcessor;

/**
 * 简单的功能测试类
 */
public class SimpleTest {
    public static void main(String[] args) {
        System.out.println("=== CapsWriter Offline Java 版本测试 ===");
        
        // 测试文本格式化
        testTextFormatter();
        
        // 测试热词处理
        testHotWordProcessor();
        
        System.out.println("=== 测试完成 ===");
    }
    
    private static void testTextFormatter() {
        System.out.println("\n--- 测试文本格式化 ---");
        
        TextFormatter formatter = new TextFormatter();
        
        // 测试中英文间隔调整
        String input1 = "这是test文本";
        String result1 = formatter.adjustSpacing(input1);
        System.out.println("输入: " + input1);
        System.out.println("输出: " + result1);
        
        // 测试中文数字转换
        String input2 = "一二三";
        String result2 = formatter.convertChineseNumbers(input2);
        System.out.println("输入: " + input2);
        System.out.println("输出: " + result2);
        
        // 测试标点符号处理
        String input3 = "这是测试文本，。";
        String result3 = formatter.processPunctuation(input3);
        System.out.println("输入: " + input3);
        System.out.println("输出: " + result3);
    }
    
    private static void testHotWordProcessor() {
        System.out.println("\n--- 测试热词处理 ---");
        
        HotWordProcessor processor = new HotWordProcessor();
        
        // 测试基本文本处理
        String input = "这是测试文本";
        String result = processor.processText(input);
        System.out.println("输入: " + input);
        System.out.println("输出: " + result);
        
        // 显示统计信息
        HotWordProcessor.HotWordStats stats = processor.getStats();
        System.out.println("热词统计: " + stats);
    }
}

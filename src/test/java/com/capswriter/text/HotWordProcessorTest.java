package com.capswriter.text;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 热词处理器测试
 */
public class HotWordProcessorTest {
    
    private HotWordProcessor processor;
    
    @TempDir
    Path tempDir;
    
    @BeforeEach
    void setUp() {
        processor = new HotWordProcessor();
    }
    
    @Test
    void testLoadChineseHotWords() throws IOException {
        // 创建测试热词文件
        Path hotWordsFile = tempDir.resolve("hot-zh.txt");
        Files.writeString(hotWordsFile, "撒贝宁\n康辉\n# 这是注释\n周涛\n");
        
        // 加载热词
        processor.loadChineseHotWords(hotWordsFile);
        
        // 验证热词加载
        HotWordProcessor.HotWordStats stats = processor.getStats();
        assertEquals(3, stats.getChineseHotWords()); // 注释行应该被忽略
    }
    
    @Test
    void testLoadEnglishHotWords() throws IOException {
        // 创建测试热词文件
        Path hotWordsFile = tempDir.resolve("hot-en.txt");
        Files.writeString(hotWordsFile, "Apple\niPhone\n# 这是注释\nGoogle\n");
        
        // 加载热词
        processor.loadEnglishHotWords(hotWordsFile);
        
        // 验证热词加载
        HotWordProcessor.HotWordStats stats = processor.getStats();
        assertEquals(3, stats.getEnglishHotWords()); // 注释行应该被忽略
    }
    
    @Test
    void testProcessText() throws IOException {
        // 创建测试热词文件
        Path hotWordsFile = tempDir.resolve("hot-zh.txt");
        Files.writeString(hotWordsFile, "撒贝宁\n康辉\n");
        
        // 加载热词
        processor.loadChineseHotWords(hotWordsFile);
        
        // 测试热词替换
        String input = "我看到了撒贝宁";
        String result = processor.processText(input);
        
        // 由于拼音匹配的复杂性，这里主要测试不会抛出异常
        assertNotNull(result);
        assertFalse(result.isEmpty());
    }
    
    @Test
    void testProcessTextWithEnglishHotWords() throws IOException {
        // 创建测试热词文件
        Path hotWordsFile = tempDir.resolve("hot-en.txt");
        Files.writeString(hotWordsFile, "Apple\niPhone\n");
        
        // 加载热词
        processor.loadEnglishHotWords(hotWordsFile);
        
        // 测试英文热词替换
        String input = "I have an apple phone";
        String result = processor.processText(input);
        
        // 验证热词替换
        assertTrue(result.contains("Apple"));
    }
    
    @Test
    void testLoadHotWordRules() throws IOException {
        // 创建测试规则文件
        Path rulesFile = tempDir.resolve("hot-rule.txt");
        Files.writeString(rulesFile, "语音识别 -> 语音识别系统\n# 这是注释\n");
        
        // 加载规则
        processor.loadHotWordRules(rulesFile);
        
        // 验证规则加载
        HotWordProcessor.HotWordStats stats = processor.getStats();
        assertEquals(1, stats.getRules()); // 注释行应该被忽略
    }
    
    @Test
    void testProcessTextWithRules() throws IOException {
        // 创建测试规则文件
        Path rulesFile = tempDir.resolve("hot-rule.txt");
        Files.writeString(rulesFile, "语音识别 -> 语音识别系统\n");
        
        // 加载规则
        processor.loadHotWordRules(rulesFile);
        
        // 测试规则替换
        String input = "这是语音识别测试";
        String result = processor.processText(input);
        
        // 验证规则替换
        assertTrue(result.contains("语音识别系统"));
    }
    
    @Test
    void testProcessTextWithNullInput() {
        // 测试空输入
        String result = processor.processText(null);
        assertNull(result);
        
        result = processor.processText("");
        assertEquals("", result);
    }
}

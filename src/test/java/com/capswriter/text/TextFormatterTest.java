package com.capswriter.text;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 文本格式化器测试
 */
public class TextFormatterTest {
    
    private TextFormatter formatter;
    
    @BeforeEach
    void setUp() {
        formatter = new TextFormatter();
    }
    
    @Test
    void testAdjustSpacing() {
        // 测试中英文间隔调整
        String input = "这是test文本";
        String expected = "这是 test 文本";
        String result = formatter.adjustSpacing(input);
        assertEquals(expected, result);
    }
    
    @Test
    void testConvertChineseNumbers() {
        // 测试中文数字转换
        String input = "一二三";
        String expected = "123";
        String result = formatter.convertChineseNumbers(input);
        assertEquals(expected, result);
    }
    
    @Test
    void testProcessPunctuation() {
        // 测试标点符号处理
        String input = "这是测试文本，。";
        String expected = "这是测试文本";
        String result = formatter.processPunctuation(input);
        assertEquals(expected, result);
    }
    
    @Test
    void testFormatText() {
        // 测试完整格式化
        String input = "这是test文本一二三，。";
        String result = formatter.formatText(input, true, true, true);
        
        // 应该包含空格调整和数字转换
        assertTrue(result.contains("test"));
        assertTrue(result.contains("123"));
        assertFalse(result.endsWith("，。"));
    }
    
    @Test
    void testSplitSentences() {
        // 测试句子分割
        String input = "这是第一句。这是第二句！这是第三句？";
        String[] sentences = formatter.splitSentences(input);
        
        assertEquals(3, sentences.length);
        assertEquals("这是第一句", sentences[0]);
        assertEquals("这是第二句", sentences[1]);
        assertEquals("这是第三句", sentences[2]);
    }
    
    @Test
    void testCleanText() {
        // 测试文本清理
        String input = "这是   测试   文本\n\n\n";
        String expected = "这是 测试 文本";
        String result = formatter.cleanText(input);
        assertEquals(expected, result);
    }
}

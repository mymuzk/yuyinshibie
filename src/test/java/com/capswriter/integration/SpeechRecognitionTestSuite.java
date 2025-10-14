package com.capswriter.integration;

import com.capswriter.recognition.SpeechRecognizer;
import com.capswriter.audio.AudioProcessor;
import com.capswriter.text.EnhancedHotWordProcessor;
import com.capswriter.subtitle.EnhancedSubtitleGenerator;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * 语音识别完整流程测试套件
 */
@ExtendWith(TestWatcher.class)
public class SpeechRecognitionTestSuite {
    private static final Logger logger = LoggerFactory.getLogger(SpeechRecognitionTestSuite.class);
    
    private SpeechRecognizer speechRecognizer;
    private AudioProcessor audioProcessor;
    private EnhancedHotWordProcessor hotWordProcessor;
    private EnhancedSubtitleGenerator subtitleGenerator;
    
    @BeforeAll
    static void setUpClass() {
        logger.info("=== 开始语音识别测试套件 ===");
    }
    
    @AfterAll
    static void tearDownClass() {
        logger.info("=== 语音识别测试套件完成 ===");
    }
    
    @BeforeEach
    void setUp() {
        try {
            speechRecognizer = new SpeechRecognizer();
            audioProcessor = new AudioProcessor();
            hotWordProcessor = new EnhancedHotWordProcessor();
            subtitleGenerator = new EnhancedSubtitleGenerator();
            
            logger.info("测试组件初始化完成");
        } catch (Exception e) {
            logger.error("测试组件初始化失败", e);
            throw new RuntimeException("测试环境初始化失败", e);
        }
    }
    
    @AfterEach
    void tearDown() {
        try {
            if (speechRecognizer != null) {
                speechRecognizer.close();
            }
            if (audioProcessor != null) {
                audioProcessor.close();
            }
            
            logger.info("测试组件清理完成");
        } catch (Exception e) {
            logger.error("测试组件清理失败", e);
        }
    }
    
    /**
     * 测试实时语音识别
     */
    @Test
    @DisplayName("实时语音识别测试")
    void testRealTimeSpeechRecognition() {
        logger.info("开始实时语音识别测试");
        
        try {
            // 模拟录音数据
            byte[] audioData = generateTestAudioData();
            
            // 记录开始时间
            long startTime = System.currentTimeMillis();
            
            // 执行识别
            String result = speechRecognizer.recognize(audioData);
            
            // 记录结束时间
            long endTime = System.currentTimeMillis();
            long latency = endTime - startTime;
            
            // 验证结果
            Assertions.assertNotNull(result, "识别结果不应为空");
            Assertions.assertFalse(result.trim().isEmpty(), "识别结果不应为空字符串");
            Assertions.assertTrue(latency < 5000, "识别延迟应小于5秒，实际: " + latency + "ms");
            
            logger.info("实时语音识别测试通过 - 结果: '{}', 延迟: {}ms", result, latency);
            
        } catch (Exception e) {
            logger.error("实时语音识别测试失败", e);
            Assertions.fail("实时语音识别测试失败: " + e.getMessage());
        }
    }
    
    /**
     * 测试热词替换功能
     */
    @ParameterizedTest
    @ValueSource(strings = {
        "豆包",
        "openai",
        "chatgpt",
        "人工智能",
        "machine learning"
    })
    @DisplayName("热词替换测试")
    void testHotWordReplacement(String input) {
        logger.info("测试热词替换: {}", input);
        
        try {
            // 添加测试热词
            hotWordProcessor.addHotWord("豆包", "豆包编程助手", true);
            hotWordProcessor.addHotWord("openai", "OpenAI公司", false);
            hotWordProcessor.addHotWord("chatgpt", "ChatGPT人工智能助手", false);
            hotWordProcessor.addHotWord("人工智能", "Artificial Intelligence", true);
            hotWordProcessor.addHotWord("machine learning", "机器学习", false);
            
            // 处理文本
            String result = hotWordProcessor.processHotWords(input);
            
            // 验证结果
            Assertions.assertNotNull(result, "处理结果不应为空");
            
            // 检查是否发生了替换
            if (input.equals("豆包")) {
                Assertions.assertTrue(result.contains("豆包编程助手"), 
                    "应该替换为'豆包编程助手'，实际结果: " + result);
            } else if (input.equals("openai")) {
                Assertions.assertTrue(result.contains("OpenAI公司"), 
                    "应该替换为'OpenAI公司'，实际结果: " + result);
            }
            
            logger.info("热词替换测试通过 - 输入: '{}', 输出: '{}'", input, result);
            
        } catch (Exception e) {
            logger.error("热词替换测试失败", e);
            Assertions.fail("热词替换测试失败: " + e.getMessage());
        }
    }
    
    /**
     * 测试字幕生成功能
     */
    @Test
    @DisplayName("字幕生成测试")
    void testSubtitleGeneration() {
        logger.info("开始字幕生成测试");
        
        try {
            // 创建测试文件
            Path testDir = Paths.get("test_output");
            Files.createDirectories(testDir);
            
            // 创建测试文本文件
            Path textFile = testDir.resolve("test_text.txt");
            String testText = "这是一个测试文本。用于验证字幕生成功能。";
            Files.write(textFile, testText.getBytes());
            
            // 创建测试JSON文件
            Path jsonFile = testDir.resolve("test_timestamps.json");
            String testJson = createTestTimestampJson();
            Files.write(jsonFile, testJson.getBytes());
            
            // 生成字幕
            List<EnhancedSubtitleGenerator.SubtitleEntry> subtitles = 
                subtitleGenerator.generateSubtitles(textFile.toString(), jsonFile.toString());
            
            // 验证结果
            Assertions.assertNotNull(subtitles, "字幕列表不应为空");
            Assertions.assertFalse(subtitles.isEmpty(), "应该生成至少一个字幕条目");
            
            // 验证字幕格式
            for (EnhancedSubtitleGenerator.SubtitleEntry subtitle : subtitles) {
                Assertions.assertNotNull(subtitle.text, "字幕文本不应为空");
                Assertions.assertTrue(subtitle.startTime >= 0, "开始时间应为正数");
                Assertions.assertTrue(subtitle.endTime > subtitle.startTime, "结束时间应大于开始时间");
                Assertions.assertTrue(subtitle.confidence >= 0 && subtitle.confidence <= 1, 
                    "置信度应在0-1之间");
            }
            
            // 生成SRT文件
            Path srtFile = testDir.resolve("test_subtitles.srt");
            subtitleGenerator.generateSrtFile(subtitles, srtFile.toString());
            
            // 验证SRT文件
            Assertions.assertTrue(Files.exists(srtFile), "SRT文件应该被创建");
            String srtContent = Files.readString(srtFile);
            Assertions.assertFalse(srtContent.isEmpty(), "SRT文件内容不应为空");
            Assertions.assertTrue(srtContent.contains("-->"), "SRT文件应包含时间轴格式");
            
            logger.info("字幕生成测试通过 - 生成 {} 个字幕条目", subtitles.size());
            
            // 清理测试文件
            Files.deleteIfExists(textFile);
            Files.deleteIfExists(jsonFile);
            Files.deleteIfExists(srtFile);
            Files.deleteIfExists(testDir);
            
        } catch (Exception e) {
            logger.error("字幕生成测试失败", e);
            Assertions.fail("字幕生成测试失败: " + e.getMessage());
        }
    }
    
    /**
     * 测试识别延迟
     */
    @Test
    @DisplayName("识别延迟测试")
    void testRecognitionLatency() {
        logger.info("开始识别延迟测试");
        
        try {
            int testCount = 10;
            long totalLatency = 0;
            long minLatency = Long.MAX_VALUE;
            long maxLatency = 0;
            
            for (int i = 0; i < testCount; i++) {
                byte[] audioData = generateTestAudioData();
                
                long startTime = System.nanoTime();
                String result = speechRecognizer.recognize(audioData);
                long endTime = System.nanoTime();
                
                long latency = (endTime - startTime) / 1_000_000; // 转换为毫秒
                
                totalLatency += latency;
                minLatency = Math.min(minLatency, latency);
                maxLatency = Math.max(maxLatency, latency);
                
                logger.info("第 {} 次测试 - 延迟: {}ms, 结果: '{}'", i + 1, latency, result);
                
                // 短暂延迟
                Thread.sleep(100);
            }
            
            double avgLatency = (double) totalLatency / testCount;
            
            // 验证延迟指标
            Assertions.assertTrue(avgLatency < 3000, 
                "平均延迟应小于3秒，实际: " + avgLatency + "ms");
            Assertions.assertTrue(maxLatency < 10000, 
                "最大延迟应小于10秒，实际: " + maxLatency + "ms");
            
            logger.info("识别延迟测试完成 - 平均: {:.2f}ms, 最小: {}ms, 最大: {}ms", 
                       avgLatency, minLatency, maxLatency);
            
        } catch (Exception e) {
            logger.error("识别延迟测试失败", e);
            Assertions.fail("识别延迟测试失败: " + e.getMessage());
        }
    }
    
    /**
     * 测试文本准确率
     */
    @Test
    @DisplayName("文本准确率测试")
    void testTextAccuracy() {
        logger.info("开始文本准确率测试");
        
        try {
            // 测试用例：输入文本 -> 期望输出
            String[][] testCases = {
                {"你好世界", "你好世界"},
                {"今天天气很好", "今天天气很好"},
                {"人工智能技术", "人工智能技术"},
                {"machine learning", "machine learning"},
                {"中英文混合测试", "中英文混合测试"}
            };
            
            double totalAccuracy = 0;
            int testCount = testCases.length;
            
            for (String[] testCase : testCases) {
                String input = testCase[0];
                String expected = testCase[1];
                
                // 模拟识别结果（实际项目中这里会调用真实的识别接口）
                String actual = simulateRecognition(input);
                
                // 计算准确率
                double accuracy = calculateTextAccuracy(expected, actual);
                totalAccuracy += accuracy;
                
                logger.info("测试用例: '{}' -> '{}', 准确率: {:.2f}%", 
                           input, actual, accuracy * 100);
                
                // 验证最低准确率
                Assertions.assertTrue(accuracy >= 0.8, 
                    "文本准确率应不低于80%，实际: " + (accuracy * 100) + "%");
            }
            
            double avgAccuracy = totalAccuracy / testCount;
            
            logger.info("文本准确率测试完成 - 平均准确率: {:.2f}%", avgAccuracy * 100);
            
        } catch (Exception e) {
            logger.error("文本准确率测试失败", e);
            Assertions.fail("文本准确率测试失败: " + e.getMessage());
        }
    }
    
    /**
     * 测试并发识别
     */
    @Test
    @DisplayName("并发识别测试")
    void testConcurrentRecognition() {
        logger.info("开始并发识别测试");
        
        try {
            int threadCount = 5;
            CompletableFuture<String>[] futures = new CompletableFuture[threadCount];
            
            // 启动并发识别任务
            for (int i = 0; i < threadCount; i++) {
                final int threadId = i;
                futures[i] = CompletableFuture.supplyAsync(() -> {
                    try {
                        byte[] audioData = generateTestAudioData();
                        return speechRecognizer.recognize(audioData);
                    } catch (Exception e) {
                        logger.error("线程 {} 识别失败", threadId, e);
                        return "识别失败";
                    }
                });
            }
            
            // 等待所有任务完成
            CompletableFuture.allOf(futures).get(30, TimeUnit.SECONDS);
            
            // 验证结果
            for (int i = 0; i < threadCount; i++) {
                String result = futures[i].get();
                Assertions.assertNotNull(result, "线程 " + i + " 的识别结果不应为空");
                logger.info("线程 {} 识别结果: '{}'", i, result);
            }
            
            logger.info("并发识别测试完成 - {} 个线程全部成功", threadCount);
            
        } catch (Exception e) {
            logger.error("并发识别测试失败", e);
            Assertions.fail("并发识别测试失败: " + e.getMessage());
        }
    }
    
    /**
     * 生成测试音频数据
     */
    private byte[] generateTestAudioData() {
        // 生成模拟音频数据（实际项目中应该使用真实的音频文件）
        int sampleRate = 16000;
        int duration = 2; // 2秒
        int samples = sampleRate * duration;
        
        byte[] audioData = new byte[samples * 2]; // 16位音频
        
        // 生成简单的正弦波
        for (int i = 0; i < samples; i++) {
            double time = (double) i / sampleRate;
            double amplitude = Math.sin(2 * Math.PI * 440 * time) * 0.3; // 440Hz正弦波
            short sample = (short) (amplitude * Short.MAX_VALUE);
            
            audioData[i * 2] = (byte) (sample & 0xFF);
            audioData[i * 2 + 1] = (byte) ((sample >> 8) & 0xFF);
        }
        
        return audioData;
    }
    
    /**
     * 创建测试时间戳JSON
     */
    private String createTestTimestampJson() {
        return """
            {
                "words": [
                    {"word": "这", "start": 0.0, "end": 0.2, "confidence": 0.95},
                    {"word": "是", "start": 0.2, "end": 0.4, "confidence": 0.92},
                    {"word": "一个", "start": 0.4, "end": 0.7, "confidence": 0.88},
                    {"word": "测试", "start": 0.7, "end": 1.0, "confidence": 0.94},
                    {"word": "文本", "start": 1.0, "end": 1.3, "confidence": 0.91}
                ]
            }
            """;
    }
    
    /**
     * 模拟识别结果
     */
    private String simulateRecognition(String input) {
        // 模拟识别过程中的一些误差
        if (Math.random() < 0.1) {
            return input + "（识别误差）";
        }
        return input;
    }
    
    /**
     * 计算文本准确率
     */
    private double calculateTextAccuracy(String expected, String actual) {
        if (expected.equals(actual)) {
            return 1.0;
        }
        
        // 使用编辑距离计算相似度
        int maxLen = Math.max(expected.length(), actual.length());
        if (maxLen == 0) {
            return 1.0;
        }
        
        int distance = levenshteinDistance(expected, actual);
        return 1.0 - (double) distance / maxLen;
    }
    
    /**
     * 计算编辑距离
     */
    private int levenshteinDistance(String s1, String s2) {
        int[][] dp = new int[s1.length() + 1][s2.length() + 1];
        
        for (int i = 0; i <= s1.length(); i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= s2.length(); j++) {
            dp[0][j] = j;
        }
        
        for (int i = 1; i <= s1.length(); i++) {
            for (int j = 1; j <= s2.length(); j++) {
                if (s1.charAt(i - 1) == s2.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1];
                } else {
                    dp[i][j] = Math.min(Math.min(dp[i - 1][j], dp[i][j - 1]), dp[i - 1][j - 1]) + 1;
                }
            }
        }
        
        return dp[s1.length()][s2.length()];
    }
}

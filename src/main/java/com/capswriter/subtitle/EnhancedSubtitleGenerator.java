package com.capswriter.subtitle;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 增强版字幕生成器
 * 优化时间戳对齐算法，支持动态阈值和中英文混合处理
 */
public class EnhancedSubtitleGenerator {
    private static final Logger logger = LoggerFactory.getLogger(EnhancedSubtitleGenerator.class);
    
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final SubtitleConfig config;
    
    public EnhancedSubtitleGenerator() {
        this.config = new SubtitleConfig();
    }
    
    /**
     * 字幕配置
     */
    public static class SubtitleConfig {
        public double baseThreshold = 0.8;           // 基础匹配阈值
        public double dynamicThresholdFactor = 0.1;  // 动态阈值因子
        public int maxSubtitleLength = 50;           // 最大字幕长度
        public int minSubtitleLength = 5;            // 最小字幕长度
        public int maxTimeGap = 5000;                // 最大时间间隔（毫秒）
        public boolean enableChineseWordSegmentation = true; // 启用中文分词
        public boolean enableEnglishWordSegmentation = true; // 启用英文分词
        public double speechRateFactor = 1.0;        // 语速因子
    }
    
    /**
     * 字幕条目
     */
    public static class SubtitleEntry {
        public final int index;
        public final String text;
        public final long startTime;
        public final long endTime;
        public final double confidence;
        
        public SubtitleEntry(int index, String text, long startTime, long endTime, double confidence) {
            this.index = index;
            this.text = text;
            this.startTime = startTime;
            this.endTime = endTime;
            this.confidence = confidence;
        }
        
        public String toSrtFormat() {
            return String.format("%d\n%s --> %s\n%s\n\n",
                index,
                formatTime(startTime),
                formatTime(endTime),
                text);
        }
        
        private String formatTime(long milliseconds) {
            long hours = milliseconds / 3600000;
            long minutes = (milliseconds % 3600000) / 60000;
            long seconds = (milliseconds % 60000) / 1000;
            long ms = milliseconds % 1000;
            
            return String.format("%02d:%02d:%02d,%03d", hours, minutes, seconds, ms);
        }
    }
    
    /**
     * 词级时间戳
     */
    public static class WordTimestamp {
        public final String word;
        public final long startTime;
        public final long endTime;
        public final double confidence;
        public final boolean isChinese;
        
        public WordTimestamp(String word, long startTime, long endTime, double confidence) {
            this.word = word;
            this.startTime = startTime;
            this.endTime = endTime;
            this.confidence = confidence;
            this.isChinese = isChineseWord(word);
        }
        
        private boolean isChineseWord(String word) {
            return word.matches(".*[\\u4e00-\\u9fa5].*");
        }
    }
    
    /**
     * 生成字幕
     */
    public List<SubtitleEntry> generateSubtitles(String textFile, String jsonFile) throws IOException {
        // 读取文本文件
        String text = Files.readString(Paths.get(textFile));
        
        // 读取JSON时间戳文件
        List<WordTimestamp> wordTimestamps = loadWordTimestamps(jsonFile);
        
        // 分析语速
        double speechRate = analyzeSpeechRate(wordTimestamps);
        config.speechRateFactor = speechRate;
        
        // 分割文本为行
        List<String> textLines = splitTextIntoLines(text);
        
        // 对齐时间戳
        List<SubtitleEntry> subtitles = alignTimestamps(textLines, wordTimestamps);
        
        // 优化字幕
        subtitles = optimizeSubtitles(subtitles);
        
        logger.info("生成字幕完成，共 {} 条，平均语速: {:.2f} 字/秒", 
                   subtitles.size(), speechRate);
        
        return subtitles;
    }
    
    /**
     * 加载词级时间戳
     */
    private List<WordTimestamp> loadWordTimestamps(String jsonFile) throws IOException {
        List<WordTimestamp> timestamps = new ArrayList<>();
        
        JsonNode root = objectMapper.readTree(Paths.get(jsonFile).toFile());
        JsonNode words = root.get("words");
        
        if (words != null && words.isArray()) {
            for (JsonNode wordNode : words) {
                String word = wordNode.get("word").asText();
                long startTime = (long) (wordNode.get("start").asDouble() * 1000);
                long endTime = (long) (wordNode.get("end").asDouble() * 1000);
                double confidence = wordNode.has("confidence") ? 
                    wordNode.get("confidence").asDouble() : 1.0;
                
                timestamps.add(new WordTimestamp(word, startTime, endTime, confidence));
            }
        }
        
        return timestamps;
    }
    
    /**
     * 分析语速
     */
    private double analyzeSpeechRate(List<WordTimestamp> timestamps) {
        if (timestamps.isEmpty()) return 1.0;
        
        long totalDuration = timestamps.get(timestamps.size() - 1).endTime - timestamps.get(0).startTime;
        int totalChars = timestamps.stream().mapToInt(w -> w.word.length()).sum();
        
        if (totalDuration == 0) return 1.0;
        
        double speechRate = (double) totalChars / (totalDuration / 1000.0);
        
        // 限制语速范围
        return Math.max(0.5, Math.min(5.0, speechRate));
    }
    
    /**
     * 分割文本为行
     */
    private List<String> splitTextIntoLines(String text) {
        List<String> lines = new ArrayList<>();
        
        // 按句号、问号、感叹号分割
        String[] sentences = text.split("[。！？\\.\\!\\?]");
        
        for (String sentence : sentences) {
            sentence = sentence.trim();
            if (sentence.isEmpty()) continue;
            
            // 如果句子太长，进一步分割
            if (sentence.length() > config.maxSubtitleLength) {
                List<String> subLines = splitLongSentence(sentence);
                lines.addAll(subLines);
            } else {
                lines.add(sentence);
            }
        }
        
        return lines;
    }
    
    /**
     * 分割长句子
     */
    private List<String> splitLongSentence(String sentence) {
        List<String> lines = new ArrayList<>();
        
        // 中英文混合处理
        if (containsChineseAndEnglish(sentence)) {
            lines.addAll(splitMixedSentence(sentence));
        } else {
            lines.addAll(splitByPunctuation(sentence));
        }
        
        return lines;
    }
    
    /**
     * 检查是否包含中英文
     */
    private boolean containsChineseAndEnglish(String text) {
        boolean hasChinese = text.matches(".*[\\u4e00-\\u9fa5].*");
        boolean hasEnglish = text.matches(".*[a-zA-Z].*");
        return hasChinese && hasEnglish;
    }
    
    /**
     * 分割中英文混合句子
     */
    private List<String> splitMixedSentence(String sentence) {
        List<String> lines = new ArrayList<>();
        
        // 使用正则表达式分割中英文
        Pattern pattern = Pattern.compile("([\\u4e00-\\u9fa5]+|[a-zA-Z]+(?:\\s+[a-zA-Z]+)*)");
        Matcher matcher = pattern.matcher(sentence);
        
        StringBuilder currentLine = new StringBuilder();
        
        while (matcher.find()) {
            String segment = matcher.group(1);
            
            if (currentLine.length() + segment.length() > config.maxSubtitleLength) {
                if (currentLine.length() > 0) {
                    lines.add(currentLine.toString().trim());
                    currentLine = new StringBuilder();
                }
            }
            
            currentLine.append(segment);
        }
        
        if (currentLine.length() > 0) {
            lines.add(currentLine.toString().trim());
        }
        
        return lines;
    }
    
    /**
     * 按标点符号分割
     */
    private List<String> splitByPunctuation(String sentence) {
        List<String> lines = new ArrayList<>();
        
        String[] parts = sentence.split("[，,、；;]");
        
        StringBuilder currentLine = new StringBuilder();
        
        for (String part : parts) {
            part = part.trim();
            if (part.isEmpty()) continue;
            
            if (currentLine.length() + part.length() > config.maxSubtitleLength) {
                if (currentLine.length() > 0) {
                    lines.add(currentLine.toString().trim());
                    currentLine = new StringBuilder();
                }
            }
            
            if (currentLine.length() > 0) {
                currentLine.append("，");
            }
            currentLine.append(part);
        }
        
        if (currentLine.length() > 0) {
            lines.add(currentLine.toString().trim());
        }
        
        return lines;
    }
    
    /**
     * 对齐时间戳
     */
    private List<SubtitleEntry> alignTimestamps(List<String> textLines, List<WordTimestamp> wordTimestamps) {
        List<SubtitleEntry> subtitles = new ArrayList<>();
        
        int wordIndex = 0;
        
        for (int i = 0; i < textLines.size(); i++) {
            String line = textLines.get(i);
            
            // 计算动态阈值
            double threshold = calculateDynamicThreshold(line, wordTimestamps, wordIndex);
            
            // 查找匹配的单词范围
            WordRange range = findMatchingWordRange(line, wordTimestamps, wordIndex, threshold);
            
            if (range != null) {
                long startTime = wordTimestamps.get(range.startIndex).startTime;
                long endTime = wordTimestamps.get(range.endIndex).endTime;
                double confidence = calculateConfidence(wordTimestamps, range.startIndex, range.endIndex);
                
                subtitles.add(new SubtitleEntry(i + 1, line, startTime, endTime, confidence));
                wordIndex = range.endIndex + 1;
            } else {
                // 如果找不到匹配，使用估算时间
                long estimatedStart = wordIndex < wordTimestamps.size() ? 
                    wordTimestamps.get(wordIndex).startTime : 
                    (subtitles.isEmpty() ? 0 : subtitles.get(subtitles.size() - 1).endTime);
                
                long estimatedEnd = estimatedStart + estimateDuration(line);
                
                subtitles.add(new SubtitleEntry(i + 1, line, estimatedStart, estimatedEnd, 0.5));
            }
        }
        
        return subtitles;
    }
    
    /**
     * 计算动态阈值
     */
    private double calculateDynamicThreshold(String line, List<WordTimestamp> wordTimestamps, int startIndex) {
        double baseThreshold = config.baseThreshold;
        
        // 根据语速调整阈值
        double speechRateAdjustment = Math.max(0.1, 1.0 - (config.speechRateFactor - 1.0) * config.dynamicThresholdFactor);
        
        // 根据文本长度调整阈值
        double lengthAdjustment = Math.min(1.0, (double) line.length() / config.maxSubtitleLength);
        
        // 根据剩余单词数量调整阈值
        int remainingWords = wordTimestamps.size() - startIndex;
        double remainingAdjustment = Math.min(1.0, (double) remainingWords / 100.0);
        
        return baseThreshold * speechRateAdjustment * lengthAdjustment * remainingAdjustment;
    }
    
    /**
     * 查找匹配的单词范围
     */
    private WordRange findMatchingWordRange(String line, List<WordTimestamp> wordTimestamps, 
                                          int startIndex, double threshold) {
        // 预处理文本行
        String processedLine = preprocessText(line);
        
        // 尝试不同的匹配策略
        WordRange range = findExactMatch(processedLine, wordTimestamps, startIndex);
        if (range != null) return range;
        
        range = findFuzzyMatch(processedLine, wordTimestamps, startIndex, threshold);
        if (range != null) return range;
        
        range = findPartialMatch(processedLine, wordTimestamps, startIndex);
        return range;
    }
    
    /**
     * 精确匹配
     */
    private WordRange findExactMatch(String line, List<WordTimestamp> wordTimestamps, int startIndex) {
        String lineWords = extractWords(line);
        
        for (int i = startIndex; i < wordTimestamps.size(); i++) {
            StringBuilder candidate = new StringBuilder();
            
            for (int j = i; j < wordTimestamps.size() && j < i + 20; j++) {
                candidate.append(wordTimestamps.get(j).word);
                
                if (candidate.toString().equals(lineWords)) {
                    return new WordRange(i, j);
                }
                
                if (candidate.length() > lineWords.length()) {
                    break;
                }
            }
        }
        
        return null;
    }
    
    /**
     * 模糊匹配
     */
    private WordRange findFuzzyMatch(String line, List<WordTimestamp> wordTimestamps, 
                                   int startIndex, double threshold) {
        String lineWords = extractWords(line);
        
        for (int i = startIndex; i < wordTimestamps.size(); i++) {
            StringBuilder candidate = new StringBuilder();
            
            for (int j = i; j < wordTimestamps.size() && j < i + 20; j++) {
                candidate.append(wordTimestamps.get(j).word);
                
                double similarity = calculateSimilarity(lineWords, candidate.toString());
                if (similarity >= threshold) {
                    return new WordRange(i, j);
                }
                
                if (candidate.length() > lineWords.length() * 1.5) {
                    break;
                }
            }
        }
        
        return null;
    }
    
    /**
     * 部分匹配
     */
    private WordRange findPartialMatch(String line, List<WordTimestamp> wordTimestamps, int startIndex) {
        String lineWords = extractWords(line);
        
        for (int i = startIndex; i < wordTimestamps.size(); i++) {
            StringBuilder candidate = new StringBuilder();
            
            for (int j = i; j < wordTimestamps.size() && j < i + 10; j++) {
                candidate.append(wordTimestamps.get(j).word);
                
                if (lineWords.contains(candidate.toString()) || candidate.toString().contains(lineWords)) {
                    return new WordRange(i, j);
                }
            }
        }
        
        return null;
    }
    
    /**
     * 预处理文本
     */
    private String preprocessText(String text) {
        // 移除标点符号
        text = text.replaceAll("[。！？，、；：\"\"''（）【】\\[\\]()]", "");
        
        // 统一空格
        text = text.replaceAll("\\s+", "");
        
        return text;
    }
    
    /**
     * 提取单词
     */
    private String extractWords(String text) {
        return preprocessText(text);
    }
    
    /**
     * 计算相似度
     */
    private double calculateSimilarity(String s1, String s2) {
        if (s1.equals(s2)) return 1.0;
        
        int maxLen = Math.max(s1.length(), s2.length());
        if (maxLen == 0) return 1.0;
        
        int distance = levenshteinDistance(s1, s2);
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
    
    /**
     * 计算置信度
     */
    private double calculateConfidence(List<WordTimestamp> wordTimestamps, int startIndex, int endIndex) {
        double totalConfidence = 0.0;
        int count = 0;
        
        for (int i = startIndex; i <= endIndex && i < wordTimestamps.size(); i++) {
            totalConfidence += wordTimestamps.get(i).confidence;
            count++;
        }
        
        return count > 0 ? totalConfidence / count : 0.0;
    }
    
    /**
     * 估算持续时间
     */
    private long estimateDuration(String text) {
        // 基于字符数和语速估算
        int charCount = text.length();
        double estimatedSeconds = charCount / config.speechRateFactor;
        return (long) (estimatedSeconds * 1000);
    }
    
    /**
     * 优化字幕
     */
    private List<SubtitleEntry> optimizeSubtitles(List<SubtitleEntry> subtitles) {
        List<SubtitleEntry> optimized = new ArrayList<>();
        
        for (SubtitleEntry subtitle : subtitles) {
            // 检查时间间隔
            if (!optimized.isEmpty()) {
                SubtitleEntry last = optimized.get(optimized.size() - 1);
                long gap = subtitle.startTime - last.endTime;
                
                if (gap > config.maxTimeGap) {
                    // 调整时间间隔
                    long adjustedStart = last.endTime + 100; // 最小间隔100ms
                    subtitle = new SubtitleEntry(subtitle.index, subtitle.text, 
                                               adjustedStart, subtitle.endTime, subtitle.confidence);
                }
            }
            
            // 检查字幕长度
            if (subtitle.text.length() >= config.minSubtitleLength) {
                optimized.add(subtitle);
            }
        }
        
        return optimized;
    }
    
    /**
     * 单词范围
     */
    private static class WordRange {
        public final int startIndex;
        public final int endIndex;
        
        public WordRange(int startIndex, int endIndex) {
            this.startIndex = startIndex;
            this.endIndex = endIndex;
        }
    }
    
    /**
     * 生成SRT文件
     */
    public void generateSrtFile(List<SubtitleEntry> subtitles, String outputFile) throws IOException {
        StringBuilder srtContent = new StringBuilder();
        
        for (SubtitleEntry subtitle : subtitles) {
            srtContent.append(subtitle.toSrtFormat());
        }
        
        Files.write(Paths.get(outputFile), srtContent.toString().getBytes(StandardCharsets.UTF_8));
        logger.info("SRT文件生成完成: {}", outputFile);
    }
}

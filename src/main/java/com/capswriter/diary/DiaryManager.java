package com.capswriter.diary;

import com.capswriter.config.Config;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 日记管理器
 * 负责识别结果的记录和分类存储
 */
public class DiaryManager {
    private static final Logger logger = LoggerFactory.getLogger(DiaryManager.class);
    
    private final Set<String> keywords;
    private final Path diaryBaseDir;
    private final DateTimeFormatter dateFormatter;
    private final DateTimeFormatter timeFormatter;
    
    public DiaryManager() throws IOException {
        this.keywords = loadKeywords();
        this.diaryBaseDir = Config.Paths.DIARY_DIR;
        this.dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        this.timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss");
        
        // 确保日记目录存在
        Files.createDirectories(diaryBaseDir);
    }
    
    /**
     * 加载关键词
     */
    private Set<String> loadKeywords() throws IOException {
        Set<String> keywordSet = new HashSet<>();
        
        Path keywordsFile = Config.Paths.KEYWORDS_FILE;
        if (!Files.exists(keywordsFile)) {
            logger.warn("关键词文件不存在: {}", keywordsFile);
            return keywordSet;
        }
        
        List<String> lines = Files.readAllLines(keywordsFile);
        for (String line : lines) {
            line = line.trim();
            if (!line.isEmpty() && !line.startsWith("#")) {
                keywordSet.add(line);
            }
        }
        
        logger.info("加载关键词完成，共 {} 个", keywordSet.size());
        return keywordSet;
    }
    
    /**
     * 记录识别结果
     * @param text 识别文本
     * @param audioFile 音频文件路径（可选）
     */
    public void recordResult(String text, Path audioFile) {
        if (text == null || text.trim().isEmpty()) {
            return;
        }
        
        LocalDate today = LocalDate.now();
        String dateStr = today.format(dateFormatter);
        String timeStr = java.time.LocalTime.now().format(timeFormatter);
        
        try {
            // 记录到通用日记
            recordToGeneralDiary(text, dateStr, timeStr, audioFile);
            
            // 检查是否匹配关键词
            String matchedKeyword = findMatchingKeyword(text);
            if (matchedKeyword != null) {
                recordToKeywordDiary(text, matchedKeyword, dateStr, timeStr, audioFile);
            }
            
        } catch (IOException e) {
            logger.error("记录日记失败", e);
        }
    }
    
    /**
     * 记录到通用日记
     */
    private void recordToGeneralDiary(String text, String dateStr, String timeStr, Path audioFile) throws IOException {
        Path yearDir = diaryBaseDir.resolve(String.valueOf(java.time.LocalDate.now().getYear()));
        Path monthDir = yearDir.resolve(String.format("%02d", java.time.LocalDate.now().getMonthValue()));
        Path diaryFile = monthDir.resolve(dateStr + ".md");
        
        // 确保目录存在
        Files.createDirectories(monthDir);
        
        // 构建日记内容
        StringBuilder content = new StringBuilder();
        content.append("## ").append(timeStr).append("\n\n");
        content.append(text).append("\n\n");
        
        if (audioFile != null) {
            content.append("**音频文件:** ").append(audioFile.getFileName()).append("\n\n");
        }
        
        content.append("---\n\n");
        
        // 写入文件
        Files.writeString(diaryFile, content.toString(), 
                         StandardOpenOption.CREATE, 
                         StandardOpenOption.APPEND);
        
        logger.debug("记录到通用日记: {}", diaryFile);
    }
    
    /**
     * 记录到关键词日记
     */
    private void recordToKeywordDiary(String text, String keyword, String dateStr, String timeStr, Path audioFile) throws IOException {
        Path yearDir = diaryBaseDir.resolve(String.valueOf(java.time.LocalDate.now().getYear()));
        Path monthDir = yearDir.resolve(String.format("%02d", java.time.LocalDate.now().getMonthValue()));
        Path keywordFile = monthDir.resolve(keyword + "-" + dateStr + ".md");
        
        // 确保目录存在
        Files.createDirectories(monthDir);
        
        // 构建日记内容
        StringBuilder content = new StringBuilder();
        content.append("## ").append(timeStr).append(" - ").append(keyword).append("\n\n");
        content.append(text).append("\n\n");
        
        if (audioFile != null) {
            content.append("**音频文件:** ").append(audioFile.getFileName()).append("\n\n");
        }
        
        content.append("---\n\n");
        
        // 写入文件
        Files.writeString(keywordFile, content.toString(), 
                         StandardOpenOption.CREATE, 
                         StandardOpenOption.APPEND);
        
        logger.debug("记录到关键词日记: {}", keywordFile);
    }
    
    /**
     * 查找匹配的关键词
     */
    private String findMatchingKeyword(String text) {
        String trimmedText = text.trim();
        
        for (String keyword : keywords) {
            if (trimmedText.startsWith(keyword)) {
                return keyword;
            }
        }
        
        return null;
    }
    
    /**
     * 保存音频文件到 assets 目录
     * @param audioData 音频数据
     * @param text 识别文本（用于生成文件名）
     * @return 保存的音频文件路径
     */
    public Path saveAudioFile(byte[] audioData, String text) throws IOException {
        LocalDate today = LocalDate.now();
        Path yearDir = Config.Paths.ASSETS_DIR.resolve(String.valueOf(today.getYear()));
        Path monthDir = yearDir.resolve(String.format("%02d", today.getMonthValue()));
        Path assetsDir = monthDir.resolve("assets");
        
        // 确保目录存在
        Files.createDirectories(assetsDir);
        
        // 生成文件名
        String fileName = generateAudioFileName(text, today);
        Path audioFile = assetsDir.resolve(fileName);
        
        // 保存音频文件
        Files.write(audioFile, audioData);
        
        logger.debug("保存音频文件: {}", audioFile);
        return audioFile;
    }
    
    /**
     * 生成音频文件名
     */
    private String generateAudioFileName(String text, LocalDate date) {
        String dateStr = date.format(dateFormatter);
        String timeStr = java.time.LocalTime.now().format(DateTimeFormatter.ofPattern("HH-mm-ss"));
        
        // 使用识别结果的前几个字符作为文件名
        String textPrefix = "";
        if (text != null && !text.trim().isEmpty()) {
            String cleanText = text.trim().replaceAll("[\\\\/:*?\"<>|]", "");
            int maxLength = Math.min(Config.Client.AUDIO_NAME_LEN, cleanText.length());
            textPrefix = cleanText.substring(0, maxLength);
        }
        
        return String.format("%s_%s_%s.mp3", dateStr, timeStr, textPrefix);
    }
    
    /**
     * 获取日记统计信息
     */
    public DiaryStats getStats() throws IOException {
        final int[] totalEntries = {0};
        final int[] keywordEntries = {0};
        
        if (Files.exists(diaryBaseDir)) {
            // 统计通用日记条目
            Files.walk(diaryBaseDir)
                 .filter(path -> path.toString().endsWith(".md") && 
                               !path.getFileName().toString().contains("-"))
                 .forEach(path -> {
                     try {
                         String content = Files.readString(path);
                         totalEntries[0] += countEntries(content);
                     } catch (IOException e) {
                         logger.warn("读取日记文件失败: {}", path, e);
                     }
                 });
            
            // 统计关键词日记条目
            Files.walk(diaryBaseDir)
                 .filter(path -> path.toString().endsWith(".md") && 
                               path.getFileName().toString().contains("-"))
                 .forEach(path -> {
                     try {
                         String content = Files.readString(path);
                         keywordEntries[0] += countEntries(content);
                     } catch (IOException e) {
                         logger.warn("读取关键词日记文件失败: {}", path, e);
                     }
                 });
        }
        
        return new DiaryStats(totalEntries[0], keywordEntries[0], keywords.size());
    }
    
    /**
     * 计算日记条目数量
     */
    private int countEntries(String content) {
        return (int) content.lines()
                           .filter(line -> line.startsWith("## "))
                           .count();
    }
    
    /**
     * 获取指定日期的日记内容
     */
    public String getDiaryContent(LocalDate date) throws IOException {
        String dateStr = date.format(dateFormatter);
        Path yearDir = diaryBaseDir.resolve(String.valueOf(date.getYear()));
        Path monthDir = yearDir.resolve(String.format("%02d", date.getMonthValue()));
        Path diaryFile = monthDir.resolve(dateStr + ".md");
        
        if (Files.exists(diaryFile)) {
            return Files.readString(diaryFile);
        }
        
        return "";
    }
    
    /**
     * 获取指定关键词的日记内容
     */
    public String getKeywordDiaryContent(String keyword, LocalDate date) throws IOException {
        String dateStr = date.format(dateFormatter);
        Path yearDir = diaryBaseDir.resolve(String.valueOf(date.getYear()));
        Path monthDir = yearDir.resolve(String.format("%02d", date.getMonthValue()));
        Path keywordFile = monthDir.resolve(keyword + "-" + dateStr + ".md");
        
        if (Files.exists(keywordFile)) {
            return Files.readString(keywordFile);
        }
        
        return "";
    }
    
    /**
     * 日记统计信息类
     */
    public static class DiaryStats {
        private final int totalEntries;
        private final int keywordEntries;
        private final int keywordCount;
        
        public DiaryStats(int totalEntries, int keywordEntries, int keywordCount) {
            this.totalEntries = totalEntries;
            this.keywordEntries = keywordEntries;
            this.keywordCount = keywordCount;
        }
        
        public int getTotalEntries() { return totalEntries; }
        public int getKeywordEntries() { return keywordEntries; }
        public int getKeywordCount() { return keywordCount; }
        
        @Override
        public String toString() {
            return String.format("DiaryStats{total=%d, keyword=%d, keywords=%d}", 
                               totalEntries, keywordEntries, keywordCount);
        }
    }
}

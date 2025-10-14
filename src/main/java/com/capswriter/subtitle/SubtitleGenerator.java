package com.capswriter.subtitle;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 字幕生成器
 * 实现从 TXT 和 JSON 文件生成 SRT 字幕的功能
 * 基于原始 Python 版本的 srt_from_txt.py 逻辑
 */
public class SubtitleGenerator {
    private static final Logger logger = LoggerFactory.getLogger(SubtitleGenerator.class);
    
    private final ObjectMapper objectMapper;
    
    public SubtitleGenerator() {
        this.objectMapper = new ObjectMapper();
    }
    
    /**
     * 从 TXT 和 JSON 文件生成 SRT 字幕
     * @param txtFile TXT 文件路径（每行一句）
     * @param jsonFile JSON 文件路径（包含时间戳信息）
     * @param srtFile 输出的 SRT 文件路径
     * @throws IOException 文件操作异常
     */
    public void generateSrtFromTxt(Path txtFile, Path jsonFile, Path srtFile) throws IOException {
        logger.info("生成字幕: {} + {} -> {}", txtFile, jsonFile, srtFile);
        
        // 读取 TXT 文件（分行文本）
        List<String> textLines = readTextLines(txtFile);
        
        // 读取 JSON 文件（时间戳信息）
        List<WordTimestamp> words = readWordTimestamps(jsonFile);
        
        // 匹配文本行与时间戳
        List<Subtitle> subtitles = matchLinesWithWords(textLines, words);
        
        // 生成 SRT 文件
        writeSrtFile(subtitles, srtFile);
        
        logger.info("字幕生成完成，共 {} 条字幕", subtitles.size());
    }
    
    /**
     * 读取 TXT 文件中的文本行
     */
    private List<String> readTextLines(Path txtFile) throws IOException {
        List<String> lines = Files.readAllLines(txtFile);
        List<String> result = new ArrayList<>();
        
        for (String line : lines) {
            line = line.trim();
            if (!line.isEmpty()) {
                result.add(line);
            }
        }
        
        return result;
    }
    
    /**
     * 读取 JSON 文件中的单词时间戳
     */
    private List<WordTimestamp> readWordTimestamps(Path jsonFile) throws IOException {
        String jsonContent = Files.readString(jsonFile);
        JsonNode rootNode = objectMapper.readTree(jsonContent);
        
        List<WordTimestamp> words = new ArrayList<>();
        
        // 解析时间戳和词汇
        JsonNode timestampsNode = rootNode.get("timestamps");
        JsonNode tokensNode = rootNode.get("tokens");
        
        if (timestampsNode != null && tokensNode != null && 
            timestampsNode.isArray() && tokensNode.isArray()) {
            
            for (int i = 0; i < Math.min(timestampsNode.size(), tokensNode.size()); i++) {
                double timestamp = timestampsNode.get(i).asDouble();
                String token = tokensNode.get(i).asText().replace("@", "");
                
                words.add(new WordTimestamp(token, timestamp, timestamp + 0.2));
            }
            
            // 调整结束时间，避免重叠
            for (int i = 0; i < words.size() - 1; i++) {
                words.get(i).endTime = Math.min(words.get(i).endTime, words.get(i + 1).startTime);
            }
        }
        
        return words;
    }
    
    /**
     * 匹配文本行与单词时间戳
     * 基于原始 Python 版本的 lines_match_words 函数
     */
    private List<Subtitle> matchLinesWithWords(List<String> textLines, List<WordTimestamp> words) {
        List<Subtitle> subtitles = new ArrayList<>();
        
        int cursor = 0; // 指向最新已确认的下一个
        int wordsNum = words.size();
        
        for (int index = 0; index < textLines.size(); index++) {
            String line = textLines.get(index);
            
            // 避免越界
            if (cursor >= wordsNum) {
                break;
            }
            
            // 初始化
            String tempText = line;
            double startTime = words.get(cursor).startTime;
            double endTime = words.get(cursor).endTime;
            int threshold = 8;
            boolean haveMatch = false;
            
            // 开始匹配
            int probe = cursor; // 重置探针
            while (!haveMatch || (probe - cursor < threshold)) {
                if (probe >= wordsNum) {
                    break; // 探针越界，结束
                }
                
                WordTimestamp word = words.get(probe);
                String cleanWord = word.word.trim().replaceAll("[,.!?，。？！@]", "");
                probe++;
                
                if (tempText.contains(cleanWord)) {
                    haveMatch = true;
                    tempText = tempText.replaceFirst(cleanWord, "");
                    endTime = word.endTime; // 延长字幕结束时间
                    cursor = probe;
                    
                    if (tempText.trim().isEmpty()) {
                        break; // 如果 temp 已清空，则代表本条字幕已完成
                    }
                }
            }
            
            // 创建字幕
            Subtitle subtitle = new Subtitle(
                index + 1,
                line,
                Duration.ofMillis((long) (startTime * 1000)),
                Duration.ofMillis((long) (endTime * 1000))
            );
            subtitles.add(subtitle);
        }
        
        return subtitles;
    }
    
    /**
     * 写入 SRT 文件
     */
    private void writeSrtFile(List<Subtitle> subtitles, Path srtFile) throws IOException {
        StringBuilder srtContent = new StringBuilder();
        
        for (Subtitle subtitle : subtitles) {
            srtContent.append(subtitle.index).append("\n");
            srtContent.append(formatTime(subtitle.startTime))
                     .append(" --> ")
                     .append(formatTime(subtitle.endTime))
                     .append("\n");
            srtContent.append(subtitle.content).append("\n\n");
        }
        
        Files.writeString(srtFile, srtContent.toString());
    }
    
    /**
     * 格式化时间为 SRT 格式
     */
    private String formatTime(Duration duration) {
        long totalMillis = duration.toMillis();
        long hours = totalMillis / 3600000;
        long minutes = (totalMillis % 3600000) / 60000;
        long seconds = (totalMillis % 60000) / 1000;
        long millis = totalMillis % 1000;
        
        return String.format("%02d:%02d:%02d,%03d", hours, minutes, seconds, millis);
    }
    
    /**
     * 从音频文件生成字幕
     * @param audioFile 音频文件路径
     * @param outputDir 输出目录
     * @throws IOException 文件操作异常
     */
    public void generateSubtitleFromAudio(Path audioFile, Path outputDir) throws IOException {
        // 确保输出目录存在
        Files.createDirectories(outputDir);
        
        String baseName = getBaseName(audioFile);
        Path txtFile = outputDir.resolve(baseName + ".txt");
        Path jsonFile = outputDir.resolve(baseName + ".json");
        Path srtFile = outputDir.resolve(baseName + ".srt");
        
        // 检查必要文件是否存在
        if (!Files.exists(txtFile) || !Files.exists(jsonFile)) {
            throw new IOException("缺少必要的文件: " + txtFile + " 或 " + jsonFile);
        }
        
        generateSrtFromTxt(txtFile, jsonFile, srtFile);
    }
    
    /**
     * 批量处理字幕生成
     * @param inputDir 输入目录
     * @param outputDir 输出目录
     * @throws IOException 文件操作异常
     */
    public void batchGenerateSubtitles(Path inputDir, Path outputDir) throws IOException {
        Files.createDirectories(outputDir);
        
        Files.list(inputDir)
             .filter(path -> path.toString().endsWith(".txt"))
             .forEach(txtFile -> {
                 try {
                     String baseName = getBaseName(txtFile);
                     Path jsonFile = inputDir.resolve(baseName + ".json");
                     Path srtFile = outputDir.resolve(baseName + ".srt");
                     
                     if (Files.exists(jsonFile)) {
                         generateSrtFromTxt(txtFile, jsonFile, srtFile);
                     } else {
                         logger.warn("找不到对应的 JSON 文件: {}", jsonFile);
                     }
                 } catch (IOException e) {
                     logger.error("处理文件失败: {}", txtFile, e);
                 }
             });
    }
    
    /**
     * 获取文件基础名称（不含扩展名）
     */
    private String getBaseName(Path file) {
        String fileName = file.getFileName().toString();
        int lastDotIndex = fileName.lastIndexOf('.');
        return lastDotIndex > 0 ? fileName.substring(0, lastDotIndex) : fileName;
    }
    
    /**
     * 单词时间戳类
     */
    private static class WordTimestamp {
        final String word;
        final double startTime;
        double endTime;
        
        WordTimestamp(String word, double startTime, double endTime) {
            this.word = word;
            this.startTime = startTime;
            this.endTime = endTime;
        }
    }
    
    /**
     * 字幕类
     */
    public static class Subtitle {
        final int index;
        final String content;
        final Duration startTime;
        final Duration endTime;
        
        public Subtitle(int index, String content, Duration startTime, Duration endTime) {
            this.index = index;
            this.content = content;
            this.startTime = startTime;
            this.endTime = endTime;
        }
        
        public int getIndex() { return index; }
        public String getContent() { return content; }
        public Duration getStartTime() { return startTime; }
        public Duration getEndTime() { return endTime; }
        
        @Override
        public String toString() {
            return String.format("Subtitle{index=%d, content='%s', start=%s, end=%s}", 
                               index, content, startTime, endTime);
        }
    }
}

package com.capswriter.text;

import net.sourceforge.pinyin4j.PinyinHelper;
import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType;
import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat;
import net.sourceforge.pinyin4j.format.HanyuPinyinToneType;
import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 增强版热词处理器
 * 支持多音字处理、模糊匹配、动态加载、优先级管理
 */
public class EnhancedHotWordProcessor {
    private static final Logger logger = LoggerFactory.getLogger(EnhancedHotWordProcessor.class);
    
    // 热词存储结构：拼音 -> 热词列表（按优先级排序）
    private final Map<String, List<HotWordEntry>> pinyinHotWords = new ConcurrentHashMap<>();
    private final Map<String, List<HotWordEntry>> directHotWords = new ConcurrentHashMap<>();
    
    // 多音字映射
    private final Map<String, Set<String>> polyphoneMap = new ConcurrentHashMap<>();
    
    // 拼音格式化器
    private final HanyuPinyinOutputFormat pinyinFormat;
    
    // 配置参数
    private final HotWordConfig config;
    
    public EnhancedHotWordProcessor() {
        this.config = new HotWordConfig();
        this.pinyinFormat = new HanyuPinyinOutputFormat();
        this.pinyinFormat.setCaseType(HanyuPinyinCaseType.LOWERCASE);
        this.pinyinFormat.setToneType(HanyuPinyinToneType.WITHOUT_TONE);
        this.pinyinFormat.setVCharType(HanyuPinyinVCharType.WITH_V);
        
        loadHotWords();
        buildPolyphoneMap();
    }
    
    /**
     * 热词配置类
     */
    public static class HotWordConfig {
        public boolean enableFuzzyMatch = true;           // 启用模糊匹配
        public double fuzzyThreshold = 0.8;              // 模糊匹配阈值
        public boolean enablePolyphone = true;           // 启用多音字处理
        public boolean enableDynamicLoading = true;      // 启用动态加载
        public int maxHotWordLength = 20;                // 最大热词长度
        public boolean prioritizeLongWords = true;       // 长词优先
    }
    
    /**
     * 热词条目
     */
    public static class HotWordEntry {
        public final String original;      // 原始热词
        public final String replacement;   // 替换词
        public final String pinyin;        // 拼音
        public final int priority;         // 优先级（数字越小优先级越高）
        public final double confidence;    // 置信度
        public final long timestamp;       // 添加时间戳
        
        public HotWordEntry(String original, String replacement, String pinyin, int priority) {
            this.original = original;
            this.replacement = replacement;
            this.pinyin = pinyin;
            this.priority = priority;
            this.confidence = 1.0;
            this.timestamp = System.currentTimeMillis();
        }
        
        public HotWordEntry(String original, String replacement, String pinyin, int priority, double confidence) {
            this.original = original;
            this.replacement = replacement;
            this.pinyin = pinyin;
            this.priority = priority;
            this.confidence = confidence;
            this.timestamp = System.currentTimeMillis();
        }
    }
    
    /**
     * 加载热词
     */
    private void loadHotWords() {
        try {
            loadChineseHotWords();
            loadEnglishHotWords();
            logger.info("热词加载完成，中文热词: {}, 英文热词: {}", 
                       pinyinHotWords.size(), directHotWords.size());
        } catch (IOException e) {
            logger.error("加载热词失败", e);
        }
    }
    
    /**
     * 加载中文热词
     */
    private void loadChineseHotWords() throws IOException {
        Path hotZhPath = Paths.get("src/main/resources/config/hot-zh.txt");
        if (!Files.exists(hotZhPath)) {
            logger.warn("中文热词文件不存在: {}", hotZhPath);
            return;
        }
        
        List<String> lines = Files.readAllLines(hotZhPath);
        int priority = 0;
        
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            
            String[] parts = line.split("\\s*=\\s*");
            if (parts.length != 2) continue;
            
            String original = parts[0].trim();
            String replacement = parts[1].trim();
            
            // 生成拼音
            String pinyin = generatePinyin(original);
            if (pinyin.isEmpty()) continue;
            
            // 创建热词条目
            HotWordEntry entry = new HotWordEntry(original, replacement, pinyin, priority++);
            
            // 存储到拼音映射
            pinyinHotWords.computeIfAbsent(pinyin, k -> new ArrayList<>()).add(entry);
            
            // 如果启用多音字，也存储到其他可能的拼音
            if (config.enablePolyphone) {
                Set<String> alternativePinyins = getAlternativePinyins(original);
                for (String altPinyin : alternativePinyins) {
                    if (!altPinyin.equals(pinyin)) {
                        pinyinHotWords.computeIfAbsent(altPinyin, k -> new ArrayList<>()).add(entry);
                    }
                }
            }
        }
        
        // 按优先级排序
        pinyinHotWords.values().forEach(list -> 
            list.sort(Comparator.comparingInt(e -> e.priority)));
    }
    
    /**
     * 加载英文热词
     */
    private void loadEnglishHotWords() throws IOException {
        Path hotEnPath = Paths.get("src/main/resources/config/hot-en.txt");
        if (!Files.exists(hotEnPath)) {
            logger.warn("英文热词文件不存在: {}", hotEnPath);
            return;
        }
        
        List<String> lines = Files.readAllLines(hotEnPath);
        int priority = 0;
        
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            
            String[] parts = line.split("\\s*=\\s*");
            if (parts.length != 2) continue;
            
            String original = parts[0].trim().toLowerCase();
            String replacement = parts[1].trim();
            
            HotWordEntry entry = new HotWordEntry(original, replacement, original, priority++);
            directHotWords.computeIfAbsent(original, k -> new ArrayList<>()).add(entry);
        }
        
        // 按优先级排序
        directHotWords.values().forEach(list -> 
            list.sort(Comparator.comparingInt(e -> e.priority)));
    }
    
    /**
     * 生成拼音
     */
    private String generatePinyin(String text) {
        StringBuilder pinyin = new StringBuilder();
        
        for (char c : text.toCharArray()) {
            if (Character.toString(c).matches("[\\u4e00-\\u9fa5]")) {
                try {
                    String[] pinyins = PinyinHelper.toHanyuPinyinStringArray(c, pinyinFormat);
                    if (pinyins != null && pinyins.length > 0) {
                        pinyin.append(pinyins[0]); // 取第一个拼音
                    }
                } catch (Exception e) {
                    logger.warn("转换拼音失败: {}", c, e);
                }
            } else {
                pinyin.append(c);
            }
        }
        
        return pinyin.toString();
    }
    
    /**
     * 构建多音字映射
     */
    private void buildPolyphoneMap() {
        // 常见多音字映射
        Map<String, String[]> polyphones = new HashMap<>();
        polyphones.put("行", new String[]{"xing", "hang"});
        polyphones.put("中", new String[]{"zhong", "zhong"});
        polyphones.put("大", new String[]{"da", "dai"});
        polyphones.put("长", new String[]{"chang", "zhang"});
        polyphones.put("好", new String[]{"hao", "hao"});
        polyphones.put("了", new String[]{"le", "liao"});
        polyphones.put("的", new String[]{"de", "di"});
        polyphones.put("地", new String[]{"de", "di"});
        polyphones.put("得", new String[]{"de", "dei"});
        polyphones.put("和", new String[]{"he", "huo"});
        
        for (Map.Entry<String, String[]> entry : polyphones.entrySet()) {
            polyphoneMap.put(entry.getKey(), new HashSet<>(Arrays.asList(entry.getValue())));
        }
    }
    
    /**
     * 获取替代拼音（多音字处理）
     */
    private Set<String> getAlternativePinyins(String text) {
        Set<String> alternatives = new HashSet<>();
        
        for (char c : text.toCharArray()) {
            String charStr = Character.toString(c);
            if (polyphoneMap.containsKey(charStr)) {
                alternatives.addAll(polyphoneMap.get(charStr));
            }
        }
        
        return alternatives;
    }
    
    /**
     * 处理热词替换
     */
    public String processHotWords(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        
        String result = text;
        
        // 处理英文热词
        result = processEnglishHotWords(result);
        
        // 处理中文热词
        result = processChineseHotWords(result);
        
        return result;
    }
    
    /**
     * 处理英文热词
     */
    private String processEnglishHotWords(String text) {
        String result = text;
        
        // 按长度降序排序，优先匹配长词
        List<String> sortedKeys = directHotWords.keySet().stream()
            .sorted((a, b) -> Integer.compare(b.length(), a.length()))
            .collect(Collectors.toList());
        
        for (String key : sortedKeys) {
            List<HotWordEntry> entries = directHotWords.get(key);
            if (entries.isEmpty()) continue;
            
            // 使用正则表达式进行不区分大小写的匹配
            Pattern pattern = Pattern.compile("\\b" + Pattern.quote(key) + "\\b", 
                                            Pattern.CASE_INSENSITIVE);
            
            if (pattern.matcher(result).find()) {
                HotWordEntry bestEntry = entries.get(0); // 取优先级最高的
                result = pattern.matcher(result).replaceAll(Matcher.quoteReplacement(bestEntry.replacement));
            }
        }
        
        return result;
    }
    
    /**
     * 处理中文热词
     */
    private String processChineseHotWords(String text) {
        String result = text;
        
        // 生成文本的拼音
        String textPinyin = generatePinyin(text);
        if (textPinyin.isEmpty()) return result;
        
        // 按长度降序排序，优先匹配长词
        List<Map.Entry<String, List<HotWordEntry>>> sortedEntries = pinyinHotWords.entrySet().stream()
            .sorted((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()))
            .collect(Collectors.toList());
        
        for (Map.Entry<String, List<HotWordEntry>> entry : sortedEntries) {
            String pinyin = entry.getKey();
            List<HotWordEntry> hotWords = entry.getValue();
            
            if (hotWords.isEmpty()) continue;
            
            // 精确匹配
            if (textPinyin.contains(pinyin)) {
                HotWordEntry bestEntry = hotWords.get(0);
                result = replaceByPinyin(result, bestEntry);
                continue;
            }
            
            // 模糊匹配
            if (config.enableFuzzyMatch) {
                double similarity = calculateSimilarity(textPinyin, pinyin);
                if (similarity >= config.fuzzyThreshold) {
                    HotWordEntry bestEntry = hotWords.get(0);
                    result = replaceByPinyin(result, bestEntry);
                }
            }
        }
        
        return result;
    }
    
    /**
     * 根据拼音替换文本
     */
    private String replaceByPinyin(String text, HotWordEntry entry) {
        // 这里需要实现拼音到汉字的反向映射
        // 简化实现：直接替换原始热词
        return text.replace(entry.original, entry.replacement);
    }
    
    /**
     * 计算字符串相似度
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
     * 动态添加热词
     */
    public void addHotWord(String original, String replacement, boolean isChinese) {
        if (isChinese) {
            String pinyin = generatePinyin(original);
            if (!pinyin.isEmpty()) {
                int priority = pinyinHotWords.values().stream()
                    .mapToInt(List::size)
                    .sum();
                
                HotWordEntry entry = new HotWordEntry(original, replacement, pinyin, priority);
                pinyinHotWords.computeIfAbsent(pinyin, k -> new ArrayList<>()).add(entry);
                
                // 重新排序
                pinyinHotWords.get(pinyin).sort(Comparator.comparingInt(e -> e.priority));
            }
        } else {
            String key = original.toLowerCase();
            int priority = directHotWords.values().stream()
                .mapToInt(List::size)
                .sum();
            
            HotWordEntry entry = new HotWordEntry(original, replacement, key, priority);
            directHotWords.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
            
            // 重新排序
            directHotWords.get(key).sort(Comparator.comparingInt(e -> e.priority));
        }
        
        logger.info("添加热词: {} -> {}", original, replacement);
    }
    
    /**
     * 重新加载热词
     */
    public void reloadHotWords() {
        pinyinHotWords.clear();
        directHotWords.clear();
        loadHotWords();
        logger.info("热词重新加载完成");
    }
    
    /**
     * 获取热词统计信息
     */
    public HotWordStats getStats() {
        int chineseCount = pinyinHotWords.values().stream().mapToInt(List::size).sum();
        int englishCount = directHotWords.values().stream().mapToInt(List::size).sum();
        
        return new HotWordStats(chineseCount, englishCount, polyphoneMap.size());
    }
    
    /**
     * 热词统计信息
     */
    public static class HotWordStats {
        public final int chinese;
        public final int english;
        public final int polyphones;
        
        public HotWordStats(int chinese, int english, int polyphones) {
            this.chinese = chinese;
            this.english = english;
            this.polyphones = polyphones;
        }
        
        @Override
        public String toString() {
            return String.format("HotWordStats{chinese=%d, english=%d, polyphones=%d}", 
                               chinese, english, polyphones);
        }
    }
}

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
import java.util.*;
import java.util.regex.Pattern;

/**
 * 热词处理器
 * 实现中文和英文热词替换功能
 * 基于原始 Python 版本的 hot_sub_zh.py 逻辑
 */
public class HotWordProcessor {
    private static final Logger logger = LoggerFactory.getLogger(HotWordProcessor.class);
    
    private final Map<String, List<List<String>>> chineseHotWords = new HashMap<>();
    private final Set<String> englishHotWords = new HashSet<>();
    private final List<HotWordRule> hotWordRules = new ArrayList<>();
    
    private final HanyuPinyinOutputFormat pinyinFormat;
    private final boolean polyphoneEnabled;
    private final boolean toneEnabled;
    
    public HotWordProcessor() {
        this(true, false); // 默认启用多音字，忽略声调
    }
    
    public HotWordProcessor(boolean polyphoneEnabled, boolean toneEnabled) {
        this.polyphoneEnabled = polyphoneEnabled;
        this.toneEnabled = toneEnabled;
        
        // 配置拼音输出格式
        pinyinFormat = new HanyuPinyinOutputFormat();
        pinyinFormat.setCaseType(HanyuPinyinCaseType.LOWERCASE);
        pinyinFormat.setToneType(toneEnabled ? HanyuPinyinToneType.WITH_TONE_MARK : HanyuPinyinToneType.WITHOUT_TONE);
        pinyinFormat.setVCharType(HanyuPinyinVCharType.WITH_V);
    }
    
    /**
     * 加载中文热词
     */
    public void loadChineseHotWords(Path hotWordsFile) throws IOException {
        if (!Files.exists(hotWordsFile)) {
            logger.warn("中文热词文件不存在: {}", hotWordsFile);
            return;
        }
        
        logger.info("加载中文热词: {}", hotWordsFile);
        List<String> lines = Files.readAllLines(hotWordsFile);
        
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue; // 跳过空行和注释
            }
            
            addChineseHotWord(line);
        }
        
        logger.info("中文热词加载完成，共 {} 个", chineseHotWords.size());
    }
    
    /**
     * 加载英文热词
     */
    public void loadEnglishHotWords(Path hotWordsFile) throws IOException {
        if (!Files.exists(hotWordsFile)) {
            logger.warn("英文热词文件不存在: {}", hotWordsFile);
            return;
        }
        
        logger.info("加载英文热词: {}", hotWordsFile);
        List<String> lines = Files.readAllLines(hotWordsFile);
        
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue; // 跳过空行和注释
            }
            
            englishHotWords.add(line.toLowerCase());
        }
        
        logger.info("英文热词加载完成，共 {} 个", englishHotWords.size());
    }
    
    /**
     * 加载热词规则
     */
    public void loadHotWordRules(Path rulesFile) throws IOException {
        if (!Files.exists(rulesFile)) {
            logger.warn("热词规则文件不存在: {}", rulesFile);
            return;
        }
        
        logger.info("加载热词规则: {}", rulesFile);
        List<String> lines = Files.readAllLines(rulesFile);
        
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            
            // 解析规则格式: pattern -> replacement
            String[] parts = line.split("->");
            if (parts.length == 2) {
                String pattern = parts[0].trim();
                String replacement = parts[1].trim();
                hotWordRules.add(new HotWordRule(pattern, replacement));
            }
        }
        
        logger.info("热词规则加载完成，共 {} 个", hotWordRules.size());
    }
    
    /**
     * 添加中文热词
     */
    private void addChineseHotWord(String hotWord) {
        try {
            List<List<String>> pinyinSequences = generatePinyinSequences(hotWord);
            if (!pinyinSequences.isEmpty()) {
                chineseHotWords.put(hotWord, pinyinSequences);
            }
        } catch (Exception e) {
            logger.warn("处理热词失败: {}, 错误: {}", hotWord, e.getMessage());
        }
    }
    
    /**
     * 生成拼音序列
     */
    private List<List<String>> generatePinyinSequences(String text) {
        List<List<String>> allPinyinSequences = new ArrayList<>();
        
        // 获取每个字符的拼音
        List<String[]> charPinyins = new ArrayList<>();
        for (char c : text.toCharArray()) {
            try {
                String[] pinyins = PinyinHelper.toHanyuPinyinStringArray(c, pinyinFormat);
                if (pinyins != null && pinyins.length > 0) {
                    charPinyins.add(pinyins);
                } else {
                    // 非中文字符，直接使用原字符
                    charPinyins.add(new String[]{String.valueOf(c)});
                }
            } catch (Exception e) {
                logger.warn("获取拼音失败: {}, 错误: {}", c, e.getMessage());
                charPinyins.add(new String[]{String.valueOf(c)});
            }
        }
        
        // 生成所有可能的拼音组合
        if (polyphoneEnabled) {
            generateAllCombinations(charPinyins, allPinyinSequences);
        } else {
            // 只使用第一个拼音
            List<String> sequence = new ArrayList<>();
            for (String[] pinyins : charPinyins) {
                sequence.add(pinyins[0]);
            }
            allPinyinSequences.add(sequence);
        }
        
        return allPinyinSequences;
    }
    
    /**
     * 生成所有拼音组合
     */
    private void generateAllCombinations(List<String[]> charPinyins, List<List<String>> result) {
        if (charPinyins.isEmpty()) {
            result.add(new ArrayList<>());
            return;
        }
        
        String[] firstCharPinyins = charPinyins.get(0);
        List<String[]> remainingChars = charPinyins.subList(1, charPinyins.size());
        
        List<List<String>> subCombinations = new ArrayList<>();
        generateAllCombinations(remainingChars, subCombinations);
        
        for (String pinyin : firstCharPinyins) {
            for (List<String> subCombination : subCombinations) {
                List<String> combination = new ArrayList<>();
                combination.add(pinyin);
                combination.addAll(subCombination);
                result.add(combination);
            }
        }
    }
    
    /**
     * 处理文本，应用热词替换
     */
    public String processText(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        
        String result = text;
        
        // 应用中文热词替换
        result = applyChineseHotWords(result);
        
        // 应用英文热词替换
        result = applyEnglishHotWords(result);
        
        // 应用规则替换
        result = applyHotWordRules(result);
        
        return result;
    }
    
    /**
     * 应用中文热词替换
     */
    private String applyChineseHotWords(String text) {
        String result = text;
        
        for (Map.Entry<String, List<List<String>>> entry : chineseHotWords.entrySet()) {
            String hotWord = entry.getKey();
            List<List<String>> pinyinSequences = entry.getValue();
            
            // 查找匹配的拼音序列
            List<MatchInfo> matches = findPinyinMatches(text, pinyinSequences);
            
            // 按位置倒序替换，避免位置偏移
            matches.sort((a, b) -> Integer.compare(b.startIndex, a.startIndex));
            
            for (MatchInfo match : matches) {
                result = result.substring(0, match.startIndex) + 
                        hotWord + 
                        result.substring(match.endIndex);
            }
        }
        
        return result;
    }
    
    /**
     * 查找拼音匹配
     */
    private List<MatchInfo> findPinyinMatches(String text, List<List<String>> pinyinSequences) {
        List<MatchInfo> matches = new ArrayList<>();
        
        // 获取文本的拼音索引
        List<PinyinIndex> textPinyinIndices = getPinyinIndices(text);
        
        for (List<String> pinyinSequence : pinyinSequences) {
            String targetPinyin = String.join("", pinyinSequence);
            
            for (int i = 0; i <= textPinyinIndices.size() - pinyinSequence.size(); i++) {
                boolean match = true;
                for (int j = 0; j < pinyinSequence.size(); j++) {
                    if (i + j >= textPinyinIndices.size() || 
                        !textPinyinIndices.get(i + j).pinyin.equals(pinyinSequence.get(j))) {
                        match = false;
                        break;
                    }
                }
                
                if (match) {
                    int startIndex = textPinyinIndices.get(i).index;
                    int endIndex = textPinyinIndices.get(i + pinyinSequence.size() - 1).index + 1;
                    matches.add(new MatchInfo(startIndex, endIndex));
                }
            }
        }
        
        return matches;
    }
    
    /**
     * 获取拼音索引
     */
    private List<PinyinIndex> getPinyinIndices(String text) {
        List<PinyinIndex> indices = new ArrayList<>();
        
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            try {
                String[] pinyins = PinyinHelper.toHanyuPinyinStringArray(c, pinyinFormat);
                if (pinyins != null && pinyins.length > 0) {
                    indices.add(new PinyinIndex(pinyins[0], i));
                } else {
                    indices.add(new PinyinIndex(String.valueOf(c), i));
                }
            } catch (Exception e) {
                indices.add(new PinyinIndex(String.valueOf(c), i));
            }
        }
        
        return indices;
    }
    
    /**
     * 应用英文热词替换
     */
    private String applyEnglishHotWords(String text) {
        String result = text;
        
        // 使用正则表达式匹配英文单词
        Pattern wordPattern = Pattern.compile("\\b[a-zA-Z]+\\b");
        
        for (String hotWord : englishHotWords) {
            // 不区分大小写匹配
            Pattern pattern = Pattern.compile("\\b" + Pattern.quote(hotWord) + "\\b", 
                                            Pattern.CASE_INSENSITIVE);
            result = pattern.matcher(result).replaceAll(hotWord);
        }
        
        return result;
    }
    
    /**
     * 应用热词规则
     */
    private String applyHotWordRules(String text) {
        String result = text;
        
        for (HotWordRule rule : hotWordRules) {
            result = result.replaceAll(rule.getPattern(), rule.getReplacement());
        }
        
        return result;
    }
    
    /**
     * 获取热词统计信息
     */
    public HotWordStats getStats() {
        return new HotWordStats(
            chineseHotWords.size(),
            englishHotWords.size(),
            hotWordRules.size()
        );
    }
    
    /**
     * 拼音索引类
     */
    private static class PinyinIndex {
        final String pinyin;
        final int index;
        
        PinyinIndex(String pinyin, int index) {
            this.pinyin = pinyin;
            this.index = index;
        }
    }
    
    /**
     * 匹配信息类
     */
    private static class MatchInfo {
        final int startIndex;
        final int endIndex;
        
        MatchInfo(int startIndex, int endIndex) {
            this.startIndex = startIndex;
            this.endIndex = endIndex;
        }
    }
    
    /**
     * 热词规则类
     */
    private static class HotWordRule {
        private final String pattern;
        private final String replacement;
        
        HotWordRule(String pattern, String replacement) {
            this.pattern = pattern;
            this.replacement = replacement;
        }
        
        String getPattern() { return pattern; }
        String getReplacement() { return replacement; }
    }
    
    /**
     * 热词统计信息
     */
    public static class HotWordStats {
        private final int chineseHotWords;
        private final int englishHotWords;
        private final int rules;
        
        HotWordStats(int chineseHotWords, int englishHotWords, int rules) {
            this.chineseHotWords = chineseHotWords;
            this.englishHotWords = englishHotWords;
            this.rules = rules;
        }
        
        public int getChineseHotWords() { return chineseHotWords; }
        public int getEnglishHotWords() { return englishHotWords; }
        public int getRules() { return rules; }
        
        @Override
        public String toString() {
            return String.format("HotWordStats{chinese=%d, english=%d, rules=%d}", 
                               chineseHotWords, englishHotWords, rules);
        }
    }
}

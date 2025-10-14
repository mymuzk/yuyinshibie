package com.capswriter.text;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 文本格式化工具
 * 实现中英文间隔调整、数字转换、标点符号处理等功能
 * 基于原始 Python 版本的 format_tools.py 逻辑
 */
public class TextFormatter {
    private static final Logger logger = LoggerFactory.getLogger(TextFormatter.class);
    
    // 中英文间隔调整的正则表达式
    private static final Pattern EN_IN_ZH_PATTERN = Pattern.compile(
        "([\\u4e00-\\u9fa5]|[a-z0-9]+\\s)?" +  // 左侧是中文，或者英文加空格
        "([a-z0-9 ]+)" +                        // 中间是一个或多个「英文数字加空格」
        "([\\u4e00-\\u9fa5]|[a-z0-9]+)?",       // 右侧是中文，或者英文加空格
        Pattern.CASE_INSENSITIVE | Pattern.COMMENTS
    );
    
    // 中文数字到阿拉伯数字的映射
    private static final String[] CHINESE_NUMBERS = {
        "零", "一", "二", "三", "四", "五", "六", "七", "八", "九"
    };
    
    private static final String[] CHINESE_UNITS = {
        "", "十", "百", "千", "万", "十万", "百万", "千万", "亿"
    };
    
    // 需要清理的标点符号
    private static final String TRASH_PUNCTUATION = "，。,.!！?？；;：:";
    
    /**
     * 格式化文本
     * @param text 原始文本
     * @param formatNum 是否转换中文数字
     * @param formatSpell 是否调整中英文间隔
     * @param formatPunc 是否处理标点符号
     * @return 格式化后的文本
     */
    public String formatText(String text, boolean formatNum, boolean formatSpell, boolean formatPunc) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        
        String result = text;
        
        // 子词合并（如果启用FORMAT_SPELL）
        if (formatSpell) {
            result = mergeSubwords(result);
        }
        
        // 转换中文数字
        if (formatNum) {
            result = convertChineseNumbers(result);
        }
        
        // 调整中英文间隔
        if (formatSpell) {
            result = adjustSpacing(result);
        }
        
        // 处理标点符号
        if (formatPunc) {
            result = processPunctuation(result);
        }
        
        return result;
    }
    
    /**
     * 合并英文子词
     * 处理以@@结尾的子词，将其与下一个词合并
     * @param text 原始文本
     * @return 合并后的文本
     */
    private String mergeSubwords(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        
        String originalText = text;
        
        // 匹配以@@结尾的英文子词
        Pattern subwordPattern = Pattern.compile("([a-zA-Z]+)@@\\s*([a-zA-Z]+)");
        Matcher matcher = subwordPattern.matcher(text);
        
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String subword = matcher.group(1);
            String nextWord = matcher.group(2);
            String mergedWord = subword + nextWord;
            
            logger.debug("子词合并: '{}@@ {}' -> '{}'", subword, nextWord, mergedWord);
            matcher.appendReplacement(result, mergedWord);
        }
        matcher.appendTail(result);
        
        String mergedText = result.toString();
        if (!originalText.equals(mergedText)) {
            logger.info("子词合并前: '{}', 合并后: '{}'", originalText, mergedText);
        }
        
        return mergedText;
    }
    
    /**
     * 调整中英文间隔
     * 基于原始 Python 版本的 en_in_zh 正则表达式和 replacer 函数
     */
    public String adjustSpacing(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        
        Matcher matcher = EN_IN_ZH_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(sb, replacer(matcher));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
    
    /**
     * 替换器函数，对应原始 Python 版本的 replacer 函数
     */
    private String replacer(Matcher matcher) {
        String left = matcher.group(1);
        String center = matcher.group(2);
        String right = matcher.group(3);
        
        // 如果拼写字母中间有空格，就把空格都去掉
        String finalCenter = center;
        if (center != null) {
            // 移除不必要的空格
            finalCenter = center.replaceAll("((\\d) )?(\\b\\w) ?(?!\\w{2})", "$2$3").trim();
        }
        
        StringBuilder result = new StringBuilder();
        
        // 如果英文的左边有汉字或英文，给两组之间加上空格
        if (left != null) {
            String leftTrimmed = left.trim();
            String centerTrimmed = finalCenter.trim();
            
            // 检查是否需要添加空格
            if (leftTrimmed.matches(".*[\\u4e00-\\u9fa5]$") && 
                !centerTrimmed.matches("^\\d.*")) {
                result.append(leftTrimmed).append(" ");
            } else {
                result.append(leftTrimmed);
            }
        } else {
            // 检查前一个字符是否是中文
            int startIndex = matcher.start(2);
            if (startIndex > 0) {
                String fullMatch = matcher.group(0);
                if (startIndex - 1 < fullMatch.length()) {
                    char prevChar = fullMatch.charAt(startIndex - 1);
                    if (isChinese(prevChar) && !finalCenter.matches("^\\d.*")) {
                        result.append(" ");
                    }
                }
            }
        }
        
        result.append(finalCenter);
        
        // 如果英文的右边有汉字，给中英之间加上空格
        if (right != null) {
            String rightTrimmed = right.trim();
            String centerTrimmed = finalCenter.trim();
            
            if (!centerTrimmed.matches(".*\\d$")) {
                result.append(" ");
            }
            result.append(rightTrimmed);
        }
        
        return result.toString();
    }
    
    /**
     * 转换中文数字为阿拉伯数字
     */
    public String convertChineseNumbers(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        
        StringBuilder result = new StringBuilder();
        StringBuilder numberBuffer = new StringBuilder();
        
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            
            if (isChineseNumber(c)) {
                numberBuffer.append(c);
            } else {
                if (numberBuffer.length() > 0) {
                    result.append(parseChineseNumber(numberBuffer.toString()));
                    numberBuffer.setLength(0);
                }
                result.append(c);
            }
        }
        
        // 处理末尾的数字
        if (numberBuffer.length() > 0) {
            result.append(parseChineseNumber(numberBuffer.toString()));
        }
        
        return result.toString();
    }
    
    /**
     * 解析中文数字
     */
    private String parseChineseNumber(String chineseNumber) {
        if (chineseNumber.length() == 1) {
            // 单个数字
            for (int i = 0; i < CHINESE_NUMBERS.length; i++) {
                if (CHINESE_NUMBERS[i].equals(chineseNumber)) {
                    return String.valueOf(i);
                }
            }
        }
        
        // 复杂数字解析（简化版本）
        int result = 0;
        int temp = 0;
        
        for (int i = 0; i < chineseNumber.length(); i++) {
            char c = chineseNumber.charAt(i);
            
            if (c == '零') {
                continue;
            }
            
            // 查找数字
            int digit = -1;
            for (int j = 0; j < CHINESE_NUMBERS.length; j++) {
                if (CHINESE_NUMBERS[j].charAt(0) == c) {
                    digit = j;
                    break;
                }
            }
            
            if (digit != -1) {
                temp = digit;
            } else {
                // 查找单位
                for (int j = 0; j < CHINESE_UNITS.length; j++) {
                    if (CHINESE_UNITS[j].equals(String.valueOf(c))) {
                        if (j == 0) {
                            result += temp;
                        } else {
                            result += temp * Math.pow(10, j);
                        }
                        temp = 0;
                        break;
                    }
                }
            }
        }
        
        result += temp;
        return String.valueOf(result);
    }
    
    /**
     * 处理标点符号
     */
    public String processPunctuation(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        
        // 移除末尾的指定标点符号
        String result = text.trim();
        while (result.length() > 0 && TRASH_PUNCTUATION.indexOf(result.charAt(result.length() - 1)) != -1) {
            result = result.substring(0, result.length() - 1);
        }
        
        return result;
    }
    
    /**
     * 检查字符是否是中文字符
     */
    private boolean isChinese(char c) {
        return c >= 0x4e00 && c <= 0x9fff;
    }
    
    /**
     * 检查字符是否是中文数字
     */
    private boolean isChineseNumber(char c) {
        for (String number : CHINESE_NUMBERS) {
            if (number.charAt(0) == c) {
                return true;
            }
        }
        
        for (String unit : CHINESE_UNITS) {
            if (!unit.isEmpty() && unit.charAt(0) == c) {
                return true;
            }
        }
        
        return c == '零';
    }
    
    /**
     * 清理文本
     * 移除多余的空格和换行符
     */
    public String cleanText(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        
        return text.trim()
                  .replaceAll("\\s+", " ")  // 多个空格替换为单个空格
                  .replaceAll("\\n+", "\n") // 多个换行替换为单个换行
                  .trim();
    }
    
    /**
     * 分割句子
     * 根据标点符号分割文本为句子
     */
    public String[] splitSentences(String text) {
        if (text == null || text.isEmpty()) {
            return new String[0];
        }
        
        // 使用标点符号分割句子
        String[] sentences = text.split("[。！？.!?]+");
        
        // 清理每个句子
        for (int i = 0; i < sentences.length; i++) {
            sentences[i] = cleanText(sentences[i]);
        }
        
        return sentences;
    }
    
    /**
     * 合并句子
     * 将句子数组合并为文本
     */
    public String joinSentences(String[] sentences) {
        if (sentences == null || sentences.length == 0) {
            return "";
        }
        
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < sentences.length; i++) {
            if (i > 0) {
                result.append("。");
            }
            result.append(sentences[i]);
        }
        
        return result.toString();
    }
}

package com.capswriter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Token映射测试
 */
public class TokenMappingTest {
    public static void main(String[] args) {
        try {
            testTokenMapping();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private static void testTokenMapping() throws IOException {
        Path tokensPath = Path.of("models/paraformer-offline-zh/tokens.txt");
        if (!Files.exists(tokensPath)) {
            System.err.println("词汇表文件不存在: " + tokensPath);
            return;
        }
        
        System.out.println("=== Token映射测试 ===");
        
        List<String> lines = Files.readAllLines(tokensPath);
        System.out.println("总行数: " + lines.size());
        
        // 显示前10行
        System.out.println("\n前10行内容:");
        for (int i = 0; i < Math.min(10, lines.size()); i++) {
            System.out.println("行 " + i + ": " + lines.get(i));
        }
        
        // 测试解析逻辑
        List<String> tokens = new ArrayList<>();
        Map<String, Integer> tokenToId = new HashMap<>();
        
        // 找到最大索引值
        int maxIndex = 0;
        for (String line : lines) {
            String[] parts = line.trim().split("\\s+");
            if (parts.length >= 2) {
                try {
                    int index = Integer.parseInt(parts[parts.length - 1]);
                    maxIndex = Math.max(maxIndex, index);
                } catch (NumberFormatException e) {
                    // 忽略解析错误
                }
            }
        }
        
        System.out.println("\n最大索引: " + maxIndex);
        
        // 初始化tokens列表
        tokens = new ArrayList<>(Collections.nCopies(maxIndex + 1, ""));
        
        // 解析并填充tokens
        int loadedCount = 0;
        for (String line : lines) {
            String[] parts = line.trim().split("\\s+");
            if (parts.length >= 2) {
                try {
                    int index = Integer.parseInt(parts[parts.length - 1]);
                    // 重新组合token（可能包含空格）
                    StringBuilder tokenBuilder = new StringBuilder();
                    for (int i = 0; i < parts.length - 1; i++) {
                        if (i > 0) tokenBuilder.append(" ");
                        tokenBuilder.append(parts[i]);
                    }
                    String token = tokenBuilder.toString();
                    
                    if (index < tokens.size()) {
                        tokens.set(index, token);
                        tokenToId.put(token, index);
                        loadedCount++;
                    }
                } catch (NumberFormatException e) {
                    System.err.println("无法解析token索引: " + line);
                }
            }
        }
        
        System.out.println("成功加载 " + loadedCount + " 个token映射");
        
        // 验证关键token
        System.out.println("\n关键token验证:");
        if (tokens.size() > 0) System.out.println("Token 0: '" + tokens.get(0) + "'");
        if (tokens.size() > 1) System.out.println("Token 1: '" + tokens.get(1) + "'");
        if (tokens.size() > 2) System.out.println("Token 2: '" + tokens.get(2) + "'");
        if (tokens.size() > 2923) System.out.println("Token 2923: '" + tokens.get(2923) + "'");
        
        // 查找"你"和"好"
        System.out.println("\n查找'你'和'好':");
        for (int i = 0; i < Math.min(100, tokens.size()); i++) {
            String token = tokens.get(i);
            if (token.contains("你") || token.contains("好")) {
                System.out.println("Token " + i + ": '" + token + "'");
            }
        }
    }
}

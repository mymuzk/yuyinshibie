package com.capswriter;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.jar.JarFile;
import java.util.jar.JarEntry;
import java.util.Enumeration;

/**
 * 探索sherpa-onnx JAR文件中的API
 */
public class ExploreSherpaApi {
    public static void main(String[] args) {
        try {
            // JAR文件路径
            String jarPath = "lib/sherpa-onnx-v1.12.14.jar";
            File jarFile = new File(jarPath);
            
            if (!jarFile.exists()) {
                System.out.println("JAR文件不存在: " + jarPath);
                return;
            }
            
            System.out.println("=== 探索sherpa-onnx JAR文件 ===");
            System.out.println("JAR文件: " + jarFile.getAbsolutePath());
            System.out.println("文件大小: " + jarFile.length() + " 字节");
            
            // 加载JAR文件
            URL[] urls = {jarFile.toURI().toURL()};
            URLClassLoader classLoader = new URLClassLoader(urls);
            
            // 读取JAR文件内容
            try (JarFile jar = new JarFile(jarFile)) {
                Enumeration<JarEntry> entries = jar.entries();
                
                System.out.println("\n=== JAR文件内容 ===");
                while (entries.hasMoreElements()) {
                    JarEntry entry = entries.nextElement();
                    String name = entry.getName();
                    
                    // 只显示.class文件
                    if (name.endsWith(".class") && !name.contains("$")) {
                        String className = name.replace("/", ".").replace(".class", "");
                        System.out.println("类: " + className);
                        
                        // 尝试加载类
                        try {
                            Class<?> clazz = classLoader.loadClass(className);
                            System.out.println("  ✓ 成功加载: " + clazz.getName());
                            
                            // 显示公共方法
                            java.lang.reflect.Method[] methods = clazz.getDeclaredMethods();
                            for (java.lang.reflect.Method method : methods) {
                                if (java.lang.reflect.Modifier.isPublic(method.getModifiers())) {
                                    System.out.println("    方法: " + method.getName() + 
                                        "(" + java.util.Arrays.toString(method.getParameterTypes()) + ")");
                                }
                            }
                        } catch (Exception e) {
                            System.out.println("  ✗ 加载失败: " + e.getMessage());
                        }
                    }
                }
            }
            
            classLoader.close();
            
        } catch (Exception e) {
            System.err.println("探索失败: " + e.getMessage());
            e.printStackTrace();
        }
    }
}

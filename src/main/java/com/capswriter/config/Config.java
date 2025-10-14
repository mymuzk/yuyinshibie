package com.capswriter.config;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 全局配置类
 * 包含服务端和客户端的配置参数
 */
public class Config {
    
    // 服务端配置
    public static class Server {
        public static final String DEFAULT_HOST = "0.0.0.0";
        public static final int DEFAULT_PORT = 6016;
        public static final boolean FORMAT_NUM = true;  // 输出时是否将中文数字转为阿拉伯数字
        public static final boolean FORMAT_PUNC = true; // 输出时是否启用标点符号引擎
        public static final boolean FORMAT_SPELL = true; // 输出时是否调整中英之间的空格
    }
    
    // 客户端配置
    public static class Client {
        public static final String DEFAULT_HOST = "127.0.0.1";
        public static final int DEFAULT_PORT = 6016;
        
        // 快捷键配置
        public static final String SHORTCUT_KEY = "CAPS_LOCK"; // 控制录音的快捷键
        public static final boolean HOLD_MODE = true;          // 长按模式
        public static final boolean SUPPRESS = false;          // 是否阻塞按键事件
        public static final boolean RESTORE_KEY = true;        // 录音完成后是否恢复按键状态
        public static final double THRESHOLD = 0.3;            // 触发语音识别的时间阈值(秒)
        
        // 输出配置
        public static final boolean PASTE = true;              // 是否以粘贴方式输出结果
        public static final boolean RESTORE_CLIP = true;       // 模拟粘贴后是否恢复剪贴板
        
        // 音频配置
        public static final boolean SAVE_AUDIO = true;         // 是否保存录音文件
        public static final int AUDIO_NAME_LEN = 20;           // 录音文件名长度
        public static final String TRASH_PUNC = "，。,.!！";    // 要消除的末尾标点
        
        // 热词配置
        public static final boolean HOT_ZH = true;             // 是否启用中文热词替换
        public static final boolean POLYPHONE = true;          // 多音字匹配
        public static final boolean TONE = false;              // 是否要求匹配声调
        public static final boolean HOT_EN = true;             // 是否启用英文热词替换
        public static final boolean HOT_RULE = true;           // 是否启用自定义规则替换
        public static final boolean HOT_KWD = true;            // 是否启用关键词日记功能
        
        // 分段配置
        public static final int MIC_SEG_DURATION = 15;         // 麦克风听写时分段长度(秒)
        public static final int MIC_SEG_OVERLAP = 2;           // 麦克风听写时分段重叠(秒)
        public static final int FILE_SEG_DURATION = 25;        // 转录文件时分段长度(秒)
        public static final int FILE_SEG_OVERLAP = 2;          // 转录文件时分段重叠(秒)
    }
    
    // 模型路径配置
    public static class ModelPaths {
        public static final Path MODEL_DIR = java.nio.file.Paths.get("models");
        public static final Path PARAFORMER_PATH = MODEL_DIR.resolve("paraformer-offline-zh/model.int8.onnx");
        public static final Path TOKENS_PATH = MODEL_DIR.resolve("paraformer-offline-zh/tokens.txt");
        public static final Path PUNC_MODEL_DIR = MODEL_DIR.resolve("punc_ct-transformer_cn-en");
    }
    
    // Paraformer 模型参数
    public static class ParaformerArgs {
        public static final int NUM_THREADS = 6;
        public static final int SAMPLE_RATE = 16000;
        public static final int FEATURE_DIM = 80;   // 修复：原始项目使用80维特征
        public static final String DECODING_METHOD = "greedy_search";
        public static final boolean DEBUG = false;
    }
    
    // 音频配置
    public static class Audio {
        public static final int SAMPLE_RATE = 48000;  // 修复：原始项目使用48000Hz录音
        public static final int CHANNELS = 1;
        public static final int SAMPLE_SIZE = 16;
        public static final String FORMAT = "PCM";
    }
    
    // 文件路径配置
    public static class Paths {
        public static final Path CONFIG_DIR = java.nio.file.Paths.get("src/main/resources/config");
        public static final Path HOT_ZH_FILE = CONFIG_DIR.resolve("hot-zh.txt");
        public static final Path HOT_EN_FILE = CONFIG_DIR.resolve("hot-en.txt");
        public static final Path HOT_RULE_FILE = CONFIG_DIR.resolve("hot-rule.txt");
        public static final Path KEYWORDS_FILE = CONFIG_DIR.resolve("keywords.txt");
        public static final Path DIARY_DIR = java.nio.file.Paths.get("diary");
        public static final Path ASSETS_DIR = java.nio.file.Paths.get("assets");
    }
}

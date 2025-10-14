# CapsWriter Offline - Java 版本

一个完全离线的语音识别和字幕生成工具，基于 Java 和 JavaFX 开发。

## 功能特性

### 🎤 语音识别
- **完全离线**：基于 ONNX Runtime 和 Paraformer 模型，无需网络连接
- **低延迟**：实时语音识别，支持无限时长录音
- **高精度**：支持中英混输，自动处理数字转换和字符间隔调整

### 🔥 热词系统
- **中文热词**：基于拼音匹配，支持多音字和声调控制
- **英文热词**：直接字符串匹配，支持大小写不敏感
- **自定义规则**：支持正则表达式替换规则

### 📝 日记功能
- **自动记录**：识别结果自动保存到日记文件
- **关键词分类**：支持按关键词自动分类存储
- **时间戳记录**：每条记录包含详细的时间信息

### 🎬 字幕生成
- **音视频转录**：支持 MP3、WAV、M4A 等格式
- **SRT 字幕**：自动生成标准 SRT 字幕文件
- **时间戳对齐**：精确的字级时间戳匹配

### 🖥️ 现代化界面
- **JavaFX GUI**：现代化的图形用户界面
- **拖放支持**：支持文件拖放操作
- **实时状态**：录音状态和连接状态实时显示

## 技术架构

### 核心组件
- **语音识别**：基于 ONNX Runtime 和 Paraformer 模型
- **音频处理**：自定义 Fbank 特征提取器
- **文本处理**：中英文间隔调整、数字转换、热词替换
- **字幕生成**：TXT/JSON 到 SRT 的转换算法

### 系统架构
```
┌─────────────────┐    WebSocket    ┌─────────────────┐
│   JavaFX GUI    │ ◄─────────────► │   Server Core   │
│   Client        │                 │   Recognition   │
└─────────────────┘                 └─────────────────┘
         │                                   │
         ▼                                   ▼
┌─────────────────┐                 ┌─────────────────┐
│  Audio Capture  │                 │  ONNX Runtime   │
│  Hot Words      │                 │  Paraformer     │
│  Diary System   │                 │  Text Format    │
└─────────────────┘                 └─────────────────┘
```

## 快速开始

### 环境要求
- Java 17 或更高版本
- Maven 3.6 或更高版本
- 至少 4GB 内存（用于模型加载）

### 安装步骤

1. **克隆项目**
```bash
git clone https://github.com/your-username/capswriter-offline-java.git
cd capswriter-offline-java
```

2. **下载模型文件**
```bash
# 创建模型目录
mkdir -p models/paraformer-offline-zh
mkdir -p models/punc_ct-transformer_cn-en

# 下载 Paraformer 模型（需要从 FunASR 官方获取）
# 将模型文件放置到 models/paraformer-offline-zh/ 目录下
```

3. **编译项目**
```bash
mvn clean compile
```

4. **运行项目**

### 🚀 超简单启动方式

**Windows 用户**：直接双击运行
- `start-gui.bat` - 启动图形界面 ⭐ **推荐**
- `start-server.bat` - 启动服务端

### 📋 使用方式

#### 方式一：图形界面（推荐）
**双击 `start-gui.bat`** 即可启动完整的 GUI 界面！

#### 方式二：服务端模式
1. 双击 `start-server.bat` 启动服务端
2. 使用客户端连接（需要单独开发客户端）

### 模型文件结构
```
models/
├── paraformer-offline-zh/
│   ├── model.int8.onnx          # Paraformer 模型文件
│   ├── tokens.txt               # 词汇表
│   ├── config.yaml              # 模型配置
│   └── README.md                # 模型说明
└── punc_ct-transformer_cn-en/
    ├── model.onnx               # 标点符号模型
    ├── tokens.txt               # 标点符号词汇表
    └── config.yaml              # 标点符号配置
```

## 配置说明

### 客户端配置
```java
// 快捷键配置
public static final String SHORTCUT_KEY = "CAPS_LOCK";  // 录音快捷键
public static final boolean HOLD_MODE = true;           // 长按模式
public static final double THRESHOLD = 0.3;            // 触发阈值(秒)

// 输出配置
public static final boolean PASTE = true;               // 自动粘贴
public static final boolean RESTORE_CLIP = true;        // 恢复剪贴板

// 热词配置
public static final boolean HOT_ZH = true;              // 启用中文热词
public static final boolean POLYPHONE = true;           // 多音字匹配
public static final boolean TONE = false;               // 忽略声调
```

### 服务端配置
```java
// 服务端配置
public static final String DEFAULT_HOST = "0.0.0.0";    // 监听地址
public static final int DEFAULT_PORT = 6016;            // 监听端口

// 格式化配置
public static final boolean FORMAT_NUM = true;          // 数字转换
public static final boolean FORMAT_PUNC = true;         // 标点符号
public static final boolean FORMAT_SPELL = true;        // 中英文间隔
```

## 使用指南

### 基本使用

1. **启动服务端**
   - 点击 "启动服务端" 按钮
   - 等待模型加载完成（约 30-60 秒）

2. **连接客户端**
   - 点击 "连接服务端" 按钮
   - 确认连接状态显示为 "已连接"

3. **开始录音**
   - 点击 "开始录音" 按钮或使用快捷键（默认 Caps Lock）
   - 说话内容将实时识别并显示

4. **查看结果**
   - 识别结果显示在文本区域
   - 可手动编辑和保存结果

### 高级功能

#### 热词管理
- 编辑 `config/hot-zh.txt` 添加中文热词
- 编辑 `config/hot-en.txt` 添加英文热词
- 编辑 `config/hot-rule.txt` 添加替换规则

#### 日记功能
- 识别结果自动保存到 `diary/年份/月份/日期.md`
- 关键词匹配的结果保存到 `diary/年份/月份/关键词-日期.md`
- 编辑 `config/keywords.txt` 添加关键词

#### 字幕生成
- 拖放音频文件到界面进行转录
- 支持编辑 TXT 文件调整字幕内容
- 自动生成 SRT 字幕文件

## 开发指南

### 项目结构
```
src/main/java/com/capswriter/
├── audio/                 # 音频处理模块
│   ├── AudioProcessor.java
│   └── FbankExtractor.java
├── client/                # 客户端模块
│   └── CapsWriterClient.java
├── config/                # 配置模块
│   └── Config.java
├── diary/                 # 日记模块
│   └── DiaryManager.java
├── gui/                   # GUI 模块
│   └── CapsWriterApplication.java
├── recognition/           # 语音识别模块
│   └── SpeechRecognizer.java
├── server/                # 服务端模块
│   └── CapsWriterServer.java
├── subtitle/              # 字幕模块
│   └── SubtitleGenerator.java
└── text/                  # 文本处理模块
    ├── HotWordProcessor.java
    └── TextFormatter.java
```

### 核心算法

#### 中英文间隔调整
基于正则表达式的中英文间隔自动调整算法：
```java
// 匹配模式：([中文|英文+空格])(英文数字+空格)([中文|英文])
Pattern EN_IN_ZH_PATTERN = Pattern.compile(
    "([\\u4e00-\\u9fa5]|[a-z0-9]+\\s)?" +
    "([a-z0-9 ]+)" +
    "([\\u4e00-\\u9fa5]|[a-z0-9]+)?"
);
```

#### 中文热词匹配
基于拼音的多音字匹配算法：
```java
// 生成所有可能的拼音组合
private List<List<String>> generatePinyinSequences(String text) {
    // 1. 获取每个字符的所有拼音
    // 2. 生成笛卡尔积组合
    // 3. 返回所有可能的拼音序列
}
```

#### 字幕时间戳对齐
基于贪心匹配的字幕时间戳对齐算法：
```java
// 匹配文本行与单词时间戳
private List<Subtitle> matchLinesWithWords(List<String> textLines, List<WordTimestamp> words) {
    // 1. 使用滑动窗口匹配文本
    // 2. 贪心选择最佳匹配
    // 3. 生成带时间戳的字幕
}
```

### 测试
```bash
# 运行所有测试
mvn test

# 运行特定测试类
mvn test -Dtest=TextFormatterTest

# 生成测试报告
mvn surefire-report:report
```

## 性能优化

### 内存优化
- 模型加载时使用内存映射
- 音频数据流式处理
- 及时释放不需要的资源

### 延迟优化
- 音频分段处理
- 并行特征提取
- 异步结果处理

### 准确性优化
- 多音字匹配
- 上下文感知
- 置信度过滤

## 常见问题

### Q: 模型加载失败
A: 检查模型文件路径和权限，确保模型文件完整下载。

### Q: 录音没有声音
A: 检查麦克风权限和音频设备设置。

### Q: 识别准确率低
A: 调整麦克风位置，添加相关热词，检查音频质量。

### Q: 快捷键不响应
A: 确保程序有系统权限，检查快捷键冲突。

## 贡献指南

欢迎提交 Issue 和 Pull Request！

### 开发环境设置
1. 安装 Java 17 和 Maven
2. 导入项目到 IDE
3. 运行 `mvn clean compile` 验证环境

### 代码规范
- 遵循 Google Java Style Guide
- 添加适当的注释和文档
- 编写单元测试

## 许可证

本项目采用 MIT 许可证。详见 [LICENSE](LICENSE) 文件。

## 致谢

- [FunASR](https://github.com/alibaba-damo-academy/FunASR) - 提供语音识别模型
- [ONNX Runtime](https://github.com/microsoft/onnxruntime) - 提供推理引擎
- [JavaFX](https://openjfx.io/) - 提供 GUI 框架
- [Pinyin4j](https://github.com/belerweb/pinyin4j) - 提供中文拼音支持

## 更新日志

### v1.0.0 (2024-01-01)
- 初始版本发布
- 支持基本语音识别功能
- 实现热词替换系统
- 添加日记记录功能
- 支持字幕生成
- 提供 JavaFX GUI 界面

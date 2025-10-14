package com.capswriter.client;

import com.capswriter.audio.AudioProcessor;
import com.capswriter.config.Config;
import com.capswriter.diary.DiaryManager;
import com.capswriter.text.EnhancedHotWordProcessor;
import com.capswriter.text.TextFormatter;
import com.capswriter.recognition.SherpaOnnxRecognizer;
import com.capswriter.ui.UIUtils;
import com.github.kwhat.jnativehook.GlobalScreen;
import com.github.kwhat.jnativehook.NativeHookException;
import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.animation.FadeTransition;
import javafx.animation.ScaleTransition;
import javafx.util.Duration;

import java.util.ArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.LineUnavailableException;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.CompletableFuture;

/**
 * 独立客户端应用
 * 像 CapsWriter Offline 一样的完整客户端
 */
public class StandaloneClient extends Application implements NativeKeyListener {
    private static final Logger logger = LoggerFactory.getLogger(StandaloneClient.class);
    
    private Stage primaryStage;
    private SherpaOnnxRecognizer speechRecognizer;
    private AudioProcessor audioProcessor;
    private EnhancedHotWordProcessor hotWordProcessor;
    private TextFormatter textFormatter;
    private DiaryManager diaryManager;
    
    // UI 组件
    private Label statusLabel;
    private Label recordingLabel;
    private TextArea resultTextArea;
    private ProgressBar progressBar;
    private Button recordButton;
    private Button clearButton;
    private Button settingsButton;
    private Button minimizeButton;
    private Button closeButton;
    private CheckBox autoPasteCheckBox;
    private CheckBox diaryCheckBox;
    
    // 状态变量
    private final AtomicBoolean isRecording = new AtomicBoolean(false);
    private final AtomicBoolean isConnected = new AtomicBoolean(false);
    private final AtomicLong lastKeyPressTime = new AtomicLong(0);
    private final AtomicBoolean keyPressed = new AtomicBoolean(false);
    
    private String originalClipboardContent;
    
    @Override
    public void start(Stage primaryStage) throws Exception {
        this.primaryStage = primaryStage;
        
        // 初始化中文字体支持
        UIUtils.initChineseFont();
        logger.info("JavaFX中文字体初始化完成: {}", UIUtils.getCurrentChineseFontName());
        
        // 初始化组件
        initializeComponents();
        
        // 创建界面
        Scene scene = createClientScene();
        
        // 配置窗口
        configureStage(primaryStage, scene);
        
        // 显示窗口
        primaryStage.show();
        
        // 启动动画
        startWelcomeAnimation();
        
        // 注册全局快捷键
        registerGlobalShortcut();
        
        logger.info("CapsWriter 独立客户端启动成功");
    }
    
    /**
     * 初始化组件
     */
    private void initializeComponents() {
        try {
            logger.info("初始化客户端组件...");
            
            // 初始化语音识别器
            try {
                speechRecognizer = new SherpaOnnxRecognizer();
                logger.info("语音识别器初始化完成");
            } catch (Exception e) {
                logger.error("语音识别器初始化失败，将使用模拟模式", e);
                speechRecognizer = null; // 设置为null，后续会检查
            }
            
            // 初始化音频处理器
            audioProcessor = new AudioProcessor();
            logger.info("音频处理器初始化完成");
            
            // 初始化热词处理器
            hotWordProcessor = new EnhancedHotWordProcessor();
            logger.info("热词处理器初始化完成");
            
            // 初始化文本格式化器
            textFormatter = new TextFormatter();
            logger.info("文本格式化器初始化完成");
            
            // 初始化日记管理器
            diaryManager = new DiaryManager();
            logger.info("日记管理器初始化完成");
            
            isConnected.set(true);
            logger.info("所有组件初始化完成");
            
        } catch (Exception e) {
            logger.error("组件初始化失败", e);
            showErrorDialog("初始化失败", "无法初始化语音识别组件: " + e.getMessage());
        }
    }
    
    /**
     * 创建客户端场景
     */
    private Scene createClientScene() {
        // 创建主容器
        VBox mainContainer = new VBox(20);
        mainContainer.setPadding(new Insets(20));
        mainContainer.setStyle("-fx-background-color: linear-gradient(to bottom, #667eea 0%, #764ba2 100%);");
        
        // 创建标题栏
        HBox titleBar = createTitleBar();
        
        // 创建状态区域
        HBox statusArea = createStatusArea();
        
        // 创建录音区域
        VBox recordingArea = createRecordingArea();
        
        // 创建结果显示区域
        VBox resultArea = createResultArea();
        
        // 创建控制按钮区域
        HBox controlArea = createControlArea();
        
        // 创建选项区域
        HBox optionsArea = createOptionsArea();
        
        // 组装界面
        mainContainer.getChildren().addAll(
            titleBar,
            statusArea,
            recordingArea,
            resultArea,
            controlArea,
            optionsArea
        );
        
        // 创建场景
        Scene scene = new Scene(mainContainer, 800, 700);
        
        // 添加键盘事件监听
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKeyPress);
        
        return scene;
    }
    
    /**
     * 创建标题栏
     */
    private HBox createTitleBar() {
        HBox titleBar = new HBox(10);
        titleBar.setAlignment(Pos.CENTER_LEFT);
        titleBar.setPadding(new Insets(10, 20, 10, 20));
        titleBar.setStyle("-fx-background-color: rgba(255,255,255,0.1); -fx-background-radius: 10;");
        
        // 应用图标
        Label iconLabel = new Label("🎤");
        iconLabel.setFont(Font.font(24));
        
        // 应用标题
        Label titleLabel = new Label("CapsWriter Offline Client");
        titleLabel.setFont(UIUtils.getChineseBoldFont(18));
        titleLabel.setTextFill(Color.WHITE);
        
        // 版本信息
        Label versionLabel = new Label("v1.0.0 - 独立客户端");
        versionLabel.setFont(Font.font(12));
        versionLabel.setTextFill(Color.rgb(255, 255, 255, 0.7));
        
        // 窗口控制按钮
        HBox windowControls = createWindowControls();
        
        // 布局
        HBox leftSection = new HBox(10, iconLabel, titleLabel, versionLabel);
        leftSection.setAlignment(Pos.CENTER_LEFT);
        
        HBox rightSection = new HBox(windowControls);
        rightSection.setAlignment(Pos.CENTER_RIGHT);
        
        titleBar.getChildren().addAll(leftSection, rightSection);
        HBox.setHgrow(leftSection, Priority.ALWAYS);
        
        return titleBar;
    }
    
    /**
     * 创建窗口控制按钮
     */
    private HBox createWindowControls() {
        HBox controls = new HBox(5);
        
        // 最小化按钮
        minimizeButton = createControlButton("−", "#4CAF50");
        minimizeButton.setOnAction(e -> primaryStage.setIconified(true));
        
        // 关闭按钮
        closeButton = createControlButton("×", "#F44336");
        closeButton.setOnAction(e -> primaryStage.close());
        
        controls.getChildren().addAll(minimizeButton, closeButton);
        
        return controls;
    }
    
    /**
     * 创建控制按钮
     */
    private Button createControlButton(String text, String color) {
        Button button = new Button(text);
        button.setPrefSize(30, 30);
        button.setStyle(String.format(
            "-fx-background-color: %s; -fx-text-fill: white; -fx-font-weight: bold; " +
            "-fx-background-radius: 15; -fx-border-radius: 15;",
            color
        ));
        
        // 悬停效果
        button.setOnMouseEntered(e -> button.setStyle(String.format(
            "-fx-background-color: %s; -fx-text-fill: white; -fx-font-weight: bold; " +
            "-fx-background-radius: 15; -fx-border-radius: 15; -fx-scale-x: 1.1; -fx-scale-y: 1.1;",
            color
        )));
        
        button.setOnMouseExited(e -> button.setStyle(String.format(
            "-fx-background-color: %s; -fx-text-fill: white; -fx-font-weight: bold; " +
            "-fx-background-radius: 15; -fx-border-radius: 15;",
            color
        )));
        
        return button;
    }
    
    /**
     * 创建状态区域
     */
    private HBox createStatusArea() {
        HBox statusArea = new HBox(20);
        statusArea.setAlignment(Pos.CENTER);
        statusArea.setPadding(new Insets(10));
        statusArea.setStyle("-fx-background-color: rgba(255,255,255,0.1); -fx-background-radius: 10;");
        
        // 连接状态
        Label connectionLabel = new Label("🔗 系统状态");
        connectionLabel.setFont(Font.font(14));
        connectionLabel.setTextFill(Color.WHITE);
        
        statusLabel = new Label("已就绪");
        statusLabel.setFont(UIUtils.getChineseBoldFont(14));
        statusLabel.setTextFill(Color.rgb(76, 175, 80));
        
        // 录音状态
        Label recordingStatusLabel = new Label("🎤 录音状态");
        recordingStatusLabel.setFont(Font.font(14));
        recordingStatusLabel.setTextFill(Color.WHITE);
        
        recordingLabel = new Label("待机");
        recordingLabel.setFont(UIUtils.getChineseBoldFont(14));
        recordingLabel.setTextFill(Color.rgb(76, 175, 80));
        
        statusArea.getChildren().addAll(
            connectionLabel, statusLabel,
            new Label("  |  "),
            recordingStatusLabel, recordingLabel
        );
        
        return statusArea;
    }
    
    /**
     * 创建录音区域
     */
    private VBox createRecordingArea() {
        VBox recordingArea = new VBox(20);
        recordingArea.setAlignment(Pos.CENTER);
        recordingArea.setPadding(new Insets(20));
        recordingArea.setStyle("-fx-background-color: rgba(255,255,255,0.1); -fx-background-radius: 15;");
        
        // 录音按钮
        recordButton = new Button("🎤 开始录音");
        recordButton.setPrefSize(200, 80);
        recordButton.setFont(UIUtils.getChineseBoldFont(16));
        recordButton.setStyle(
            "-fx-background-color: linear-gradient(to bottom, #4CAF50, #45a049); " +
            "-fx-text-fill: white; -fx-background-radius: 40; -fx-border-radius: 40; " +
            "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.3), 10, 0, 0, 5);"
        );
        
        // 按钮动画效果
        addButtonAnimation(recordButton);
        
        // 按钮点击事件
        recordButton.setOnAction(e -> toggleRecording());
        
        // 进度条
        progressBar = new ProgressBar(0);
        progressBar.setPrefWidth(300);
        progressBar.setPrefHeight(8);
        progressBar.setStyle(
            "-fx-accent: #4CAF50; -fx-background-color: rgba(255,255,255,0.3); " +
            "-fx-background-radius: 4; -fx-border-radius: 4;"
        );
        progressBar.setVisible(false);
        
        // 提示文本
        Label tipLabel = new Label("按 Caps Lock 键或点击按钮开始录音");
        tipLabel.setFont(Font.font(12));
        tipLabel.setTextFill(Color.rgb(255, 255, 255, 0.8));
        
        recordingArea.getChildren().addAll(recordButton, progressBar, tipLabel);
        
        return recordingArea;
    }
    
    /**
     * 创建结果显示区域
     */
    private VBox createResultArea() {
        VBox resultArea = new VBox(10);
        resultArea.setPadding(new Insets(15));
        resultArea.setStyle("-fx-background-color: rgba(255,255,255,0.1); -fx-background-radius: 10;");
        
        // 标题
        Label resultTitle = new Label("📝 识别结果");
        resultTitle.setFont(UIUtils.getChineseBoldFont(16));
        resultTitle.setTextFill(Color.WHITE);
        
        // 文本区域
        resultTextArea = new TextArea();
        resultTextArea.setPrefRowCount(8);
        resultTextArea.setFont(UIUtils.getChineseFont(14));
        resultTextArea.setStyle(
            "-fx-background-color: rgba(255,255,255,0.9); -fx-text-fill: #333; " +
            "-fx-background-radius: 8; -fx-border-radius: 8; " +
            "-fx-border-color: rgba(255,255,255,0.3); -fx-border-width: 1;"
        );
        resultTextArea.setPromptText("识别结果将显示在这里...");
        
        resultArea.getChildren().addAll(resultTitle, resultTextArea);
        
        return resultArea;
    }
    
    /**
     * 创建控制按钮区域
     */
    private HBox createControlArea() {
        HBox controlArea = new HBox(20);
        controlArea.setAlignment(Pos.CENTER);
        controlArea.setPadding(new Insets(10));
        
        // 清空按钮
        clearButton = createStyledButton("🗑️ 清空", "#FF9800");
        clearButton.setOnAction(e -> clearResults());
        
        // 设置按钮
        settingsButton = createStyledButton("⚙️ 设置", "#2196F3");
        settingsButton.setOnAction(e -> showSettingsDialog());
        
        controlArea.getChildren().addAll(clearButton, settingsButton);
        
        return controlArea;
    }
    
    /**
     * 创建选项区域
     */
    private HBox createOptionsArea() {
        HBox optionsArea = new HBox(30);
        optionsArea.setAlignment(Pos.CENTER);
        optionsArea.setPadding(new Insets(10));
        optionsArea.setStyle("-fx-background-color: rgba(255,255,255,0.1); -fx-background-radius: 10;");
        
        // 自动粘贴选项
        autoPasteCheckBox = new CheckBox("自动粘贴结果");
        autoPasteCheckBox.setSelected(true);
        autoPasteCheckBox.setTextFill(Color.WHITE);
        autoPasteCheckBox.setFont(Font.font(14));
        
        // 日记记录选项
        diaryCheckBox = new CheckBox("记录到日记");
        diaryCheckBox.setSelected(true);
        diaryCheckBox.setTextFill(Color.WHITE);
        diaryCheckBox.setFont(Font.font(14));
        
        optionsArea.getChildren().addAll(autoPasteCheckBox, diaryCheckBox);
        
        return optionsArea;
    }
    
    /**
     * 创建样式化按钮
     */
    private Button createStyledButton(String text, String color) {
        Button button = new Button(text);
        button.setPrefSize(120, 40);
        button.setFont(Font.font("Microsoft YaHei", FontWeight.BOLD, 14));
        button.setStyle(String.format(
            "-fx-background-color: %s; -fx-text-fill: white; " +
            "-fx-background-radius: 20; -fx-border-radius: 20; " +
            "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.2), 5, 0, 0, 2);",
            color
        ));
        
        // 悬停效果
        button.setOnMouseEntered(e -> {
            ScaleTransition scaleTransition = new ScaleTransition(Duration.millis(100), button);
            scaleTransition.setToX(1.05);
            scaleTransition.setToY(1.05);
            scaleTransition.play();
        });
        
        button.setOnMouseExited(e -> {
            ScaleTransition scaleTransition = new ScaleTransition(Duration.millis(100), button);
            scaleTransition.setToX(1.0);
            scaleTransition.setToY(1.0);
            scaleTransition.play();
        });
        
        return button;
    }
    
    /**
     * 添加按钮动画
     */
    private void addButtonAnimation(Button button) {
        // 点击动画
        button.setOnMousePressed(e -> {
            ScaleTransition scaleTransition = new ScaleTransition(Duration.millis(100), button);
            scaleTransition.setToX(0.95);
            scaleTransition.setToY(0.95);
            scaleTransition.play();
        });
        
        button.setOnMouseReleased(e -> {
            ScaleTransition scaleTransition = new ScaleTransition(Duration.millis(100), button);
            scaleTransition.setToX(1.0);
            scaleTransition.setToY(1.0);
            scaleTransition.play();
        });
    }
    
    /**
     * 配置窗口
     */
    private void configureStage(Stage stage, Scene scene) {
        stage.setTitle("CapsWriter Offline - 独立客户端");
        stage.setScene(scene);
        stage.setResizable(true);
        stage.setMinWidth(600);
        stage.setMinHeight(500);
        
        // 移除默认的窗口控制按钮
        stage.initStyle(StageStyle.UNDECORATED);
        
        // 窗口关闭事件
        stage.setOnCloseRequest(e -> {
            e.consume();
            showExitConfirmation();
        });
    }
    
    /**
     * 处理键盘事件
     */
    private void handleKeyPress(KeyEvent event) {
        if (event.getCode() == KeyCode.CAPS) {
            toggleRecording();
            event.consume();
        }
    }
    
    /**
     * 切换录音状态
     */
    private void toggleRecording() {
        if (isRecording.get()) {
            stopRecording();
        } else {
            startRecording();
        }
    }
    
    /**
     * 开始录音（连续录音模式）
     */
    private void startRecording() {
        try {
            isRecording.set(true);
            recordButton.setText("⏹️ 停止录音");
            recordButton.setStyle(
                "-fx-background-color: linear-gradient(to bottom, #F44336, #d32f2f); " +
                "-fx-text-fill: white; -fx-background-radius: 40; -fx-border-radius: 40; " +
                "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.3), 10, 0, 0, 5);"
            );
            
            recordingLabel.setText("连续录音中...");
            recordingLabel.setTextFill(Color.rgb(244, 67, 54));
            
            progressBar.setVisible(true);
            progressBar.setProgress(-1); // 不确定进度
            
            // 设置音频片段监听器
            audioProcessor.setAudioSegmentListener(this::handleAudioSegment);
            
            // 开始连续录音
            audioProcessor.startContinuousRecording();
            
            logger.info("开始连续录音");
        } catch (Exception e) {
            logger.error("开始录音失败", e);
            showErrorDialog("录音失败", "无法开始录音: " + e.getMessage());
            stopRecording();
        }
    }
    
    /**
     * 停止录音
     */
    private void stopRecording() {
        try {
            isRecording.set(false);
            recordButton.setText("🎤 开始录音");
            recordButton.setStyle(
                "-fx-background-color: linear-gradient(to bottom, #4CAF50, #45a049); " +
                "-fx-text-fill: white; -fx-background-radius: 40; -fx-border-radius: 40; " +
                "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.3), 10, 0, 0, 5);"
            );
            
            recordingLabel.setText("处理中...");
            recordingLabel.setTextFill(Color.rgb(255, 193, 7));
            
            progressBar.setProgress(0.5);
            
            // 显示处理中状态
            Platform.runLater(() -> {
                recordingLabel.setText("处理中...");
                recordingLabel.setTextFill(Color.rgb(255, 152, 0));
                progressBar.setVisible(true);
            });
            
            // 获取最后录制的音频数据
            byte[] finalAudioData = audioProcessor.getAllAudioData();
            logger.info("获取最终音频数据: {} 字节", finalAudioData.length);
            
            // 停止连续录音
            audioProcessor.stopContinuousRecording();
            
            // 处理最后的音频片段
            if (finalAudioData.length > 0) {
                handleAudioSegment(finalAudioData);
            }
            
            logger.info("停止录音");
        } catch (Exception e) {
            logger.error("停止录音失败", e);
            showErrorDialog("录音失败", "无法停止录音: " + e.getMessage());
        }
    }
    
    /**
     * 处理音频片段（连续录音的回调）
     */
    private void handleAudioSegment(byte[] audioData) {
        if (audioData == null || audioData.length == 0) {
            return;
        }
        
        logger.info("处理音频片段: {} 字节", audioData.length);
        
        // 在后台线程中处理音频片段
        CompletableFuture.supplyAsync(() -> {
            try {
                // 检查语音识别器是否可用
                if (speechRecognizer == null) {
                    logger.warn("语音识别器未初始化，返回模拟结果");
                    return new SherpaOnnxRecognizer.RecognitionResult("模拟识别结果", 0.8, new ArrayList<>());
                }
                
                // 执行语音识别
                return speechRecognizer.recognize(audioData);
            } catch (Exception e) {
                logger.error("音频片段识别失败", e);
                return null;
            }
        }).thenAccept(result -> {
            // 处理识别结果
            Platform.runLater(() -> {
                if (result != null && !result.getText().isEmpty()) {
                    handleRecognitionResult(result.getText(), result.getConfidence());
                }
            });
        });
    }
    
    /**
     * 处理识别结果
     */
    private void handleRecognitionResult(String text, double confidence) {
        logger.info("识别结果: {} (置信度: {})", text, String.format("%.3f", confidence));
        
        try {
            // 应用热词替换
            String processedText = hotWordProcessor.processHotWords(text);
            
            // 应用文本格式化（禁用标点符号处理，因为sherpa-onnx已经处理了）
            String formattedText = textFormatter.formatText(processedText, 
                Config.Server.FORMAT_NUM, Config.Server.FORMAT_SPELL, false); // 禁用标点符号处理
            
            // 显示结果
            resultTextArea.appendText(formattedText + "\n");
            
            // 自动粘贴
            if (autoPasteCheckBox.isSelected()) {
                outputResult(formattedText);
            }
            
            // 记录到日记
            if (diaryCheckBox.isSelected()) {
                diaryManager.recordResult(formattedText, null);
            }
            
        } catch (Exception e) {
            logger.error("处理识别结果失败", e);
            showErrorDialog("处理失败", "无法处理识别结果: " + e.getMessage());
        }
    }
    
    /**
     * 输出识别结果
     */
    private void outputResult(String text) throws Exception {
        // 保存原始剪贴板内容
        if (Config.Client.RESTORE_CLIP) {
            originalClipboardContent = getClipboardContent();
        }
        
        // 设置新的剪贴板内容
        setClipboardContent(text);
        
        // 模拟 Ctrl+V 粘贴
        simulatePaste();
        
        // 恢复原始剪贴板内容
        if (Config.Client.RESTORE_CLIP && originalClipboardContent != null) {
            Thread.sleep(100); // 等待粘贴完成
            setClipboardContent(originalClipboardContent);
        }
    }
    
    /**
     * 获取剪贴板内容
     */
    private String getClipboardContent() {
        try {
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            Transferable contents = clipboard.getContents(null);
            if (contents != null && contents.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.stringFlavor)) {
                return (String) contents.getTransferData(java.awt.datatransfer.DataFlavor.stringFlavor);
            }
        } catch (Exception e) {
            logger.warn("获取剪贴板内容失败", e);
        }
        return null;
    }
    
    /**
     * 设置剪贴板内容
     */
    private void setClipboardContent(String text) {
        try {
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            StringSelection selection = new StringSelection(text);
            clipboard.setContents(selection, null);
        } catch (Exception e) {
            logger.warn("设置剪贴板内容失败", e);
        }
    }
    
    /**
     * 模拟粘贴操作
     */
    private void simulatePaste() throws Exception {
        Robot robot = new Robot();
        robot.keyPress(java.awt.event.KeyEvent.VK_CONTROL);
        robot.keyPress(java.awt.event.KeyEvent.VK_V);
        robot.keyRelease(java.awt.event.KeyEvent.VK_V);
        robot.keyRelease(java.awt.event.KeyEvent.VK_CONTROL);
    }
    
    /**
     * 清空结果
     */
    private void clearResults() {
        resultTextArea.clear();
        logger.info("清空识别结果");
    }
    
    /**
     * 显示设置对话框
     */
    private void showSettingsDialog() {
        // 创建设置对话框
        Stage settingsStage = new Stage();
        settingsStage.setTitle("设置");
        settingsStage.initOwner(primaryStage);
        settingsStage.initStyle(StageStyle.UTILITY);
        
        VBox settingsPane = new VBox(20);
        settingsPane.setPadding(new Insets(20));
        settingsPane.setStyle("-fx-background-color: #f5f5f5;");
        
        // 热词设置
        Label hotWordLabel = new Label("热词设置");
        hotWordLabel.setFont(Font.font("Microsoft YaHei", FontWeight.BOLD, 16));
        
        Button hotWordButton = new Button("管理热词");
        hotWordButton.setOnAction(e -> showHotWordDialog());
        
        // 音频设置
        Label audioLabel = new Label("音频设置");
        audioLabel.setFont(Font.font("Microsoft YaHei", FontWeight.BOLD, 16));
        
        Label sampleRateLabel = new Label("采样率: 16000 Hz");
        Label channelsLabel = new Label("声道: 单声道");
        
        settingsPane.getChildren().addAll(
            hotWordLabel, hotWordButton,
            audioLabel, sampleRateLabel, channelsLabel
        );
        
        Scene settingsScene = new Scene(settingsPane, 400, 300);
        settingsStage.setScene(settingsScene);
        settingsStage.show();
    }
    
    /**
     * 显示热词对话框
     */
    private void showHotWordDialog() {
        // 实现热词管理对话框
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("热词管理");
        alert.setHeaderText("热词管理功能");
        alert.setContentText("热词管理功能正在开发中...");
        alert.showAndWait();
    }
    
    /**
     * 显示错误对话框
     */
    private void showErrorDialog(String title, String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.showAndWait();
        });
    }
    
    /**
     * 显示退出确认
     */
    private void showExitConfirmation() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("退出确认");
        alert.setHeaderText("确定要退出 CapsWriter 吗？");
        alert.setContentText("退出后将停止所有录音和识别功能。");
        
        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                shutdown();
                Platform.exit();
            }
        });
    }
    
    /**
     * 启动欢迎动画
     */
    private void startWelcomeAnimation() {
        // 淡入动画
        FadeTransition fadeTransition = new FadeTransition(Duration.millis(1000), primaryStage.getScene().getRoot());
        fadeTransition.setFromValue(0.0);
        fadeTransition.setToValue(1.0);
        fadeTransition.play();
        
        // 状态更新动画
        fadeTransition.setOnFinished(e -> {
            statusLabel.setText("已就绪");
            statusLabel.setTextFill(Color.rgb(76, 175, 80));
        });
    }
    
    /**
     * 注册全局快捷键
     */
    private void registerGlobalShortcut() {
        try {
            GlobalScreen.registerNativeHook();
            GlobalScreen.addNativeKeyListener(this);
            logger.info("全局快捷键注册完成，快捷键: {}", Config.Client.SHORTCUT_KEY);
        } catch (NativeHookException e) {
            logger.error("注册全局快捷键失败", e);
        }
    }
    
    /**
     * 处理按键按下事件
     */
    @Override
    public void nativeKeyPressed(NativeKeyEvent e) {
        if (isShortcutKey(e)) {
            long currentTime = System.currentTimeMillis();
            lastKeyPressTime.set(currentTime);
            keyPressed.set(true);
            
            if (Config.Client.HOLD_MODE) {
                // 长按模式：按下开始录音
                Platform.runLater(this::startRecording);
            } else {
                // 单击模式：切换录音状态
                Platform.runLater(this::toggleRecording);
            }
        }
    }
    
    /**
     * 处理按键释放事件
     */
    @Override
    public void nativeKeyReleased(NativeKeyEvent e) {
        if (isShortcutKey(e)) {
            keyPressed.set(false);
            
            if (Config.Client.HOLD_MODE && isRecording.get()) {
                // 长按模式：释放停止录音
                Platform.runLater(this::stopRecording);
            }
        }
    }
    
    /**
     * 检查是否是快捷键
     */
    private boolean isShortcutKey(NativeKeyEvent e) {
        String keyName = NativeKeyEvent.getKeyText(e.getKeyCode()).toUpperCase();
        return keyName.equals(Config.Client.SHORTCUT_KEY.toUpperCase());
    }
    
    /**
     * 关闭客户端
     */
    public void shutdown() {
        logger.info("正在关闭客户端...");
        
        try {
            // 停止录音
            if (isRecording.get()) {
                audioProcessor.stopContinuousRecording();
            }
            
            // 注销全局快捷键
            GlobalScreen.removeNativeKeyListener(this);
            GlobalScreen.unregisterNativeHook();
            
            // 关闭音频处理器
            if (audioProcessor != null) {
                audioProcessor.dispose();
            }
            
            // 关闭语音识别器
            if (speechRecognizer != null) {
                speechRecognizer.destroy();
            }
            
        } catch (Exception e) {
            logger.error("关闭客户端时发生错误", e);
        }
        
        logger.info("客户端已关闭");
    }
    
    @Override
    public void nativeKeyTyped(NativeKeyEvent e) {
        // 不需要处理
    }
    
    public static void main(String[] args) {
        launch(args);
    }
}

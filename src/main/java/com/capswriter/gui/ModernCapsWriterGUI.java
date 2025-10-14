package com.capswriter.gui;

import com.capswriter.text.EnhancedHotWordProcessor;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 现代化精美的 CapsWriter GUI 界面
 */
public class ModernCapsWriterGUI extends Application {
    private static final Logger logger = LoggerFactory.getLogger(ModernCapsWriterGUI.class);
    
    private Stage primaryStage;
    private EnhancedHotWordProcessor hotWordProcessor;
    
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
    
    // 状态变量
    private boolean isRecording = false;
    private boolean isConnected = false;
    
    @Override
    public void start(Stage primaryStage) throws Exception {
        this.primaryStage = primaryStage;
        
        // 初始化组件
        initializeComponents();
        
        // 创建界面
        Scene scene = createModernScene();
        
        // 配置窗口
        configureStage(primaryStage, scene);
        
        // 显示窗口
        primaryStage.show();
        
        // 启动动画
        startWelcomeAnimation();
        
        logger.info("现代化 CapsWriter GUI 启动成功");
    }
    
    /**
     * 初始化组件
     */
    private void initializeComponents() {
        try {
            // 初始化热词处理器（这个不需要模型文件）
            hotWordProcessor = new EnhancedHotWordProcessor();
            
            logger.info("组件初始化完成（延迟加载语音识别组件）");
        } catch (Exception e) {
            logger.error("组件初始化失败", e);
            // 不显示错误对话框，让界面先启动
            logger.warn("部分组件初始化失败，界面仍可正常使用");
        }
    }
    
    /**
     * 创建现代化场景
     */
    private Scene createModernScene() {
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
        
        // 组装界面
        mainContainer.getChildren().addAll(
            titleBar,
            statusArea,
            recordingArea,
            resultArea,
            controlArea
        );
        
        // 创建场景
        Scene scene = new Scene(mainContainer, 800, 600);
        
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
        Label titleLabel = new Label("CapsWriter Offline");
        titleLabel.setFont(Font.font("Microsoft YaHei", FontWeight.BOLD, 18));
        titleLabel.setTextFill(Color.WHITE);
        
        // 版本信息
        Label versionLabel = new Label("v1.0.0");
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
        Label connectionLabel = new Label("🔗 连接状态");
        connectionLabel.setFont(Font.font(14));
        connectionLabel.setTextFill(Color.WHITE);
        
        statusLabel = new Label("未连接");
        statusLabel.setFont(Font.font("Microsoft YaHei", FontWeight.BOLD, 14));
        statusLabel.setTextFill(Color.rgb(255, 193, 7));
        
        // 录音状态
        Label recordingStatusLabel = new Label("🎤 录音状态");
        recordingStatusLabel.setFont(Font.font(14));
        recordingStatusLabel.setTextFill(Color.WHITE);
        
        recordingLabel = new Label("待机");
        recordingLabel.setFont(Font.font("Microsoft YaHei", FontWeight.BOLD, 14));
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
        recordButton.setFont(Font.font("Microsoft YaHei", FontWeight.BOLD, 16));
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
        resultTitle.setFont(Font.font("Microsoft YaHei", FontWeight.BOLD, 16));
        resultTitle.setTextFill(Color.WHITE);
        
        // 文本区域
        resultTextArea = new TextArea();
        resultTextArea.setPrefRowCount(8);
        resultTextArea.setFont(Font.font("Microsoft YaHei", 14));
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
        stage.setTitle("CapsWriter Offline - 现代化语音识别工具");
        stage.setScene(scene);
        stage.setResizable(true);
        stage.setMinWidth(600);
        stage.setMinHeight(500);
        
        // 移除默认的窗口控制按钮（关闭、最小化、最大化）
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
        if (isRecording) {
            stopRecording();
        } else {
            startRecording();
        }
    }
    
    /**
     * 开始录音
     */
    private void startRecording() {
        try {
            isRecording = true;
            recordButton.setText("⏹️ 停止录音");
            recordButton.setStyle(
                "-fx-background-color: linear-gradient(to bottom, #F44336, #d32f2f); " +
                "-fx-text-fill: white; -fx-background-radius: 40; -fx-border-radius: 40; " +
                "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.3), 10, 0, 0, 5);"
            );
            
            recordingLabel.setText("录音中...");
            recordingLabel.setTextFill(Color.rgb(244, 67, 54));
            
            progressBar.setVisible(true);
            progressBar.setProgress(-1); // 不确定进度
            
            logger.info("开始录音");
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
            isRecording = false;
            recordButton.setText("🎤 开始录音");
            recordButton.setStyle(
                "-fx-background-color: linear-gradient(to bottom, #4CAF50, #45a049); " +
                "-fx-text-fill: white; -fx-background-radius: 40; -fx-border-radius: 40; " +
                "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.3), 10, 0, 0, 5);"
            );
            
            recordingLabel.setText("处理中...");
            recordingLabel.setTextFill(Color.rgb(255, 193, 7));
            
            progressBar.setProgress(0.5);
            
            // 模拟识别结果
            Platform.runLater(() -> {
                String result = "这是模拟的识别结果。实际项目中这里会显示真实的语音识别结果。";
                resultTextArea.appendText(result + "\n");
                
                recordingLabel.setText("待机");
                recordingLabel.setTextFill(Color.rgb(76, 175, 80));
                progressBar.setVisible(false);
            });
            
            logger.info("停止录音");
        } catch (Exception e) {
            logger.error("停止录音失败", e);
            showErrorDialog("录音失败", "无法停止录音: " + e.getMessage());
        }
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
            statusLabel.setText("已连接");
            statusLabel.setTextFill(Color.rgb(76, 175, 80));
        });
    }
    
    public static void main(String[] args) {
        launch(args);
    }
}

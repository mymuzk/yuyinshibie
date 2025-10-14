package com.capswriter.gui;

import com.capswriter.client.CapsWriterClient;
import com.capswriter.config.Config;
import com.capswriter.diary.DiaryManager;
import com.capswriter.subtitle.SubtitleGenerator;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * CapsWriter JavaFX 应用程序
 * 提供现代化的图形用户界面
 */
public class CapsWriterApplication extends Application {
    private static final Logger logger = LoggerFactory.getLogger(CapsWriterApplication.class);
    
    private Stage primaryStage;
    private CapsWriterClient client;
    private DiaryManager diaryManager;
    private SubtitleGenerator subtitleGenerator;
    
    // UI 组件
    private Label statusLabel;
    private Label recordingLabel;
    private TextArea resultTextArea;
    private ProgressBar progressBar;
    private Button startServerButton;
    private Button connectButton;
    private Button recordButton;
    private Button stopButton;
    private Button clearButton;
    private Button saveButton;
    private Button openDiaryButton;
    private Button generateSubtitleButton;
    
    @Override
    public void start(Stage primaryStage) throws Exception {
        this.primaryStage = primaryStage;
        
        // 初始化组件
        initializeComponents();
        
        // 创建界面
        Scene scene = createMainScene();
        
        // 设置窗口属性
        primaryStage.setTitle("CapsWriter Offline - 离线语音识别工具");
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(800);
        primaryStage.setMinHeight(600);
        primaryStage.setOnCloseRequest(e -> shutdown());
        
        // 显示窗口
        primaryStage.show();
        
        logger.info("CapsWriter GUI 启动完成");
    }
    
    /**
     * 初始化组件
     */
    private void initializeComponents() {
        try {
            diaryManager = new DiaryManager();
            subtitleGenerator = new SubtitleGenerator();
            logger.info("组件初始化完成");
        } catch (Exception e) {
            logger.error("组件初始化失败", e);
            showError("初始化失败", e.getMessage());
        }
    }
    
    /**
     * 创建主界面
     */
    private Scene createMainScene() {
        // 创建主布局
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #f5f5f5;");
        
        // 顶部工具栏
        root.setTop(createTopToolbar());
        
        // 中央内容区域
        root.setCenter(createCenterContent());
        
        // 底部状态栏
        root.setBottom(createBottomStatusBar());
        
        return new Scene(root, 1000, 700);
    }
    
    /**
     * 创建顶部工具栏
     */
    private HBox createTopToolbar() {
        HBox toolbar = new HBox(10);
        toolbar.setPadding(new Insets(10));
        toolbar.setStyle("-fx-background-color: #ffffff; -fx-border-color: #e0e0e0; -fx-border-width: 0 0 1 0;");
        
        // 服务端控制按钮
        startServerButton = new Button("启动服务端");
        startServerButton.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white;");
        startServerButton.setOnAction(e -> startServer());
        
        connectButton = new Button("连接服务端");
        connectButton.setStyle("-fx-background-color: #2196F3; -fx-text-fill: white;");
        connectButton.setOnAction(e -> connectToServer());
        
        // 录音控制按钮
        recordButton = new Button("开始录音");
        recordButton.setStyle("-fx-background-color: #FF5722; -fx-text-fill: white;");
        recordButton.setOnAction(e -> startRecording());
        
        stopButton = new Button("停止录音");
        stopButton.setStyle("-fx-background-color: #9E9E9E; -fx-text-fill: white;");
        stopButton.setOnAction(e -> stopRecording());
        stopButton.setDisable(true);
        
        // 文本处理按钮
        clearButton = new Button("清空");
        clearButton.setOnAction(e -> clearText());
        
        saveButton = new Button("保存");
        saveButton.setOnAction(e -> saveText());
        
        // 功能按钮
        openDiaryButton = new Button("打开日记");
        openDiaryButton.setOnAction(e -> openDiary());
        
        generateSubtitleButton = new Button("生成字幕");
        generateSubtitleButton.setOnAction(e -> generateSubtitle());
        
        toolbar.getChildren().addAll(
            startServerButton, connectButton,
            new Separator(),
            recordButton, stopButton,
            new Separator(),
            clearButton, saveButton,
            new Separator(),
            openDiaryButton, generateSubtitleButton
        );
        
        return toolbar;
    }
    
    /**
     * 创建中央内容区域
     */
    private VBox createCenterContent() {
        VBox content = new VBox(10);
        content.setPadding(new Insets(10));
        
        // 录音状态显示
        recordingLabel = new Label("准备就绪");
        recordingLabel.setFont(Font.font("Arial", FontWeight.BOLD, 16));
        recordingLabel.setTextFill(Color.GRAY);
        recordingLabel.setAlignment(Pos.CENTER);
        
        // 结果文本区域
        resultTextArea = new TextArea();
        resultTextArea.setPromptText("识别结果将显示在这里...");
        resultTextArea.setWrapText(true);
        resultTextArea.setFont(Font.font("Arial", 14));
        resultTextArea.setStyle("-fx-background-color: #ffffff; -fx-border-color: #e0e0e0;");
        
        // 设置拖放支持
        setupDragAndDrop(resultTextArea);
        
        // 进度条
        progressBar = new ProgressBar();
        progressBar.setVisible(false);
        
        VBox.setVgrow(resultTextArea, Priority.ALWAYS);
        content.getChildren().addAll(recordingLabel, resultTextArea, progressBar);
        
        return content;
    }
    
    /**
     * 创建底部状态栏
     */
    private HBox createBottomStatusBar() {
        HBox statusBar = new HBox(10);
        statusBar.setPadding(new Insets(5, 10, 5, 10));
        statusBar.setStyle("-fx-background-color: #f0f0f0; -fx-border-color: #e0e0e0; -fx-border-width: 1 0 0 0;");
        
        statusLabel = new Label("未连接");
        statusLabel.setFont(Font.font("Arial", 12));
        
        HBox.setHgrow(statusLabel, Priority.ALWAYS);
        statusBar.getChildren().add(statusLabel);
        
        return statusBar;
    }
    
    /**
     * 设置拖放支持
     */
    private void setupDragAndDrop(TextArea textArea) {
        textArea.setOnDragOver(event -> {
            if (event.getDragboard().hasFiles()) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        
        textArea.setOnDragDropped(event -> {
            Dragboard db = event.getDragboard();
            boolean success = false;
            
            if (db.hasFiles()) {
                List<File> files = db.getFiles();
                if (!files.isEmpty()) {
                    handleFileDrop(files.get(0).toPath());
                    success = true;
                }
            }
            
            event.setDropCompleted(success);
            event.consume();
        });
    }
    
    /**
     * 处理文件拖放
     */
    private void handleFileDrop(Path filePath) {
        String fileName = filePath.getFileName().toString().toLowerCase();
        
        if (fileName.endsWith(".txt") || fileName.endsWith(".json") || fileName.endsWith(".srt")) {
            // 字幕文件处理
            generateSubtitleFromFile(filePath);
        } else if (fileName.endsWith(".mp3") || fileName.endsWith(".wav") || fileName.endsWith(".m4a")) {
            // 音频文件处理
            transcribeAudioFile(filePath);
        } else {
            showInfo("不支持的文件类型", "请拖放音频文件或字幕文件");
        }
    }
    
    /**
     * 启动服务端
     */
    private void startServer() {
        CompletableFuture.runAsync(() -> {
            try {
                Platform.runLater(() -> {
                    startServerButton.setDisable(true);
                    statusLabel.setText("正在启动服务端...");
                });
                
                // 这里应该启动服务端进程
                // 为了简化，我们只是模拟
                Thread.sleep(2000);
                
                Platform.runLater(() -> {
                    startServerButton.setText("服务端已启动");
                    statusLabel.setText("服务端运行中");
                });
                
            } catch (Exception e) {
                Platform.runLater(() -> {
                    startServerButton.setDisable(false);
                    statusLabel.setText("服务端启动失败");
                    showError("服务端启动失败", e.getMessage());
                });
            }
        });
    }
    
    /**
     * 连接到服务端
     */
    private void connectToServer() {
        CompletableFuture.runAsync(() -> {
            try {
                Platform.runLater(() -> {
                    connectButton.setDisable(true);
                    statusLabel.setText("正在连接服务端...");
                });
                
                // 创建客户端连接
                client = new CapsWriterClient();
                
                Platform.runLater(() -> {
                    connectButton.setText("已连接");
                    statusLabel.setText("已连接到服务端");
                    recordButton.setDisable(false);
                });
                
            } catch (Exception e) {
                Platform.runLater(() -> {
                    connectButton.setDisable(false);
                    statusLabel.setText("连接失败");
                    showError("连接失败", e.getMessage());
                });
            }
        });
    }
    
    /**
     * 开始录音
     */
    private void startRecording() {
        Platform.runLater(() -> {
            recordingLabel.setText("正在录音...");
            recordingLabel.setTextFill(Color.RED);
            recordButton.setDisable(true);
            stopButton.setDisable(false);
        });
        
        // 这里应该调用客户端的录音功能
        // 为了演示，我们模拟录音过程
        CompletableFuture.runAsync(() -> {
            try {
                Thread.sleep(3000); // 模拟录音时间
                
                Platform.runLater(() -> {
                    recordingLabel.setText("录音完成");
                    recordingLabel.setTextFill(Color.GREEN);
                    resultTextArea.appendText("这是模拟的识别结果。\n");
                });
                
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }
    
    /**
     * 停止录音
     */
    private void stopRecording() {
        Platform.runLater(() -> {
            recordingLabel.setText("准备就绪");
            recordingLabel.setTextFill(Color.GRAY);
            recordButton.setDisable(false);
            stopButton.setDisable(true);
        });
    }
    
    /**
     * 清空文本
     */
    private void clearText() {
        resultTextArea.clear();
    }
    
    /**
     * 保存文本
     */
    private void saveText() {
        String text = resultTextArea.getText();
        if (text.isEmpty()) {
            showInfo("提示", "没有内容可保存");
            return;
        }
        
        try {
            diaryManager.recordResult(text, null);
            showInfo("保存成功", "文本已保存到日记");
        } catch (Exception e) {
            showError("保存失败", e.getMessage());
        }
    }
    
    /**
     * 打开日记
     */
    private void openDiary() {
        try {
            // 打开日记目录
            java.awt.Desktop.getDesktop().open(Config.Paths.DIARY_DIR.toFile());
        } catch (Exception e) {
            showError("打开日记失败", e.getMessage());
        }
    }
    
    /**
     * 生成字幕
     */
    private void generateSubtitle() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("选择音频文件");
        fileChooser.getExtensionFilters().addAll(
            new FileChooser.ExtensionFilter("音频文件", "*.mp3", "*.wav", "*.m4a"),
            new FileChooser.ExtensionFilter("所有文件", "*.*")
        );
        
        File selectedFile = fileChooser.showOpenDialog(primaryStage);
        if (selectedFile != null) {
            generateSubtitleFromFile(selectedFile.toPath());
        }
    }
    
    /**
     * 从文件生成字幕
     */
    private void generateSubtitleFromFile(Path filePath) {
        CompletableFuture.runAsync(() -> {
            try {
                Platform.runLater(() -> {
                    progressBar.setVisible(true);
                    progressBar.setProgress(-1); // 不确定进度
                });
                
                // 这里应该调用字幕生成功能
                // 为了演示，我们模拟处理过程
                Thread.sleep(2000);
                
                Platform.runLater(() -> {
                    progressBar.setVisible(false);
                    showInfo("字幕生成完成", "字幕文件已生成");
                });
                
            } catch (Exception e) {
                Platform.runLater(() -> {
                    progressBar.setVisible(false);
                    showError("字幕生成失败", e.getMessage());
                });
            }
        });
    }
    
    /**
     * 转录音频文件
     */
    private void transcribeAudioFile(Path filePath) {
        CompletableFuture.runAsync(() -> {
            try {
                Platform.runLater(() -> {
                    progressBar.setVisible(true);
                    progressBar.setProgress(-1);
                    statusLabel.setText("正在转录音频文件...");
                });
                
                // 这里应该调用音频转录功能
                // 为了演示，我们模拟处理过程
                Thread.sleep(5000);
                
                Platform.runLater(() -> {
                    progressBar.setVisible(false);
                    statusLabel.setText("转录完成");
                    resultTextArea.appendText("音频文件转录完成。\n");
                    showInfo("转录完成", "音频文件已转录为文本");
                });
                
            } catch (Exception e) {
                Platform.runLater(() -> {
                    progressBar.setVisible(false);
                    statusLabel.setText("转录失败");
                    showError("转录失败", e.getMessage());
                });
            }
        });
    }
    
    /**
     * 显示信息对话框
     */
    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
    
    /**
     * 显示错误对话框
     */
    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
    
    /**
     * 关闭应用程序
     */
    private void shutdown() {
        try {
            if (client != null) {
                client.shutdown();
            }
        } catch (Exception e) {
            logger.error("关闭客户端失败", e);
        }
        
        Platform.exit();
    }
    
    public static void main(String[] args) {
        launch(args);
    }
}

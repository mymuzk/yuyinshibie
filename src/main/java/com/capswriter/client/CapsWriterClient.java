package com.capswriter.client;

import com.capswriter.audio.AudioProcessor;
import com.capswriter.config.Config;
import com.capswriter.diary.DiaryManager;
import com.github.kwhat.jnativehook.GlobalScreen;
import com.github.kwhat.jnativehook.NativeHookException;
import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.LineUnavailableException;
import java.awt.*;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * CapsWriter 客户端
 * 负责音频采集、快捷键处理、结果输出等功能
 */
public class CapsWriterClient implements NativeKeyListener {
    private static final Logger logger = LoggerFactory.getLogger(CapsWriterClient.class);
    
    private WebSocketClient webSocketClient;
    private AudioProcessor audioProcessor;
    private DiaryManager diaryManager;
    private final AtomicBoolean isRecording = new AtomicBoolean(false);
    private final AtomicBoolean isConnected = new AtomicBoolean(false);
    private final AtomicLong lastKeyPressTime = new AtomicLong(0);
    private final AtomicBoolean keyPressed = new AtomicBoolean(false);
    
    private String serverHost;
    private int serverPort;
    private String originalClipboardContent;
    
    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : Config.Client.DEFAULT_HOST;
        int port = args.length > 1 ? Integer.parseInt(args[1]) : Config.Client.DEFAULT_PORT;
        
        try {
            CapsWriterClient client = new CapsWriterClient();
            client.start(host, port);
        } catch (Exception e) {
            logger.error("客户端启动失败", e);
            System.exit(1);
        }
    }
    
    /**
     * 启动客户端
     */
    public void start(String host, int port) throws Exception {
        this.serverHost = host;
        this.serverPort = port;
        
        logger.info("启动 CapsWriter 客户端，连接到 {}:{}", host, port);
        
        // 初始化组件
        initializeComponents();
        
        // 连接到服务端
        connectToServer();
        
        // 注册全局快捷键
        registerGlobalShortcut();
        
        // 等待关闭信号
        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown));
        
        // 保持运行
        while (true) {
            Thread.sleep(1000);
        }
    }
    
    /**
     * 初始化组件
     */
    private void initializeComponents() throws Exception {
        logger.info("初始化客户端组件...");
        
        // 初始化音频处理器
        audioProcessor = new AudioProcessor();
        logger.info("音频处理器初始化完成");
        
        // 初始化日记管理器
        diaryManager = new DiaryManager();
        logger.info("日记管理器初始化完成");
        
        logger.info("所有组件初始化完成");
    }
    
    /**
     * 连接到服务端
     */
    private void connectToServer() throws Exception {
        String serverUrl = String.format("ws://%s:%d", serverHost, serverPort);
        
        webSocketClient = new WebSocketClient(URI.create(serverUrl)) {
            @Override
            public void onOpen(ServerHandshake handshake) {
                logger.info("已连接到服务端: {}", serverUrl);
                isConnected.set(true);
            }
            
            @Override
            public void onMessage(String message) {
                handleServerMessage(message);
            }
            
            @Override
            public void onClose(int code, String reason, boolean remote) {
                logger.info("与服务端断开连接: {}", reason);
                isConnected.set(false);
            }
            
            @Override
            public void onError(Exception ex) {
                logger.error("WebSocket 连接错误", ex);
                isConnected.set(false);
            }
        };
        
        webSocketClient.connect();
        
        // 等待连接建立
        int retryCount = 0;
        while (!isConnected.get() && retryCount < 30) {
            Thread.sleep(1000);
            retryCount++;
        }
        
        if (!isConnected.get()) {
            throw new Exception("无法连接到服务端: " + serverUrl);
        }
    }
    
    /**
     * 注册全局快捷键
     */
    private void registerGlobalShortcut() throws NativeHookException {
        GlobalScreen.registerNativeHook();
        GlobalScreen.addNativeKeyListener(this);
        logger.info("全局快捷键注册完成，快捷键: {}", Config.Client.SHORTCUT_KEY);
    }
    
    /**
     * 处理服务端消息
     */
    private void handleServerMessage(String message) {
        logger.debug("收到服务端消息: {}", message);
        
        if (message.startsWith("RESULT:")) {
            // 处理识别结果
            String[] parts = message.split(":", 3);
            if (parts.length >= 3) {
                String text = parts[1];
                double confidence = Double.parseDouble(parts[2]);
                handleRecognitionResult(text, confidence);
            }
        } else if (message.startsWith("ERROR:")) {
            // 处理错误信息
            String error = message.substring("ERROR:".length());
            logger.error("服务端错误: {}", error);
        } else if (message.startsWith("STATUS:")) {
            // 处理状态信息
            logger.info("服务端状态: {}", message);
        }
    }
    
    /**
     * 处理识别结果
     */
    private void handleRecognitionResult(String text, double confidence) {
        logger.info("识别结果: {} (置信度: {:.3f})", text, confidence);
        
        try {
            // 输出结果
            if (Config.Client.PASTE) {
                outputResult(text);
            }
            
            // 记录到日记
            if (Config.Client.HOT_KWD) {
                diaryManager.recordResult(text, null);
            }
            
        } catch (Exception e) {
            logger.error("处理识别结果失败", e);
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
     * 开始录音
     */
    private void startRecording() {
        if (isRecording.get()) {
            return;
        }
        
        try {
            audioProcessor.startRecording();
            isRecording.set(true);
            logger.info("开始录音");
        } catch (LineUnavailableException e) {
            logger.error("启动录音失败", e);
        }
    }
    
    /**
     * 停止录音
     */
    private void stopRecording() {
        if (!isRecording.get()) {
            return;
        }
        
        try {
            // 读取录音数据
            byte[] audioData = audioProcessor.readAudioData(Config.Client.MIC_SEG_DURATION * 1000);
            
            // 停止录音
            audioProcessor.stopRecording();
            isRecording.set(false);
            
            // 发送音频数据到服务端
            if (isConnected.get() && audioData.length > 0) {
                ByteBuffer buffer = ByteBuffer.wrap(audioData);
                webSocketClient.send(buffer);
                logger.info("发送音频数据，大小: {} bytes", audioData.length);
            }
            
        } catch (Exception e) {
            logger.error("停止录音失败", e);
            audioProcessor.stopRecording();
            isRecording.set(false);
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
                startRecording();
            } else {
                // 单击模式：切换录音状态
                if (isRecording.get()) {
                    stopRecording();
                } else {
                    startRecording();
                }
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
                stopRecording();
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
                audioProcessor.stopRecording();
            }
            
            // 关闭 WebSocket 连接
            if (webSocketClient != null) {
                webSocketClient.close();
            }
            
            // 注销全局快捷键
            GlobalScreen.removeNativeKeyListener(this);
            GlobalScreen.unregisterNativeHook();
            
            // 关闭音频处理器
            if (audioProcessor != null) {
                audioProcessor.dispose();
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
}

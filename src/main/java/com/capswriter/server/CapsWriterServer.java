package com.capswriter.server;

import com.capswriter.config.Config;
import com.capswriter.recognition.SherpaOnnxRecognizer;
import com.capswriter.text.HotWordProcessor;
import com.capswriter.text.TextFormatter;
import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * CapsWriter 服务端
 * 负责语音识别、热词处理、文本格式化等功能
 */
public class CapsWriterServer {
    private static final Logger logger = LoggerFactory.getLogger(CapsWriterServer.class);
    
    private WebSocketServer webSocketServer;
    private SherpaOnnxRecognizer speechRecognizer;
    private HotWordProcessor hotWordProcessor;
    private TextFormatter textFormatter;
    private final BlockingQueue<RecognitionTask> taskQueue = new LinkedBlockingQueue<>();
    private final AtomicBoolean isRunning = new AtomicBoolean(false);
    
    public static void main(String[] args) {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Config.Server.DEFAULT_PORT;
        
        try {
            CapsWriterServer server = new CapsWriterServer();
            server.start(port);
        } catch (Exception e) {
            logger.error("服务端启动失败", e);
            System.exit(1);
        }
    }
    
    /**
     * 启动服务端
     */
    public void start(int port) throws Exception {
        logger.info("启动 CapsWriter 服务端，端口: {}", port);
        
        // 初始化组件
        initializeComponents();
        
        // 创建 WebSocket 服务器
        webSocketServer = new WebSocketServer(new InetSocketAddress(Config.Server.DEFAULT_HOST, port)) {
            @Override
            public void onOpen(WebSocket conn, ClientHandshake handshake) {
                logger.info("客户端连接: {}", conn.getRemoteSocketAddress());
            }
            
            @Override
            public void onClose(WebSocket conn, int code, String reason, boolean remote) {
                logger.info("客户端断开连接: {}", conn.getRemoteSocketAddress());
            }
            
            @Override
            public void onMessage(WebSocket conn, String message) {
                handleTextMessage(conn, message);
            }
            
            @Override
            public void onMessage(WebSocket conn, ByteBuffer message) {
                handleBinaryMessage(conn, message);
            }
            
            @Override
            public void onError(WebSocket conn, Exception ex) {
                logger.error("WebSocket 错误", ex);
            }
            
            @Override
            public void onStart() {
                logger.info("WebSocket 服务器启动成功，监听端口: {}", port);
            }
        };
        
        // 启动服务器
        webSocketServer.start();
        isRunning.set(true);
        
        // 启动识别处理线程
        startRecognitionThread();
        
        // 等待关闭信号
        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown));
        
        // 保持运行
        while (isRunning.get()) {
            Thread.sleep(1000);
        }
    }
    
    /**
     * 初始化组件
     */
    private void initializeComponents() throws Exception {
        logger.info("初始化服务端组件...");
        
        // 检查模型文件
        checkModelFiles();
        
        // 初始化语音识别器
            speechRecognizer = new SherpaOnnxRecognizer();
        logger.info("语音识别器初始化完成");
        
        // 初始化热词处理器
        hotWordProcessor = new HotWordProcessor();
        loadHotWords();
        logger.info("热词处理器初始化完成");
        
        // 初始化文本格式化器
        textFormatter = new TextFormatter();
        logger.info("文本格式化器初始化完成");
        
        logger.info("所有组件初始化完成");
    }
    
    /**
     * 检查模型文件
     */
    private void checkModelFiles() throws IOException {
        Path modelPath = Config.ModelPaths.PARAFORMER_PATH;
        Path tokensPath = Config.ModelPaths.TOKENS_PATH;
        
        if (!Files.exists(modelPath)) {
            throw new IOException("模型文件不存在: " + modelPath);
        }
        
        if (!Files.exists(tokensPath)) {
            throw new IOException("词汇表文件不存在: " + tokensPath);
        }
        
        logger.info("模型文件检查通过");
    }
    
    /**
     * 加载热词
     */
    private void loadHotWords() {
        try {
            // 加载中文热词
            if (Config.Client.HOT_ZH) {
                hotWordProcessor.loadChineseHotWords(Config.Paths.HOT_ZH_FILE);
            }
            
            // 加载英文热词
            if (Config.Client.HOT_EN) {
                hotWordProcessor.loadEnglishHotWords(Config.Paths.HOT_EN_FILE);
            }
            
            // 加载热词规则
            if (Config.Client.HOT_RULE) {
                hotWordProcessor.loadHotWordRules(Config.Paths.HOT_RULE_FILE);
            }
            
        } catch (IOException e) {
            logger.warn("加载热词失败", e);
        }
    }
    
    /**
     * 处理文本消息
     */
    private void handleTextMessage(WebSocket conn, String message) {
        logger.debug("收到文本消息: {}", message);
        
        // 处理不同类型的文本消息
        if (message.startsWith("RECOGNIZE:")) {
            // 直接文本识别请求
            String text = message.substring("RECOGNIZE:".length());
            processTextRecognition(conn, text);
        } else if (message.equals("STATUS")) {
            // 状态查询
            sendStatus(conn);
        }
    }
    
    /**
     * 处理二进制消息（音频数据）
     */
    private void handleBinaryMessage(WebSocket conn, ByteBuffer message) {
        logger.debug("收到音频数据，大小: {} bytes", message.remaining());
        
        // 将音频数据添加到任务队列
        byte[] audioData = new byte[message.remaining()];
        message.get(audioData);
        
        RecognitionTask task = new RecognitionTask(conn, audioData);
        taskQueue.offer(task);
    }
    
    /**
     * 启动识别处理线程
     */
    private void startRecognitionThread() {
        Thread recognitionThread = new Thread(() -> {
            while (isRunning.get()) {
                try {
                    RecognitionTask task = taskQueue.take();
                    processRecognitionTask(task);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    logger.error("处理识别任务失败", e);
                }
            }
        }, "RecognitionThread");
        
        recognitionThread.setDaemon(true);
        recognitionThread.start();
        
        logger.info("识别处理线程启动");
    }
    
    /**
     * 处理识别任务
     */
    private void processRecognitionTask(RecognitionTask task) {
        try {
            logger.debug("开始处理识别任务");
            
            // 语音识别
            SherpaOnnxRecognizer.RecognitionResult result = speechRecognizer.recognize(task.audioData);
            
            // 文本格式化
            String formattedText = textFormatter.formatText(
                result.getText(),
                Config.Server.FORMAT_NUM,
                Config.Server.FORMAT_SPELL,
                Config.Server.FORMAT_PUNC
            );
            
            // 热词替换
            String finalText = hotWordProcessor.processText(formattedText);
            
            // 发送结果
            sendRecognitionResult(task.connection, finalText, result.getConfidence());
            
            logger.debug("识别任务处理完成: {}", finalText);
            
        } catch (Exception e) {
            logger.error("处理识别任务失败", e);
            sendError(task.connection, "识别失败: " + e.getMessage());
        }
    }
    
    /**
     * 处理文本识别
     */
    private void processTextRecognition(WebSocket conn, String text) {
        try {
            // 文本格式化
            String formattedText = textFormatter.formatText(
                text,
                Config.Server.FORMAT_NUM,
                Config.Server.FORMAT_SPELL,
                Config.Server.FORMAT_PUNC
            );
            
            // 热词替换
            String finalText = hotWordProcessor.processText(formattedText);
            
            // 发送结果
            sendRecognitionResult(conn, finalText, 1.0);
            
        } catch (Exception e) {
            logger.error("处理文本识别失败", e);
            sendError(conn, "文本处理失败: " + e.getMessage());
        }
    }
    
    /**
     * 发送识别结果
     */
    private void sendRecognitionResult(WebSocket conn, String text, double confidence) {
        String result = String.format("RESULT:%s:%.3f", text, confidence);
        conn.send(result);
        logger.debug("发送识别结果: {}", text);
    }
    
    /**
     * 发送错误信息
     */
    private void sendError(WebSocket conn, String error) {
        String result = "ERROR:" + error;
        conn.send(result);
        logger.debug("发送错误信息: {}", error);
    }
    
    /**
     * 发送状态信息
     */
    private void sendStatus(WebSocket conn) {
        try {
            String status = String.format("STATUS:READY:MODEL_LOADED:QUEUE_SIZE:%d", 
                                        taskQueue.size());
            conn.send(status);
        } catch (Exception e) {
            logger.error("发送状态信息失败", e);
        }
    }
    
    /**
     * 关闭服务端
     */
    public void shutdown() {
        logger.info("正在关闭服务端...");
        
        isRunning.set(false);
        
        try {
            if (webSocketServer != null) {
                webSocketServer.stop();
            }
            
            if (speechRecognizer != null) {
                speechRecognizer.destroy();
            }
            
        } catch (Exception e) {
            logger.error("关闭服务端时发生错误", e);
        }
        
        logger.info("服务端已关闭");
    }
    
    /**
     * 识别任务类
     */
    private static class RecognitionTask {
        final WebSocket connection;
        final byte[] audioData;
        final long timestamp;
        
        RecognitionTask(WebSocket connection, byte[] audioData) {
            this.connection = connection;
            this.audioData = audioData;
            this.timestamp = System.currentTimeMillis();
        }
    }
}

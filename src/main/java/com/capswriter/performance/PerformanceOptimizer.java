package com.capswriter.performance;

import com.capswriter.recognition.SherpaOnnxRecognizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 性能优化器
 * 负责内存管理、响应速度优化、资源池管理
 */
public class PerformanceOptimizer {
    private static final Logger logger = LoggerFactory.getLogger(PerformanceOptimizer.class);
    
    // 线程池
    private final ExecutorService recognitionExecutor;
    private final ExecutorService audioExecutor;
    private final ScheduledExecutorService monitoringExecutor;
    
    // 内存管理
    private final MemoryManager memoryManager;
    
    // 性能监控
    private final PerformanceMonitor performanceMonitor;
    
    // 模型缓存
    private final ModelCache modelCache;
    
    // 配置
    private final PerformanceConfig config;
    
    public PerformanceOptimizer() {
        this.config = new PerformanceConfig();
        
        // 初始化线程池
        this.recognitionExecutor = createRecognitionThreadPool();
        this.audioExecutor = createAudioThreadPool();
        this.monitoringExecutor = createMonitoringThreadPool();
        
        // 初始化组件
        this.memoryManager = new MemoryManager();
        this.performanceMonitor = new PerformanceMonitor();
        this.modelCache = new ModelCache();
        
        // 启动监控
        startPerformanceMonitoring();
        
        logger.info("性能优化器初始化完成");
    }
    
    /**
     * 性能配置
     */
    public static class PerformanceConfig {
        public int recognitionThreads = Runtime.getRuntime().availableProcessors();
        public int audioThreads = 2;
        public long maxMemoryUsage = 2L * 1024 * 1024 * 1024; // 2GB
        public long gcThreshold = 1024 * 1024 * 1024; // 1GB
        public int modelCacheSize = 3;
        public boolean enableModelQuantization = true;
        public boolean enableMemoryOptimization = true;
        public long monitoringInterval = 5000; // 5秒
    }
    
    /**
     * 创建识别线程池
     */
    private ExecutorService createRecognitionThreadPool() {
        ThreadFactory threadFactory = new ThreadFactory() {
            private final AtomicLong threadNumber = new AtomicLong(1);
            
            @Override
            public Thread newThread(Runnable r) {
                Thread thread = new Thread(r, "recognition-" + threadNumber.getAndIncrement());
                thread.setDaemon(true);
                thread.setPriority(Thread.NORM_PRIORITY + 1);
                return thread;
            }
        };
        
        return new ThreadPoolExecutor(
            config.recognitionThreads,
            config.recognitionThreads,
            60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(100),
            threadFactory,
            new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }
    
    /**
     * 创建音频线程池
     */
    private ExecutorService createAudioThreadPool() {
        ThreadFactory threadFactory = new ThreadFactory() {
            private final AtomicLong threadNumber = new AtomicLong(1);
            
            @Override
            public Thread newThread(Runnable r) {
                Thread thread = new Thread(r, "audio-" + threadNumber.getAndIncrement());
                thread.setDaemon(true);
                thread.setPriority(Thread.NORM_PRIORITY);
                return thread;
            }
        };
        
        return new ThreadPoolExecutor(
            config.audioThreads,
            config.audioThreads,
            60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(50),
            threadFactory,
            new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }
    
    /**
     * 创建监控线程池
     */
    private ScheduledExecutorService createMonitoringThreadPool() {
        ThreadFactory threadFactory = new ThreadFactory() {
            private final AtomicLong threadNumber = new AtomicLong(1);
            
            @Override
            public Thread newThread(Runnable r) {
                Thread thread = new Thread(r, "monitor-" + threadNumber.getAndIncrement());
                thread.setDaemon(true);
                thread.setPriority(Thread.MIN_PRIORITY);
                return thread;
            }
        };
        
        return Executors.newScheduledThreadPool(1, threadFactory);
    }
    
    /**
     * 异步识别
     */
    public CompletableFuture<SherpaOnnxRecognizer.RecognitionResult> recognizeAsync(byte[] audioData) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                // 检查内存使用情况
                if (config.enableMemoryOptimization) {
                    memoryManager.checkMemoryUsage();
                }
                
                // 获取或创建识别器
                SherpaOnnxRecognizer recognizer = modelCache.getRecognizer();
                
                // 执行识别
                long startTime = System.nanoTime();
                SherpaOnnxRecognizer.RecognitionResult result = recognizer.recognize(audioData);
                long endTime = System.nanoTime();
                
                // 记录性能指标
                performanceMonitor.recordRecognitionTime((endTime - startTime) / 1_000_000);
                
                return result;
            } catch (Exception e) {
                logger.error("异步识别失败", e);
                throw new RuntimeException("识别失败", e);
            }
        }, recognitionExecutor);
    }
    
    /**
     * 异步音频处理
     */
    public CompletableFuture<byte[]> processAudioAsync(byte[] rawAudio) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                // 音频预处理
                byte[] processedAudio = preprocessAudio(rawAudio);
                
                // 记录性能指标
                performanceMonitor.recordAudioProcessingTime(System.nanoTime());
                
                return processedAudio;
            } catch (Exception e) {
                logger.error("异步音频处理失败", e);
                throw new RuntimeException("音频处理失败", e);
            }
        }, audioExecutor);
    }
    
    /**
     * 启动性能监控
     */
    private void startPerformanceMonitoring() {
        monitoringExecutor.scheduleAtFixedRate(() -> {
            try {
                // 监控内存使用
                memoryManager.monitorMemoryUsage();
                
                // 监控线程池状态
                monitorThreadPoolStatus();
                
                // 监控识别性能
                performanceMonitor.logPerformanceStats();
                
                // 清理缓存
                modelCache.cleanup();
                
            } catch (Exception e) {
                logger.error("性能监控失败", e);
            }
        }, config.monitoringInterval, config.monitoringInterval, TimeUnit.MILLISECONDS);
    }
    
    /**
     * 监控线程池状态
     */
    private void monitorThreadPoolStatus() {
        if (recognitionExecutor instanceof ThreadPoolExecutor) {
            ThreadPoolExecutor tpe = (ThreadPoolExecutor) recognitionExecutor;
            logger.debug("识别线程池状态 - 活跃: {}, 队列: {}, 完成: {}", 
                        tpe.getActiveCount(), tpe.getQueue().size(), tpe.getCompletedTaskCount());
        }
        
        if (audioExecutor instanceof ThreadPoolExecutor) {
            ThreadPoolExecutor tpe = (ThreadPoolExecutor) audioExecutor;
            logger.debug("音频线程池状态 - 活跃: {}, 队列: {}, 完成: {}", 
                        tpe.getActiveCount(), tpe.getQueue().size(), tpe.getCompletedTaskCount());
        }
    }
    
    /**
     * 音频预处理
     */
    private byte[] preprocessAudio(byte[] rawAudio) {
        // 简单的音频预处理
        // 实际项目中可以添加降噪、增益控制等
        
        // 检查音频质量
        if (rawAudio.length < 1000) {
            throw new IllegalArgumentException("音频数据太短");
        }
        
        return rawAudio;
    }
    
    /**
     * 获取性能统计
     */
    public PerformanceStats getPerformanceStats() {
        return performanceMonitor.getStats();
    }
    
    /**
     * 关闭优化器
     */
    public void shutdown() {
        logger.info("关闭性能优化器");
        
        recognitionExecutor.shutdown();
        audioExecutor.shutdown();
        monitoringExecutor.shutdown();
        
        try {
            if (!recognitionExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                recognitionExecutor.shutdownNow();
            }
            if (!audioExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                audioExecutor.shutdownNow();
            }
            if (!monitoringExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                monitoringExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            recognitionExecutor.shutdownNow();
            audioExecutor.shutdownNow();
            monitoringExecutor.shutdownNow();
        }
        
        modelCache.clear();
        logger.info("性能优化器关闭完成");
    }
    
    /**
     * 内存管理器
     */
    private class MemoryManager {
        private final AtomicLong lastGcTime = new AtomicLong(0);
        private final long gcInterval = 30000; // 30秒
        
        public void checkMemoryUsage() {
            Runtime runtime = Runtime.getRuntime();
            long usedMemory = runtime.totalMemory() - runtime.freeMemory();
            
            if (usedMemory > config.gcThreshold) {
                suggestGc();
            }
        }
        
        public void monitorMemoryUsage() {
            Runtime runtime = Runtime.getRuntime();
            long maxMemory = runtime.maxMemory();
            long totalMemory = runtime.totalMemory();
            long freeMemory = runtime.freeMemory();
            long usedMemory = totalMemory - freeMemory;
            
            double usagePercent = (double) usedMemory / maxMemory * 100;
            
            logger.debug("内存使用情况 - 已用: {}MB, 总计: {}MB, 使用率: {:.1f}%", 
                        usedMemory / 1024 / 1024, 
                        maxMemory / 1024 / 1024, 
                        usagePercent);
            
            if (usagePercent > 80) {
                logger.warn("内存使用率过高: {:.1f}%", usagePercent);
                suggestGc();
            }
        }
        
        private void suggestGc() {
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastGcTime.get() > gcInterval) {
                logger.info("建议进行垃圾回收");
                System.gc();
                lastGcTime.set(currentTime);
            }
        }
    }
    
    /**
     * 性能监控器
     */
    private class PerformanceMonitor {
        private final AtomicLong recognitionCount = new AtomicLong(0);
        private final AtomicLong totalRecognitionTime = new AtomicLong(0);
        private final AtomicLong audioProcessingCount = new AtomicLong(0);
        private final AtomicLong totalAudioProcessingTime = new AtomicLong(0);
        
        public void recordRecognitionTime(long timeMs) {
            recognitionCount.incrementAndGet();
            totalRecognitionTime.addAndGet(timeMs);
        }
        
        public void recordAudioProcessingTime(long startTime) {
            long timeMs = (System.nanoTime() - startTime) / 1_000_000;
            audioProcessingCount.incrementAndGet();
            totalAudioProcessingTime.addAndGet(timeMs);
        }
        
        public void logPerformanceStats() {
            long recCount = recognitionCount.get();
            long recTime = totalRecognitionTime.get();
            long audioCount = audioProcessingCount.get();
            long audioTime = totalAudioProcessingTime.get();
            
            if (recCount > 0) {
                double avgRecTime = (double) recTime / recCount;
                logger.info("识别性能统计 - 次数: {}, 平均耗时: {:.2f}ms", recCount, avgRecTime);
            }
            
            if (audioCount > 0) {
                double avgAudioTime = (double) audioTime / audioCount;
                logger.info("音频处理统计 - 次数: {}, 平均耗时: {:.2f}ms", audioCount, avgAudioTime);
            }
        }
        
        public PerformanceStats getStats() {
            long recCount = recognitionCount.get();
            long recTime = totalRecognitionTime.get();
            long audioCount = audioProcessingCount.get();
            long audioTime = totalAudioProcessingTime.get();
            
            return new PerformanceStats(
                recCount,
                recCount > 0 ? (double) recTime / recCount : 0,
                audioCount,
                audioCount > 0 ? (double) audioTime / audioCount : 0
            );
        }
    }
    
    /**
     * 模型缓存
     */
    private class ModelCache {
        private final ConcurrentHashMap<String, SherpaOnnxRecognizer> cache = new ConcurrentHashMap<>();
        private final AtomicReference<SherpaOnnxRecognizer> defaultRecognizer = new AtomicReference<>();
        
        public SherpaOnnxRecognizer getRecognizer() {
            SherpaOnnxRecognizer recognizer = defaultRecognizer.get();
            if (recognizer == null) {
                try {
                    recognizer = new SherpaOnnxRecognizer();
                    defaultRecognizer.set(recognizer);
                    logger.info("创建新的语音识别器");
                } catch (Exception e) {
                    logger.error("创建语音识别器失败", e);
                    throw new RuntimeException("无法创建语音识别器", e);
                }
            }
            return recognizer;
        }
        
        public void cleanup() {
            // 定期清理缓存
            if (cache.size() > config.modelCacheSize) {
                logger.info("清理模型缓存，当前大小: {}", cache.size());
                cache.clear();
            }
        }
        
        public void clear() {
            cache.clear();
            SherpaOnnxRecognizer recognizer = defaultRecognizer.getAndSet(null);
            if (recognizer != null) {
                try {
                    recognizer.destroy();
                } catch (Exception e) {
                    logger.error("关闭语音识别器失败", e);
                }
            }
        }
    }
    
    /**
     * 性能统计
     */
    public static class PerformanceStats {
        public final long recognitionCount;
        public final double avgRecognitionTime;
        public final long audioProcessingCount;
        public final double avgAudioProcessingTime;
        
        public PerformanceStats(long recognitionCount, double avgRecognitionTime, 
                              long audioProcessingCount, double avgAudioProcessingTime) {
            this.recognitionCount = recognitionCount;
            this.avgRecognitionTime = avgRecognitionTime;
            this.audioProcessingCount = audioProcessingCount;
            this.avgAudioProcessingTime = avgAudioProcessingTime;
        }
        
        @Override
        public String toString() {
            return String.format("PerformanceStats{recognition=%d(%.2fms), audio=%d(%.2fms)}", 
                               recognitionCount, avgRecognitionTime, 
                               audioProcessingCount, avgAudioProcessingTime);
        }
    }
}

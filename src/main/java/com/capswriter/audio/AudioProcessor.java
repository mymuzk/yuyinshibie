package com.capswriter.audio;

import com.capswriter.config.Config;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

/**
 * 音频处理器
 * 负责音频采集、格式转换、特征提取等功能
 */
public class AudioProcessor {
    private static final Logger logger = LoggerFactory.getLogger(AudioProcessor.class);
    
    private TargetDataLine microphone;
    private boolean isRecording = false;
    private AudioFormat audioFormat;
    
    // 连续录音相关
    private volatile boolean isContinuousRecording = false;
    private Thread recordingThread;
    private final Object recordingLock = new Object();
    
    // 停顿检测参数
    private static final double SILENCE_THRESHOLD = 0.001; // 静音阈值(线性能量) - 正常范围，平衡检测精度
    private static final int SILENCE_DURATION_MS = 800; // 静音持续时间(毫秒)
    private static final int MIN_RECORDING_DURATION_MS = 300; // 最小录音时长(毫秒)

    public AudioProcessor() {
        initializeAudioFormat();
    }
    
    /**
     * 初始化音频格式
     */
    private void initializeAudioFormat() {
        audioFormat = new AudioFormat(
            Config.Audio.SAMPLE_RATE,
            Config.Audio.SAMPLE_SIZE,
            Config.Audio.CHANNELS,
            true, // signed
            false // little endian
        );
    }
    
    /**
     * 开始录音
     */
    public void startRecording() throws LineUnavailableException {
        if (isRecording) {
            return;
        }
        
        try {
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, audioFormat);
            if (!AudioSystem.isLineSupported(info)) {
                throw new LineUnavailableException("Audio format not supported");
            }
            
            microphone = (TargetDataLine) AudioSystem.getLine(info);
            microphone.open(audioFormat);
            microphone.start();
            
            isRecording = true;
            logger.info("Started recording with device: {}", microphone.getLineInfo());
            logger.info("Audio format: {}", audioFormat);
        } catch (Exception e) {
            logger.error("Failed to initialize audio device: {}", e.getMessage());
            throw new LineUnavailableException("Failed to initialize audio device: " + e.getMessage());
        }
    }
    
    /**
     * 停止录音
     */
    public void stopRecording() {
        if (!isRecording) {
            return;
        }
        
        if (microphone != null) {
            microphone.stop();
            microphone.close();
            microphone = null;
        }
        
        isRecording = false;
        logger.info("Stopped recording");
    }
    
    /**
     * 开始连续录音（带停顿检测）
     */
    public void startContinuousRecording() throws LineUnavailableException {
        if (isContinuousRecording) {
            return;
        }
        
        isContinuousRecording = true;
        recordingThread = new Thread(this::continuousRecordingLoop);
        recordingThread.setDaemon(true);
        recordingThread.start();
        
        logger.info("Started continuous recording with silence detection");
    }
    
    /**
     * 停止连续录音
     */
    public void stopContinuousRecording() {
        isContinuousRecording = false;
        if (recordingThread != null) {
            try {
                recordingThread.join(1000); // 等待1秒
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        logger.info("Stopped continuous recording");
    }
    
    private ByteArrayOutputStream audioBuffer = new ByteArrayOutputStream();
    private byte[] tempBuffer = new byte[1024];

    /**
     * 连续录音循环（带停顿检测）
     */
    private void continuousRecordingLoop() {
        TargetDataLine localMicrophone = null;
        try {
            // 初始化音频设备
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, audioFormat);
            if (!AudioSystem.isLineSupported(info)) {
                throw new LineUnavailableException("Audio format not supported");
            }

            localMicrophone = (TargetDataLine) AudioSystem.getLine(info);
            localMicrophone.open(audioFormat);
            localMicrophone.start();

            ByteArrayOutputStream currentSegment = new ByteArrayOutputStream();
            long segmentStartTime = System.currentTimeMillis();
            long lastSoundTime = System.currentTimeMillis();
            boolean hasSound = false;

            logger.info("Continuous recording loop started");

            while (isContinuousRecording) {
                if (localMicrophone.available() > 0) {
                    int available = localMicrophone.available();
                    byte[] data = new byte[Math.min(available, tempBuffer.length)];
                    int bytesRead = localMicrophone.read(data, 0, data.length);

                    if (bytesRead > 0) {
                        currentSegment.write(data, 0, bytesRead);

                        // 检测是否有声音
                        if (detectSound(data, bytesRead)) {
                            lastSoundTime = System.currentTimeMillis();
                            hasSound = true;
                            logger.debug("🎤 更新声音时间: {}", lastSoundTime);
                        }

                        // 检查是否需要处理当前片段
                        long currentTime = System.currentTimeMillis();
                        long silenceDuration = currentTime - lastSoundTime;
                        long segmentDuration = currentTime - segmentStartTime;
                        
                        // 移除最大录音时长限制，允许连续录音

                        // 每30秒打印一次状态
                        if (segmentDuration % 30000 < 100) {
                            logger.info("📊 录音状态: 总时长={}s, 静音时长={}s, 有声音={}", 
                                       String.format("%.1f", segmentDuration/1000.0), 
                                       String.format("%.1f", silenceDuration/1000.0), 
                                       hasSound);
                        }

                        // 如果静音时间超过阈值且录音时长足够，处理当前片段
                        if (hasSound && silenceDuration > SILENCE_DURATION_MS &&
                                segmentDuration > MIN_RECORDING_DURATION_MS) {
                            
                            logger.info("🎯 触发音频处理: hasSound={}, silenceDuration={}ms, segmentDuration={}ms", 
                                       hasSound, silenceDuration, segmentDuration);

                            // 同步访问currentSegment
                            byte[] segmentData;
                            synchronized(currentSegment) {
                                segmentData = currentSegment.toByteArray();
                            if (segmentData.length > 0) {
                                logger.info("🎵 处理音频片段: {} 字节, 时长: {}秒, 静音时长: {}秒",
                                        segmentData.length, 
                                        String.format("%.2f", segmentDuration / 1000.0), 
                                        String.format("%.2f", silenceDuration / 1000.0));

                                // 通知处理音频片段
                                notifyAudioSegment(segmentData);
                            }

                                // 重置状态
                                currentSegment.reset();
                            }
                            segmentStartTime = currentTime;
                            hasSound = false;
                        }
                    }
                } else {
                    // 短暂休眠避免CPU占用过高
                    Thread.sleep(10);
                }
            }

        } catch (Exception e) {
            logger.error("Continuous recording error", e);
        } finally {
            // 清理资源
            if (localMicrophone != null) {
                localMicrophone.stop();
                localMicrophone.close();
            }
            logger.info("Continuous recording loop ended");
        }
    }

    
    /**
     * 检测音频数据中是否有声音
     */
    private boolean detectSound(byte[] audioData, int length) {
        if (length < 2) return false;
        
        // 计算音频能量 (修正端序)
        double energy = 0.0;
        int sampleCount = length / 2;
        
        for (int i = 0; i < sampleCount; i++) {
            // 小端序：低字节在前，高字节在后
            short sample = (short) ((audioData[2 * i] & 0xFF) | (audioData[2 * i + 1] << 8));
            float normalizedSample = sample / 32768.0f;
            energy += normalizedSample * normalizedSample;
        }
        
        energy = Math.sqrt(energy / sampleCount);
        
        // 显示音频能量调试信息
        if (energy > SILENCE_THRESHOLD) {
            logger.info("🔊 检测到声音: 能量={}, 阈值={}", 
                       String.format("%.8f", energy), String.format("%.8f", SILENCE_THRESHOLD));
        } else {
            // 每100次显示一次静音状态，避免刷屏
            if (System.currentTimeMillis() % 10000 < 100) {
                logger.debug("🔇 静音状态: 能量={}, 阈值={}", 
                           String.format("%.8f", energy), String.format("%.8f", SILENCE_THRESHOLD));
            }
        }
        
        return energy > SILENCE_THRESHOLD;
    }
    
    /**
     * 音频片段处理回调接口
     */
    public interface AudioSegmentListener {
        void onAudioSegment(byte[] audioData);
    }
    
    private AudioSegmentListener audioSegmentListener;
    
    /**
     * 设置音频片段监听器
     */
    public void setAudioSegmentListener(AudioSegmentListener listener) {
        this.audioSegmentListener = listener;
    }
    
    /**
     * 测试麦克风是否正常工作
     */
    public void testMicrophone() {
        try {
            logger.info("🎤 开始测试麦克风...");
            
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, audioFormat);
            if (!AudioSystem.isLineSupported(info)) {
                logger.error("❌ 音频格式不支持");
                return;
            }
            
            TargetDataLine testMic = (TargetDataLine) AudioSystem.getLine(info);
            testMic.open(audioFormat);
            testMic.start();
            
            byte[] testBuffer = new byte[1024];
            int totalEnergy = 0;
            int sampleCount = 0;
            
            for (int i = 0; i < 10; i++) {
                int bytesRead = testMic.read(testBuffer, 0, testBuffer.length);
                if (bytesRead > 0) {
                    double energy = 0.0;
                    int samples = bytesRead / 2;
                    for (int j = 0; j < samples; j++) {
                        short sample = (short) ((testBuffer[2*j] & 0xFF) | (testBuffer[2*j+1] << 8));
                        float normalized = sample / 32768.0f;
                        energy += normalized * normalized;
                    }
                    energy = Math.sqrt(energy / samples);
                    totalEnergy += energy;
                    sampleCount++;
                    logger.info("🎤 测试样本 {}: 能量={:.6f}", i+1, energy);
                }
                Thread.sleep(100);
            }
            
            testMic.stop();
            testMic.close();
            
            double avgEnergy = sampleCount > 0 ? totalEnergy / sampleCount : 0;
            logger.info("🎤 麦克风测试完成: 平均能量={:.6f}, 阈值={:.6f}", avgEnergy, SILENCE_THRESHOLD);
            
            if (avgEnergy > SILENCE_THRESHOLD) {
                logger.info("✅ 麦克风工作正常");
            } else {
                logger.warn("⚠️ 麦克风可能有问题或环境太安静");
            }
            
        } catch (Exception e) {
            logger.error("❌ 麦克风测试失败", e);
        }
    }
    
    /**
     * 通知处理音频片段
     */
    private void notifyAudioSegment(byte[] audioData) {
        if (audioSegmentListener != null) {
            audioSegmentListener.onAudioSegment(audioData);
        }
    }
    
    /**
     * 读取音频数据
     * @param durationMs 录音时长(毫秒)
     * @return 音频数据
     */
    public byte[] readAudioData(int durationMs) throws IOException {
        if (!isRecording) {
            throw new IllegalStateException("未开始录音");
        }
        
        int bytesPerSecond = (int) (audioFormat.getSampleRate() * 
                                   audioFormat.getFrameSize());
        int bytesToRead = (bytesPerSecond * durationMs) / 1000;
        
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[1024];
        int totalBytesRead = 0;
        
        while (totalBytesRead < bytesToRead && isRecording) {
            int bytesRead = microphone.read(data, 0, 
                Math.min(data.length, bytesToRead - totalBytesRead));
            if (bytesRead > 0) {
                buffer.write(data, 0, bytesRead);
                totalBytesRead += bytesRead;
            }
        }
        
        return buffer.toByteArray();
    }
    
    /**
     * 获取当前已录制的音频数据（不等待）
     * @return 音频数据
     */
    public byte[] getCurrentAudioData() {
        if (!isRecording) {
            return new byte[0];
        }
        
        // 读取当前可用的音频数据
        try {
            int available = microphone.available();
            if (available > 0) {
                byte[] data = new byte[Math.min(available, tempBuffer.length)];
                int bytesRead = microphone.read(data, 0, data.length);
                if (bytesRead > 0) {
                    audioBuffer.write(data, 0, bytesRead);
                }
            }
        } catch (Exception e) {
            logger.warn("读取音频数据失败", e);
        }
        
        byte[] result = audioBuffer.toByteArray();
        logger.info("获取音频数据: {} 字节 ({} 样本)", result.length, result.length / 2);
        return result;
    }
    
    /**
     * 获取所有已录制的音频数据（包括缓冲区中的）
     * @return 音频数据
     */
    public byte[] getAllAudioData() {
        // 在连续录音模式下，即使isRecording为false，也可能有音频数据
        if (!isRecording && !isContinuousRecording) {
            return new byte[0];
        }
        
        // 读取所有可用的音频数据
        try {
            while (microphone != null && microphone.available() > 0) {
                int available = microphone.available();
                byte[] data = new byte[Math.min(available, tempBuffer.length)];
                int bytesRead = microphone.read(data, 0, data.length);
                if (bytesRead > 0) {
                    audioBuffer.write(data, 0, bytesRead);
                } else {
                    break;
                }
            }
        } catch (Exception e) {
            logger.warn("读取音频数据失败", e);
        }
        
        byte[] result = audioBuffer.toByteArray();
        logger.info("获取所有音频数据: {} 字节 ({} 样本)", result.length, result.length / 2);
        return result;
    }
    
    /**
     * 清空音频缓冲区
     */
    public void clearAudioBuffer() {
        audioBuffer.reset();
    }

    /**
     * 将音频数据转换为 float 数组
     */
    public float[] convertToFloatArray(byte[] audioData) {
        int samples = audioData.length / 2; // 16-bit samples
        float[] floatSamples = new float[samples];

        ByteBuffer buffer = ByteBuffer.wrap(audioData);
        buffer.order(ByteOrder.LITTLE_ENDIAN); // 确保使用小端序

        for (int i = 0; i < samples; i++) {
            short sample = buffer.getShort();
            // 更精确的归一化
            floatSamples[i] = sample / 32768.0f;
            // 确保值在[-1, 1]范围内
            if (floatSamples[i] > 1.0f) floatSamples[i] = 1.0f;
            if (floatSamples[i] < -1.0f) floatSamples[i] = -1.0f;
        }

        return floatSamples;
    }

    
    /**
     * 将 float 数组转换为音频数据
     */
    public byte[] convertToByteArray(float[] floatSamples) {
        byte[] audioData = new byte[floatSamples.length * 2];
        ByteBuffer buffer = ByteBuffer.wrap(audioData);
        buffer.order(ByteOrder.LITTLE_ENDIAN);
        
        for (float sample : floatSamples) {
            // 限制范围并转换为 short
            short shortSample = (short) Math.max(-32768, 
                Math.min(32767, sample * 32767));
            buffer.putShort(shortSample);
        }
        
        return audioData;
    }
    
    /**
     * 音频分段处理
     * @param audioData 原始音频数据
     * @param segmentDurationMs 分段时长(毫秒)
     * @param overlapMs 重叠时长(毫秒)
     * @return 分段后的音频数据列表
     */
    public List<byte[]> segmentAudio(byte[] audioData, int segmentDurationMs, int overlapMs) {
        List<byte[]> segments = new ArrayList<>();
        
        int bytesPerSecond = (int) (audioFormat.getSampleRate() * 
                                   audioFormat.getFrameSize());
        int segmentBytes = (bytesPerSecond * segmentDurationMs) / 1000;
        int overlapBytes = (bytesPerSecond * overlapMs) / 1000;
        int stepBytes = segmentBytes - overlapBytes;
        
        for (int offset = 0; offset < audioData.length; offset += stepBytes) {
            int endOffset = Math.min(offset + segmentBytes, audioData.length);
            int segmentLength = endOffset - offset;
            
            byte[] segment = new byte[segmentLength];
            System.arraycopy(audioData, offset, segment, 0, segmentLength);
            segments.add(segment);
            
            if (endOffset >= audioData.length) {
                break;
            }
        }
        
        return segments;
    }
    
    /**
     * 获取音频格式
     */
    public AudioFormat getAudioFormat() {
        return audioFormat;
    }
    
    /**
     * 检查是否正在录音
     */
    public boolean isRecording() {
        return isRecording;
    }
    
    /**
     * 获取可用的音频输入设备
     */
    public static List<Mixer.Info> getAvailableInputDevices() {
        List<Mixer.Info> inputDevices = new ArrayList<>();
        
        for (Mixer.Info mixerInfo : AudioSystem.getMixerInfo()) {
            Mixer mixer = AudioSystem.getMixer(mixerInfo);
            Line.Info[] lineInfos = mixer.getTargetLineInfo();
            
            if (lineInfos.length > 0) {
                inputDevices.add(mixerInfo);
            }
        }
        
        return inputDevices;
    }
    
    /**
     * 音频重采样：从源采样率转换到目标采样率
     * @param audioData 原始音频数据
     * @param sourceRate 源采样率
     * @param targetRate 目标采样率
     * @return 重采样后的音频数据
     */
    public byte[] resampleAudio(byte[] audioData, int sourceRate, int targetRate) {
        if (sourceRate == targetRate) {
            return audioData;
        }
        
        // 计算重采样比例
        double ratio = (double) targetRate / sourceRate;
        int sourceSamples = audioData.length / 2; // 16-bit samples
        int targetSamples = (int) (sourceSamples * ratio);
        
        // 转换为float数组进行重采样
        float[] sourceFloat = convertToFloatArray(audioData);
        float[] targetFloat = new float[targetSamples];
        
        // 线性插值重采样
        for (int i = 0; i < targetSamples; i++) {
            double sourceIndex = i / ratio;
            int index1 = (int) sourceIndex;
            int index2 = Math.min(index1 + 1, sourceSamples - 1);
            
            double weight = sourceIndex - index1;
            
            if (index1 < sourceSamples) {
                targetFloat[i] = (float) (sourceFloat[index1] * (1 - weight) + 
                                        sourceFloat[index2] * weight);
            } else {
                targetFloat[i] = 0.0f;
            }
        }
        
        // 转换回byte数组
        return convertToByteArray(targetFloat);
    }
    
    /**
     * 将音频数据转换为模型格式（重采样到16kHz）
     * @param audioData 原始音频数据（48kHz）
     * @return 模型格式音频数据（16kHz）
     */
    public byte[] convertToModelFormat(byte[] audioData) {
        logger.info("Converting audio from {}Hz to {}Hz", 
                   Config.Audio.SAMPLE_RATE, Config.ParaformerArgs.SAMPLE_RATE);
        
        // 重采样到16kHz
        byte[] resampledData = resampleAudio(audioData, 
                                           Config.Audio.SAMPLE_RATE, 
                                           Config.ParaformerArgs.SAMPLE_RATE);
        
        logger.info("Audio conversion completed: {} bytes -> {} bytes", 
                   audioData.length, resampledData.length);
        
        return resampledData;
    }
    
    /**
     * 释放资源
     */
    public void dispose() {
        stopRecording();
    }
}

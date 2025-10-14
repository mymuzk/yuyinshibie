package com.capswriter.audio;

import com.capswriter.config.Config;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Fbank 特征提取器
 * 基于 FunASR Java Demo 的 Fbank 实现
 * 用于将音频信号转换为 Mel 频谱特征
 */
public class FbankExtractor {
    private static final Logger logger = LoggerFactory.getLogger(FbankExtractor.class);
    
    private final int sampleRate;
    private final int numMelBins;
    private final int frameLength;
    private final int frameShift;
    private final double[] melFilters;
    private final double[] window;
    
    public FbankExtractor() {
        this(Config.ParaformerArgs.SAMPLE_RATE, Config.ParaformerArgs.FEATURE_DIM); // 使用模型期望的采样率
    }
    
    public FbankExtractor(int sampleRate, int numMelBins) {
        this.sampleRate = sampleRate; // 16000Hz for model
        this.numMelBins = numMelBins;
        this.frameLength = 400; // 25ms at 16kHz
        this.frameShift = 160;  // 10ms at 16kHz
        
        this.melFilters = initializeMelFilters();
        this.window = initializeHammingWindow();
        
        logger.info("FbankExtractor initialized: sampleRate={}, numMelBins={}, frameLength={}, frameShift={}", 
                   sampleRate, numMelBins, frameLength, frameShift);
    }
    
    /**
     * 初始化 Mel 滤波器组
     */
    private double[] initializeMelFilters() {
        double[] filters = new double[numMelBins * (frameLength / 2 + 1)];
        
        double melMin = 0;
        double melMax = hzToMel(sampleRate / 2.0);
        double melStep = (melMax - melMin) / (numMelBins + 1);
        
        for (int i = 0; i < numMelBins; i++) {
            double melCenter = melMin + (i + 1) * melStep;
            double hzCenter = melToHz(melCenter);
            
            // 创建三角形滤波器
            for (int j = 0; j <= frameLength / 2; j++) {
                double freq = j * sampleRate / frameLength;
                double mel = hzToMel(freq);
                
                double weight = 0;
                if (mel >= melMin + i * melStep && mel <= melMin + (i + 2) * melStep) {
                    if (mel <= melCenter) {
                        weight = (mel - (melMin + i * melStep)) / melStep;
                    } else {
                        weight = ((melMin + (i + 2) * melStep) - mel) / melStep;
                    }
                }
                
                filters[i * (frameLength / 2 + 1) + j] = weight;
            }
        }
        
        return filters;
    }
    
    /**
     * 初始化汉明窗
     */
    private double[] initializeHammingWindow() {
        double[] window = new double[frameLength];
        for (int i = 0; i < frameLength; i++) {
            window[i] = 0.54 - 0.46 * Math.cos(2 * Math.PI * i / (frameLength - 1));
        }
        return window;
    }
    
    /**
     * Hz 转 Mel
     */
    private double hzToMel(double hz) {
        return 2595 * Math.log10(1 + hz / 700);
    }
    
    /**
     * Mel 转 Hz
     */
    private double melToHz(double mel) {
        return 700 * (Math.pow(10, mel / 2595) - 1);
    }
    
    /**
     * 预加重滤波
     */
    private void preEmphasis(float[] signal, double alpha) {
        for (int i = signal.length - 1; i > 0; i--) {
            signal[i] -= alpha * signal[i - 1];
        }
    }
    
    /**
     * 分帧
     */
    private List<float[]> frameSignal(float[] signal) {
        List<float[]> frames = new ArrayList<>();
        
        for (int i = 0; i < signal.length - frameLength + 1; i += frameShift) {
            float[] frame = new float[frameLength];
            System.arraycopy(signal, i, frame, 0, frameLength);
            frames.add(frame);
        }
        
        return frames;
    }
    
    /**
     * 应用窗函数
     */
    private void applyWindow(float[] frame) {
        for (int i = 0; i < frame.length; i++) {
            frame[i] *= window[i];
        }
    }
    
    /**
     * FFT 计算
     */
    private double[] fft(float[] frame) {
        int n = frame.length;
        double[] real = new double[n];
        double[] imag = new double[n];
        
        // 复制输入数据
        for (int i = 0; i < n; i++) {
            real[i] = frame[i];
        }
        
        // 简化的 FFT 实现
        fftRecursive(real, imag, n);
        
        // 计算幅度谱
        double[] magnitude = new double[n / 2 + 1];
        for (int i = 0; i < magnitude.length; i++) {
            magnitude[i] = Math.sqrt(real[i] * real[i] + imag[i] * imag[i]);
        }
        
        return magnitude;
    }
    
    /**
     * 递归 FFT 实现
     */
    private void fftRecursive(double[] real, double[] imag, int n) {
        if (n <= 1) return;
        
        // 分治
        double[] evenReal = new double[n / 2];
        double[] evenImag = new double[n / 2];
        double[] oddReal = new double[n / 2];
        double[] oddImag = new double[n / 2];
        
        for (int i = 0; i < n / 2; i++) {
            evenReal[i] = real[2 * i];
            evenImag[i] = imag[2 * i];
            oddReal[i] = real[2 * i + 1];
            oddImag[i] = imag[2 * i + 1];
        }
        
        fftRecursive(evenReal, evenImag, n / 2);
        fftRecursive(oddReal, oddImag, n / 2);
        
        // 合并
        for (int i = 0; i < n / 2; i++) {
            double t = -2 * Math.PI * i / n;
            double cosT = Math.cos(t);
            double sinT = Math.sin(t);
            
            double tempReal = cosT * oddReal[i] - sinT * oddImag[i];
            double tempImag = sinT * oddReal[i] + cosT * oddImag[i];
            
            real[i] = evenReal[i] + tempReal;
            imag[i] = evenImag[i] + tempImag;
            real[i + n / 2] = evenReal[i] - tempReal;
            imag[i + n / 2] = evenImag[i] - tempImag;
        }
    }
    
    /**
     * 应用 Mel 滤波器组
     */
    private double[] applyMelFilters(double[] magnitude) {
        double[] melSpectrum = new double[numMelBins];
        
        for (int i = 0; i < numMelBins; i++) {
            double sum = 0;
            for (int j = 0; j < magnitude.length; j++) {
                sum += magnitude[j] * melFilters[i * magnitude.length + j];
            }
            melSpectrum[i] = sum;
        }
        
        return melSpectrum;
    }
    
    /**
     * 对数变换
     */
    private double[] logTransform(double[] melSpectrum) {
        double[] logMel = new double[melSpectrum.length];
        for (int i = 0; i < melSpectrum.length; i++) {
            logMel[i] = Math.log(melSpectrum[i] + 1e-8); // 避免 log(0)
        }
        return logMel;
    }
    
    /**
     * 提取 Fbank 特征
     * @param audioData 音频数据 (float 数组)
     * @return Fbank 特征矩阵 [frames][features]
     */
    public double[][] extractFbank(float[] audioData) {
        logger.info("Extracting Fbank features from audio data: {} samples", audioData.length);
        
        // 预加重
        preEmphasis(audioData, 0.97);
        
        // 分帧
        List<float[]> frames = frameSignal(audioData);
        logger.info("Generated {} frames", frames.size());
        
        // 提取特征
        List<double[]> features = new ArrayList<>();
        for (float[] frame : frames) {
            // 应用窗函数
            applyWindow(frame);
            
            // FFT
            double[] magnitude = fft(frame);
            
            // 应用 Mel 滤波器组
            double[] melSpectrum = applyMelFilters(magnitude);
            
            // 对数变换
            double[] logMel = logTransform(melSpectrum);
            
            features.add(logMel);
        }
        
        // 转换为二维数组
        double[][] result = new double[features.size()][];
        for (int i = 0; i < features.size(); i++) {
            result[i] = features.get(i);
        }
        
        logger.info("Extracted Fbank features: {} frames x {} features", result.length, result.length > 0 ? result[0].length : 0);
        
        return result;
    }
    
    
    /**
     * 提取 Fbank 特征 (从字节数组)
     */
    public double[][] extractFbank(byte[] audioData) {
        // 转换为 float 数组
        float[] floatData = new float[audioData.length / 2];
        for (int i = 0; i < floatData.length; i++) {
            short sample = (short) ((audioData[2 * i + 1] << 8) | (audioData[2 * i] & 0xFF));
            floatData[i] = sample / 32768.0f;
        }
        
        // 重采样：从48000Hz到16000Hz
        float[] resampledData = resample(floatData, Config.Audio.SAMPLE_RATE, Config.ParaformerArgs.SAMPLE_RATE);
        
        return extractFbank(resampledData);
    }
    
    /**
     * 重采样音频数据
     */
    private float[] resample(float[] inputData, int inputSampleRate, int outputSampleRate) {
        if (inputSampleRate == outputSampleRate) {
            return inputData;
        }
        
        double ratio = (double) outputSampleRate / inputSampleRate;
        int outputLength = (int) (inputData.length * ratio);
        float[] outputData = new float[outputLength];
        
        // 简单的线性插值重采样
        for (int i = 0; i < outputLength; i++) {
            double srcIndex = i / ratio;
            int index = (int) srcIndex;
            double fraction = srcIndex - index;
            
            if (index + 1 < inputData.length) {
                outputData[i] = (float) (inputData[index] * (1 - fraction) + inputData[index + 1] * fraction);
            } else {
                outputData[i] = inputData[Math.min(index, inputData.length - 1)];
            }
        }
        
        logger.info("重采样: {}Hz -> {}Hz, {}样本 -> {}样本", 
                   inputSampleRate, outputSampleRate, inputData.length, outputData.length);
        
        return outputData;
    }
}

package com.capswriter.recognition;

import com.capswriter.config.Config;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

// 使用真正的sherpa-onnx Java API
import com.k2fsa.sherpa.onnx.*;

/**
 * Speech recognizer based on official sherpa-onnx Java API
 * Fully matches the original Python project implementation
 */
public class SherpaOnnxRecognizer {
    private static final Logger logger = LoggerFactory.getLogger(SherpaOnnxRecognizer.class);
    
    // sherpa-onnx recognizer
    private OfflineRecognizer recognizer;
    
    // sherpa-onnx punctuation processor
    private OfflinePunctuation punctuation;
    
    public SherpaOnnxRecognizer() {
        logger.info("Initializing SherpaOnnxRecognizer...");
        
        // Load native libraries - let sherpa-onnx handle it automatically
        // The sherpa-onnx library will try to load from java.library.path first,
        // then fall back to bundled libraries
        logger.info("Native libraries will be loaded by sherpa-onnx automatically");
        
        try {
            // Create Paraformer model config
            OfflineParaformerModelConfig paraformerConfig = new OfflineParaformerModelConfig.Builder()
                .setModel(Config.ModelPaths.PARAFORMER_PATH.toString())
                .build();
            
            // Create offline model config
            OfflineModelConfig offlineModelConfig = new OfflineModelConfig.Builder()
                .setParaformer(paraformerConfig)
                .setTokens(Config.ModelPaths.TOKENS_PATH.toString())
                .build();
            
            // Create feature config
            FeatureConfig featureConfig = new FeatureConfig.Builder()
                .setSampleRate(Config.ParaformerArgs.SAMPLE_RATE)
                .setFeatureDim(Config.ParaformerArgs.FEATURE_DIM)
                .build();
            
            // Create recognizer config
            OfflineRecognizerConfig config = new OfflineRecognizerConfig.Builder()
                .setOfflineModelConfig(offlineModelConfig)
                .setFeatureConfig(featureConfig)
                .setDecodingMethod(Config.ParaformerArgs.DECODING_METHOD)
                .setMaxActivePaths(4)
                .setHotwordsFile("")
                .setHotwordsScore(1.0f)
                .setBlankPenalty(0.0f)
                .build();
            
            // Create recognizer
            recognizer = new OfflineRecognizer(config);
            
            // Initialize punctuation processor with official sherpa-onnx model
            try {
                OfflinePunctuationModelConfig puncModelConfig = new OfflinePunctuationModelConfig.Builder()
                    .setCtTransformer(Config.ModelPaths.MODEL_DIR.resolve("sherpa-onnx-punct-ct-transformer-zh-en-vocab272727-2024-04-12-int8/model.int8.onnx").toString())
                    .build();
                
                OfflinePunctuationConfig puncConfig = new OfflinePunctuationConfig.Builder()
                    .setModel(puncModelConfig)
                    .build();
                
                punctuation = new OfflinePunctuation(puncConfig);
                logger.info("官方标点符号模型(int8量化)加载成功: {}", Config.ModelPaths.MODEL_DIR.resolve("sherpa-onnx-punct-ct-transformer-zh-en-vocab272727-2024-04-12-int8/model.int8.onnx"));
            } catch (Exception e) {
                logger.warn("官方标点符号模型加载失败，将使用规则标点处理: {}", e.getMessage());
                punctuation = null;
            }
            
            logger.info("SherpaOnnxRecognizer initialization completed");
        } catch (Exception e) {
            logger.error("Failed to initialize SherpaOnnxRecognizer", e);
            throw new RuntimeException("Failed to initialize SherpaOnnxRecognizer", e);
        }
    }
    
    /**
     * Create recognition stream
     */
    public RecognitionStream createStream() {
        return new RecognitionStream();
    }
    
    /**
     * Recognition stream class (using real sherpa-onnx API)
     */
    public class RecognitionStream {
        private OfflineStream stream;
        private RecognitionResult lastResult = null;
        
        public RecognitionStream() {
            this.stream = recognizer.createStream();
        }
        
        /**
         * Accept audio waveform
         */
        public void acceptWaveform(int sampleRate, float[] samples) {
            stream.acceptWaveform(samples, sampleRate);
            logger.debug("Accept audio waveform: sampleRate={}, samples={}", sampleRate, samples.length);
        }
        
        /**
         * Decode stream
         */
        public void decodeStream() {
            recognizer.decode(stream);
            
            // Get recognition result
            OfflineRecognizerResult result = recognizer.getResult(stream);
            if (result != null && result.getText() != null && !result.getText().isEmpty()) {
                String rawText = result.getText();
                String finalText = rawText;
                
                // Add punctuation using official model or fallback to rules
                if (punctuation != null) {
                    try {
                        finalText = punctuation.addPunctuation(rawText);
                        logger.info("官方标点符号处理: '{}' -> '{}'", rawText, finalText);
                    } catch (Exception e) {
                        logger.warn("官方标点符号处理失败，使用规则处理: {}", e.getMessage());
                        finalText = addPunctuationRules(rawText);
                    }
                } else {
                    finalText = addPunctuationRules(rawText);
                    if (!rawText.equals(finalText)) {
                        logger.info("规则标点符号处理: '{}' -> '{}'", rawText, finalText);
                    }
                }
                
                lastResult = new RecognitionResult(finalText, 1.0, new ArrayList<>());
                logger.info("Stream recognition result: '{}'", finalText);
            } else {
                lastResult = new RecognitionResult("", 0.0, new ArrayList<>());
            }
        }
        
        /**
         * Get recognition result
         */
        public RecognitionResult getResult() {
            return lastResult != null ? lastResult : new RecognitionResult("", 0.0, new ArrayList<>());
        }
        
        /**
         * Clear stream buffer
         */
        public void clear() {
            // OfflineStream has no reset method, recreate stream
            if (stream != null) {
                stream.release();
            }
            stream = recognizer.createStream();
            lastResult = null;
        }
        
        /**
         * Destroy stream
         */
        public void destroy() {
            if (stream != null) {
                stream.release();
                stream = null;
            }
        }
    }
    
    /**
     * Recognize audio (using real sherpa-onnx API)
     */
    public RecognitionResult recognize(byte[] audioData) throws Exception {
        logger.info("SherpaOnnxRecognizer recognition: {} bytes audio data", audioData.length);
        
        // Check audio data size - limit to reasonable size to prevent crashes
        if (audioData.length > 10 * 1024 * 1024) { // 10MB limit
            logger.warn("Audio data too large ({} bytes), truncating to 10MB", audioData.length);
            byte[] truncatedData = new byte[10 * 1024 * 1024];
            System.arraycopy(audioData, 0, truncatedData, 0, truncatedData.length);
            audioData = truncatedData;
        }
        
        // Ensure audio data is even length (16-bit samples)
        if (audioData.length % 2 != 0) {
            logger.warn("Audio data length is odd ({} bytes), padding with zero", audioData.length);
            byte[] paddedData = new byte[audioData.length + 1];
            System.arraycopy(audioData, 0, paddedData, 0, audioData.length);
            paddedData[audioData.length] = 0;
            audioData = paddedData;
        }
        
        // 关键修复：将48kHz音频转换为16kHz模型格式
        com.capswriter.audio.AudioProcessor audioProcessor = new com.capswriter.audio.AudioProcessor();
        byte[] modelFormatData = audioProcessor.convertToModelFormat(audioData);
        
        // Convert to float array using the converted data
        float[] floatData = new float[modelFormatData.length / 2];
        for (int i = 0; i < floatData.length; i++) {
            short sample = (short) ((modelFormatData[2 * i] & 0xFF) | (modelFormatData[2 * i + 1] << 8));
            floatData[i] = sample / 32768.0f;
        }
        
        logger.info("Converted to float array: {} samples (from {}Hz to {}Hz)", 
                   floatData.length, Config.Audio.SAMPLE_RATE, Config.ParaformerArgs.SAMPLE_RATE);
        
        // Use sherpa-onnx for recognition
        RecognitionStream stream = null;
        try {
            stream = createStream();
            stream.acceptWaveform(Config.ParaformerArgs.SAMPLE_RATE, floatData);
            stream.decodeStream();
            
            RecognitionResult result = stream.getResult();
            logger.info("Recognition completed successfully: '{}'", result.getText());
            return result;
        } catch (Exception e) {
            logger.error("Recognition failed", e);
            return new RecognitionResult("", 0.0, new ArrayList<>());
        } finally {
            if (stream != null) {
                stream.destroy();
            }
        }
    }
    
    /**
     * 基于规则的标点符号处理
     * 简单的规则：在句子末尾添加句号，在疑问词后添加问号
     */
    private String addPunctuationRules(String text) {
        if (text == null || text.trim().isEmpty()) {
            return text;
        }
        
        String trimmed = text.trim();
        
        // 如果已经有标点符号，直接返回
        if (trimmed.matches(".*[。！？.!?]$")) {
            return trimmed;
        }
        
        // 疑问词列表
        String[] questionWords = {"吗", "呢", "什么", "哪里", "怎么", "为什么", "如何", "多少", "几", "谁"};
        
        // 检查是否包含疑问词
        for (String word : questionWords) {
            if (trimmed.contains(word)) {
                return trimmed + "？";
            }
        }
        
        // 感叹词
        String[] exclamationWords = {"啊", "呀", "哇", "哦", "嗯", "哈"};
        for (String word : exclamationWords) {
            if (trimmed.contains(word)) {
                return trimmed + "！";
            }
        }
        
        // 默认添加句号
        return trimmed + "。";
    }
    
    /**
     * Destroy recognizer
     */
    public void destroy() {
        if (recognizer != null) {
            recognizer.release();
            recognizer = null;
        }
        
        if (punctuation != null) {
            punctuation.release();
            punctuation = null;
        }
        
        logger.info("SherpaOnnxRecognizer destroyed");
    }
    
    /**
     * Recognition result class
     */
    public static class RecognitionResult {
        private final String text;
        private final double confidence;
        private final List<Integer> tokenIds;
        private final long timestamp;
        
        public RecognitionResult(String text, double confidence, List<Integer> tokenIds) {
            this.text = text;
            this.confidence = confidence;
            this.tokenIds = new ArrayList<>(tokenIds);
            this.timestamp = System.currentTimeMillis();
        }
        
        public String getText() { return text; }
        public double getConfidence() { return confidence; }
        public List<Integer> getTokenIds() { return tokenIds; }
        public long getTimestamp() { return timestamp; }
    }
}

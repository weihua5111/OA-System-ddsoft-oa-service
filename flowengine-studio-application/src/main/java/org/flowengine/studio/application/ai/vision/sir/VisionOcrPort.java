package org.flowengine.studio.application.ai.vision.sir;

import java.util.ArrayList;
import java.util.List;

/**
 * 20261227-chenweihua STUDIO-AI-21：OCR 可插拔端口（PaddleOCR/EasyOCR 优先，VLM 校验/补漏）。
 */
public interface VisionOcrPort {

    record OcrBlock(String text, double[] bbox, double confidence) {
    }

    record OcrResult(List<OcrBlock> blocks, String engine, boolean degraded, String note) {
        public OcrResult {
            blocks = blocks == null ? List.of() : List.copyOf(blocks);
        }

        public static OcrResult degraded(String note) {
            return new OcrResult(List.of(), "unavailable", true, note);
        }

        public List<String> texts() {
            List<String> out = new ArrayList<>();
            for (OcrBlock block : blocks) {
                if (block.text() != null && !block.text().isBlank()) {
                    out.add(block.text().trim());
                }
            }
            return out;
        }
    }

    /** 对单张图片（整图/分块）做文本识别；不抛异常，不可用时返回 degraded=true。 */
    OcrResult recognize(byte[] imageBytes, int width, int height);
}

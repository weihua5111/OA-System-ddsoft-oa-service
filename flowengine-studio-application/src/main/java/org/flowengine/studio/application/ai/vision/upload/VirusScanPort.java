package org.flowengine.studio.application.ai.vision.upload;

/**
 * 20261227-chenweihua STUDIO-AI-21：病毒/恶意内容扫描端口（可插拔，生产可接杀毒引擎）。
 */
public interface VirusScanPort {

    record ScanResult(boolean clean, String scanner, String detail) {
        public static ScanResult clean(String scanner) {
            return new ScanResult(true, scanner, null);
        }

        public static ScanResult blocked(String scanner, String detail) {
            return new ScanResult(false, scanner, detail);
        }
    }

    ScanResult scan(byte[] data, String mimeType);
}

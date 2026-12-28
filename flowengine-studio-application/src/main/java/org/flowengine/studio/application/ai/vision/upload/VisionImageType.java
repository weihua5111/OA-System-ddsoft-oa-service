package org.flowengine.studio.application.ai.vision.upload;

import java.util.Locale;

/**
 * 20261227-chenweihua STUDIO-AI-21：允许的图片格式（仅 PNG/JPEG/WebP，不接受 SVG）。
 */
public enum VisionImageType {

    PNG("image/png", "png"),
    JPEG("image/jpeg", "jpg"),
    WEBP("image/webp", "webp");

    private final String mimeType;
    private final String extension;

    VisionImageType(String mimeType, String extension) {
        this.mimeType = mimeType;
        this.extension = extension;
    }

    public String mimeType() {
        return mimeType;
    }

    public String extension() {
        return extension;
    }

    public static VisionImageType detect(byte[] data) {
        if (data == null || data.length < 12) {
            return null;
        }
        if ((data[0] & 0xFF) == 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47
                && data[4] == 0x0D && data[5] == 0x0A && data[6] == 0x1A && data[7] == 0x0A) {
            return PNG;
        }
        if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
            return JPEG;
        }
        if (data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return WEBP;
        }
        return null;
    }

    /** 粗略识别 SVG/XML 文本（含 BOM/空白与前导注释）。 */
    public static boolean looksLikeSvgOrXml(byte[] data) {
        if (data == null || data.length == 0) {
            return false;
        }
        int limit = Math.min(data.length, 1024);
        StringBuilder sb = new StringBuilder(limit);
        for (int i = 0; i < limit; i++) {
            int b = data[i] & 0xFF;
            if (b == 0) {
                return false;
            }
            sb.append((char) b);
        }
        String text = sb.toString().replace("\uFEFF", "").trim().toLowerCase(Locale.ROOT);
        if (text.startsWith("<?xml") || text.startsWith("<svg") || text.startsWith("<!doctype svg")) {
            return true;
        }
        int svg = text.indexOf("<svg");
        return svg >= 0 && svg < 256;
    }
}

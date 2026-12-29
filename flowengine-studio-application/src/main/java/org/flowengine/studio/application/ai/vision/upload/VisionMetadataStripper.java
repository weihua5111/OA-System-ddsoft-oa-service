package org.flowengine.studio.application.ai.vision.upload;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 20261227-chenweihua STUDIO-AI-21：EXIF 等元数据剥离（不重编码像素数据，纯容器级移除）。
 * <ul>
 *   <li>JPEG：移除 APP1(Exif/XMP)/APP2(ICC)/APP3..APP15 与 COM 注释段，保留 APP0(JFIF) 与图像数据；</li>
 *   <li>PNG：移除 eXIf/tEXt/zTXt/iTXt/iCCP/pHYs/tIME/eXIf 等辅助元数据块，保留 IHDR/PLTE/IDAT/IEND/tRNS/gAMA/cHRM/sRGB；</li>
 *   <li>WebP：移除 RIFF 中的 EXIF/XMP /ICCP 块并重写 RIFF 头长度。</li>
 * </ul>
 */
public final class VisionMetadataStripper {

    private static final Set<String> PNG_METADATA_CHUNKS = new HashSet<>(Arrays.asList(
            "eXIf", "tEXt", "zTXt", "iTXt", "iCCP", "pHYs", "tIME", "oFFs", "sPLT", "hIST", "dSIG"));

    private VisionMetadataStripper() {
    }

    public record StripResult(byte[] bytes, boolean exifStripped, boolean metadataStripped) {
    }

    public static StripResult strip(byte[] data, VisionImageType type) {
        if (data == null || type == null) {
            return new StripResult(data, false, false);
        }
        return switch (type) {
            case JPEG -> stripJpeg(data);
            case PNG -> stripPng(data);
            case WEBP -> stripWebp(data);
        };
    }

    private static StripResult stripJpeg(byte[] data) {
        if (data.length < 2) {
            return new StripResult(data, false, false);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
        out.write(data, 0, 2); // SOI
        int pos = 2;
        boolean exif = false;
        boolean metadata = false;
        while (pos + 1 < data.length) {
            if ((data[pos] & 0xFF) != 0xFF) {
                // 结构损坏：原样复制剩余内容，由后续解码校验兜底
                out.write(data, pos, data.length - pos);
                break;
            }
            int marker = data[pos + 1] & 0xFF;
            if (marker == 0xD9) {
                // EOI：只保留到 EOI 本身，丢弃其后的尾部附加数据（防夹带）
                out.write(data, pos, 2);
                break;
            }
            if (marker == 0xD8 || marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7)) {
                out.write(data, pos, 2);
                pos += 2;
                continue;
            }
            if (marker == 0xDA) {
                if (pos + 4 > data.length) {
                    out.write(data, pos, data.length - pos);
                    break;
                }
                int sosLength = ((data[pos + 2] & 0xFF) << 8) | (data[pos + 3] & 0xFF);
                if (sosLength < 2 || pos + 2 + sosLength > data.length) {
                    out.write(data, pos, data.length - pos);
                    break;
                }
                out.write(data, pos, 2 + sosLength);
                pos += 2 + sosLength;
                // 复制熵编码扫描数据，直到遇到非填充（FF00）、非 RST（FFD0..FFD7）标记；
                // 命中 EOI 时回到外层标记循环截断尾部，命中后续 SOS/DHT 时继续按段解析（渐进式 JPEG）。
                int scanStart = pos;
                while (pos + 1 < data.length) {
                    if ((data[pos] & 0xFF) != 0xFF) {
                        pos++;
                        continue;
                    }
                    int next = data[pos + 1] & 0xFF;
                    if (next == 0x00 || (next >= 0xD0 && next <= 0xD7)) {
                        pos += 2;
                        continue;
                    }
                    if (next == 0xFF) {
                        pos++;
                        continue;
                    }
                    break;
                }
                out.write(data, scanStart, pos - scanStart);
                continue;
            }
            if (pos + 4 > data.length) {
                out.write(data, pos, data.length - pos);
                break;
            }
            int length = ((data[pos + 2] & 0xFF) << 8) | (data[pos + 3] & 0xFF);
            if (length < 2 || pos + 2 + length > data.length) {
                out.write(data, pos, data.length - pos);
                break;
            }
            boolean isMetadataSegment = (marker >= 0xE1 && marker <= 0xEF) || marker == 0xFE;
            if (isMetadataSegment) {
                metadata = true;
                if (marker == 0xE1 && containsExifHeader(data, pos + 4, length - 2)) {
                    exif = true;
                }
                pos += 2 + length;
                continue;
            }
            out.write(data, pos, 2 + length);
            pos += 2 + length;
        }
        return new StripResult(out.toByteArray(), exif, metadata);
    }

    private static boolean containsExifHeader(byte[] data, int offset, int length) {
        if (length < 6) {
            return false;
        }
        String head = new String(data, offset, 6, StandardCharsets.ISO_8859_1);
        return head.startsWith("Exif\u0000\u0000");
    }

    private static StripResult stripPng(byte[] data) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
        out.write(data, 0, 8); // signature
        int pos = 8;
        boolean exif = false;
        boolean metadata = false;
        while (pos + 12 <= data.length) {
            long lengthLong = ((long) (data[pos] & 0xFF) << 24) | ((data[pos + 1] & 0xFF) << 16)
                    | ((data[pos + 2] & 0xFF) << 8) | (data[pos + 3] & 0xFF);
            if (lengthLong < 0 || lengthLong > data.length - pos - 12L) {
                // 结构损坏：保留剩余原文，由后续解码校验兜底
                out.write(data, pos, data.length - pos);
                break;
            }
            int length = (int) lengthLong;
            String chunkType = new String(data, pos + 4, 4, StandardCharsets.US_ASCII);
            boolean isMetadata = PNG_METADATA_CHUNKS.contains(chunkType);
            if (isMetadata) {
                metadata = true;
                if ("eXIf".equals(chunkType)) {
                    exif = true;
                }
            } else {
                out.write(data, pos, 12 + length);
            }
            pos += 12 + length;
            if ("IEND".equals(chunkType) && !isMetadata) {
                // 丢弃 IEND 之后的尾部附加数据（防夹带）
                break;
            }
        }
        return new StripResult(out.toByteArray(), exif, metadata);
    }

    private static StripResult stripWebp(byte[] data) {
        if (data.length < 12) {
            return new StripResult(data, false, false);
        }
        ByteArrayOutputStream chunks = new ByteArrayOutputStream(data.length);
        int pos = 12;
        boolean exif = false;
        boolean metadata = false;
        while (pos + 8 <= data.length) {
            long lengthLong = (data[pos + 4] & 0xFFL) | ((data[pos + 5] & 0xFFL) << 8)
                    | ((data[pos + 6] & 0xFFL) << 16) | ((data[pos + 7] & 0xFFL) << 24);
            if (lengthLong < 0 || lengthLong > data.length - pos - 8L) {
                break;
            }
            int length = (int) lengthLong;
            String fourcc = new String(data, pos, 4, StandardCharsets.US_ASCII);
            boolean isMetadata = "EXIF".equalsIgnoreCase(fourcc) || "XMP ".equalsIgnoreCase(fourcc)
                    || "ICCP".equalsIgnoreCase(fourcc);
            if (isMetadata) {
                metadata = true;
                if ("EXIF".equalsIgnoreCase(fourcc)) {
                    exif = true;
                }
            } else {
                chunks.write(data, pos, 8 + length);
            }
            pos += 8 + length + (length & 1);
        }
        byte[] payload = chunks.toByteArray();
        ByteArrayOutputStream out = new ByteArrayOutputStream(payload.length + 12);
        out.write('R');
        out.write('I');
        out.write('F');
        out.write('F');
        int riffSize = 4 + payload.length;
        out.write(riffSize & 0xFF);
        out.write((riffSize >> 8) & 0xFF);
        out.write((riffSize >> 16) & 0xFF);
        out.write((riffSize >> 24) & 0xFF);
        out.write('W');
        out.write('E');
        out.write('B');
        out.write('P');
        out.write(payload, 0, payload.length);
        return new StripResult(out.toByteArray(), exif, metadata);
    }
}

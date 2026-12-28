package org.flowengine.studio.application.ai.vision.upload;

import org.flowengine.studio.application.ai.vision.VisionConstants;
import org.flowengine.studio.application.ai.vision.VisionException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * 20261227-chenweihua STUDIO-AI-21：图片魔数/尺寸/像素与解压上限校验。
 * <p>
 * 只接受 PNG/JPEG/WebP（按文件头 magic number 判定，不信任文件名/Content-Type）；
 * SVG/XML 显式拒绝；在解码前从文件头读取宽高，拦截超像素/超尺寸与 PNG 解压炸弹。
 */
public final class VisionImageInspector {

    private VisionImageInspector() {
    }

    public record ImageInfo(VisionImageType type, int width, int height, long estimatedDecodedBytes) {
    }

    public static ImageInfo inspect(byte[] data) {
        if (data == null || data.length == 0) {
            throw new VisionException(VisionConstants.ERR_EMPTY_FILE, "图片内容为空");
        }
        if (data.length > VisionConstants.MAX_BYTES) {
            throw new VisionException(VisionConstants.ERR_TOO_LARGE,
                    "图片超过大小上限 " + (VisionConstants.MAX_BYTES / 1024 / 1024) + "MB");
        }
        if (VisionImageType.looksLikeSvgOrXml(data)) {
            throw new VisionException(VisionConstants.ERR_SVG_REJECTED, "不接受 SVG/XML 图片");
        }
        VisionImageType type = VisionImageType.detect(data);
        if (type == null) {
            throw new VisionException(VisionConstants.ERR_UNSUPPORTED_TYPE,
                    "仅支持 PNG/JPG/WebP 图片（按文件魔数校验）");
        }
        int width;
        int height;
        long estimated;
        switch (type) {
            case PNG -> {
                int[] dims = pngDimensions(data);
                width = dims[0];
                height = dims[1];
                estimated = pngDecodedEstimate(data, width, height);
            }
            case JPEG -> {
                int[] dims = jpegDimensions(data);
                width = dims[0];
                height = dims[1];
                estimated = (long) width * height * 3L;
            }
            case WEBP -> {
                int[] dims = webpDimensions(data);
                width = dims[0];
                height = dims[1];
                estimated = (long) width * height * 4L;
            }
            default -> throw new VisionException(VisionConstants.ERR_UNSUPPORTED_TYPE, "不支持的图片格式");
        }
        validateDimensions(width, height, estimated);
        return new ImageInfo(type, width, height, estimated);
    }

    public static void validateDimensions(int width, int height, long estimatedDecodedBytes) {
        if (width <= 0 || height <= 0) {
            throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "图片尺寸非法");
        }
        long pixels = (long) width * (long) height;
        if (width > VisionConstants.MAX_DIMENSION || height > VisionConstants.MAX_DIMENSION
                || pixels > VisionConstants.MAX_PIXELS) {
            throw new VisionException(VisionConstants.ERR_TOO_MANY_PIXELS,
                    "图片像素超过上限（最大 " + VisionConstants.MAX_PIXELS + " 像素，单边 "
                            + VisionConstants.MAX_DIMENSION + "）");
        }
        if (estimatedDecodedBytes > VisionConstants.MAX_DECOMPRESSED_BYTES) {
            throw new VisionException(VisionConstants.ERR_TOO_MANY_PIXELS, "图片解压后体积超过上限");
        }
    }

    private static int[] pngDimensions(byte[] data) {
        if (data.length < 33 || data[12] != 'I' || data[13] != 'H' || data[14] != 'D' || data[15] != 'R') {
            throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "PNG 缺少 IHDR 块");
        }
        int width = readIntBE(data, 16);
        int height = readIntBE(data, 20);
        return new int[]{width, height};
    }

    private static long pngDecodedEstimate(byte[] data, int width, int height) {
        int bitDepth = data[24] & 0xFF;
        int colorType = data[25] & 0xFF;
        int channels = switch (colorType) {
            case 0 -> 1;
            case 2 -> 3;
            case 3 -> 1;
            case 4 -> 2;
            case 6 -> 4;
            default -> 4;
        };
        long rowBytes = ((long) width * channels * Math.max(bitDepth, 8) + 7L) / 8L;
        long raw = (rowBytes + 1L) * height;
        // 同时约束 IDAT 压缩比（防解压炸弹）：正常截图压缩比远低于 200x，异常高压缩直接拒绝
        long idatBytes = sumPngIdat(data);
        if (idatBytes > 0 && raw > 64L * 1024 * 1024 && raw / Math.max(1L, idatBytes) > 200L) {
            throw new VisionException(VisionConstants.ERR_TOO_MANY_PIXELS, "PNG 解压比异常，疑似解压炸弹");
        }
        return raw;
    }

    private static long sumPngIdat(byte[] data) {
        long total = 0;
        int pos = 8;
        while (pos + 12 <= data.length) {
            long length = readIntBE(data, pos) & 0xFFFFFFFFL;
            if (pos + 12 + length > data.length) {
                break;
            }
            if (data[pos + 4] == 'I' && data[pos + 5] == 'D' && data[pos + 6] == 'A' && data[pos + 7] == 'T') {
                total += length;
            }
            if (data[pos + 4] == 'I' && data[pos + 5] == 'E' && data[pos + 6] == 'N' && data[pos + 7] == 'D') {
                break;
            }
            pos += 12 + (int) length;
        }
        return total;
    }

    private static int[] jpegDimensions(byte[] data) {
        int pos = 2;
        while (pos + 4 <= data.length) {
            if ((data[pos] & 0xFF) != 0xFF) {
                pos++;
                continue;
            }
            int marker = data[pos + 1] & 0xFF;
            if (marker == 0xD8 || marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7)) {
                pos += 2;
                continue;
            }
            if (marker == 0xD9 || marker == 0xDA) {
                break;
            }
            if (pos + 4 > data.length) {
                break;
            }
            int length = readUnsignedShortBE(data, pos + 2);
            if (length < 2) {
                break;
            }
            boolean sof = (marker >= 0xC0 && marker <= 0xC3) || (marker >= 0xC5 && marker <= 0xC7)
                    || (marker >= 0xC9 && marker <= 0xCB) || (marker >= 0xCD && marker <= 0xCF);
            if (sof && pos + 9 <= data.length) {
                int height = readUnsignedShortBE(data, pos + 5);
                int width = readUnsignedShortBE(data, pos + 7);
                return new int[]{width, height};
            }
            pos += 2 + length;
        }
        throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "JPEG 缺少 SOF 尺寸信息");
    }

    private static int[] webpDimensions(byte[] data) {
        if (data.length < 30) {
            throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "WebP 文件不完整");
        }
        String chunk = new String(data, 12, 4, StandardCharsets.US_ASCII).toUpperCase(Locale.ROOT);
        switch (chunk) {
            case "VP8X" -> {
                if (data.length < 30) {
                    throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "WebP VP8X 不完整");
                }
                int width = 1 + ((data[24] & 0xFF) | ((data[25] & 0xFF) << 8) | ((data[26] & 0xFF) << 16));
                int height = 1 + ((data[27] & 0xFF) | ((data[28] & 0xFF) << 8) | ((data[29] & 0xFF) << 16));
                return new int[]{width, height};
            }
            case "VP8 " -> {
                // frame tag 3 bytes + start code 3 bytes (9d 01 2a) + 2+2 dims
                if (data.length < 30) {
                    throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "WebP VP8 不完整");
                }
                int width = readUnsignedShortLE(data, 26) & 0x3FFF;
                int height = readUnsignedShortLE(data, 28) & 0x3FFF;
                return new int[]{width, height};
            }
            case "VP8L" -> {
                if (data.length < 25 || (data[20] & 0xFF) != 0x2F) {
                    throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "WebP VP8L 不完整");
                }
                int bits = (data[21] & 0xFF) | ((data[22] & 0xFF) << 8) | ((data[23] & 0xFF) << 16)
                        | ((data[24] & 0xFF) << 24);
                int width = (bits & 0x3FFF) + 1;
                int height = ((bits >> 14) & 0x3FFF) + 1;
                return new int[]{width, height};
            }
            default -> throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "不支持的 WebP 编码块");
        }
    }

    private static int readIntBE(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 24) | ((data[offset + 1] & 0xFF) << 16)
                | ((data[offset + 2] & 0xFF) << 8) | (data[offset + 3] & 0xFF);
    }

    private static int readUnsignedShortBE(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF);
    }

    private static int readUnsignedShortLE(byte[] data, int offset) {
        return (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8);
    }
}

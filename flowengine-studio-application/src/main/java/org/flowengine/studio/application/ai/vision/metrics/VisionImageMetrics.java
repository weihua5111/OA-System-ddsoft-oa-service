package org.flowengine.studio.application.ai.vision.metrics;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Locale;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP3：视觉 diff 图像指标（纯 JDK ImageIO，确定性，无第三方依赖）。
 * <ul>
 *   <li>{@link #ssim(byte[], byte[])}：灰度 SSIM（8×8 均匀窗口，标准常数 C1/C2），尺寸不一致时先把渲染图
 *       双线性缩放对齐参考图尺寸（口径在结果中标注 scaled/scaleFactor）；</li>
 *   <li>像素差比例（|luma 差| &gt; 24）与平均亮度差；</li>
 *   <li>区域采样：参考图 bbox 内最深像素色（文本色近似）与主色（容器/背景色近似），用于定点 patch。</li>
 * </ul>
 */
public final class VisionImageMetrics {

    private static final int WINDOW = 8;
    private static final double C1 = Math.pow(0.01 * 255d, 2);
    private static final double C2 = Math.pow(0.03 * 255d, 2);
    private static final int DIFF_THRESHOLD = 24;

    private VisionImageMetrics() {
    }

    public record SsimResult(
            double ssim,
            double pixelDiffRatio,
            double meanAbsLumaDiff,
            int width,
            int height,
            boolean scaled,
            double scaleFactor
    ) {
    }

    public static SsimResult ssim(byte[] referenceImage, byte[] renderedImage) {
        BufferedImage ref = decode(referenceImage);
        BufferedImage act = decode(renderedImage);
        if (ref == null) {
            throw new IllegalArgumentException("参考图无法解码");
        }
        if (act == null) {
            throw new IllegalArgumentException("渲染图无法解码");
        }
        int width = ref.getWidth();
        int height = ref.getHeight();
        boolean scaled = act.getWidth() != width || act.getHeight() != height;
        double scaleFactor = (double) width / (double) Math.max(1, act.getWidth());
        BufferedImage aligned = scaled ? resize(act, width, height) : act;
        double[] refLuma = luma(ref);
        double[] actLuma = luma(aligned);
        double totalSsim = 0d;
        long windows = 0;
        long diffPixels = 0;
        double sumAbs = 0d;
        long pixels = (long) width * height;
        for (int y = 0; y < height; y++) {
            int row = y * width;
            for (int x = 0; x < width; x++) {
                double d = Math.abs(refLuma[row + x] - actLuma[row + x]);
                sumAbs += d;
                if (d > DIFF_THRESHOLD) {
                    diffPixels++;
                }
            }
        }
        for (int y = 0; y + WINDOW <= height; y += WINDOW) {
            for (int x = 0; x + WINDOW <= width; x += WINDOW) {
                double s = windowSsim(refLuma, actLuma, width, x, y);
                totalSsim += s;
                windows++;
            }
        }
        double ssim = windows == 0 ? 0d : totalSsim / windows;
        double pixelDiffRatio = pixels == 0 ? 0d : (double) diffPixels / (double) pixels;
        double meanAbs = pixels == 0 ? 0d : sumAbs / (double) pixels;
        return new SsimResult(clamp(ssim, -1d, 1d), pixelDiffRatio, meanAbs, width, height, scaled, scaleFactor);
    }

    private static double windowSsim(double[] a, double[] b, int width, int x0, int y0) {
        double sumA = 0;
        double sumB = 0;
        for (int y = 0; y < WINDOW; y++) {
            int row = (y0 + y) * width + x0;
            for (int x = 0; x < WINDOW; x++) {
                sumA += a[row + x];
                sumB += b[row + x];
            }
        }
        int n = WINDOW * WINDOW;
        double meanA = sumA / n;
        double meanB = sumB / n;
        double varA = 0;
        double varB = 0;
        double cov = 0;
        for (int y = 0; y < WINDOW; y++) {
            int row = (y0 + y) * width + x0;
            for (int x = 0; x < WINDOW; x++) {
                double da = a[row + x] - meanA;
                double db = b[row + x] - meanB;
                varA += da * da;
                varB += db * db;
                cov += da * db;
            }
        }
        varA /= n;
        varB /= n;
        cov /= n;
        return ((2 * meanA * meanB + C1) * (2 * cov + C2))
                / ((meanA * meanA + meanB * meanB + C1) * (varA + varB + C2));
    }

    public static BufferedImage decode(byte[] imageBytes) {
        if (imageBytes == null || imageBytes.length == 0) {
            return null;
        }
        try {
            return ImageIO.read(new ByteArrayInputStream(imageBytes));
        } catch (Exception e) {
            return null;
        }
    }

    /** 返回 [width, height]，无法解码返回 null。 */
    public static int[] dimensions(byte[] imageBytes) {
        BufferedImage image = decode(imageBytes);
        return image == null ? null : new int[]{image.getWidth(), image.getHeight()};
    }

    public static BufferedImage resize(BufferedImage source, int width, int height) {
        BufferedImage target = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = target.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return target;
    }

    /** 灰度亮度数组（行优先，0..255）。 */
    public static double[] luma(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int[] argb = image.getRGB(0, 0, w, h, null, 0, w);
        double[] out = new double[w * h];
        for (int i = 0; i < argb.length; i++) {
            int rgb = argb[i];
            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;
            out[i] = 0.299 * r + 0.587 * g + 0.114 * b;
        }
        return out;
    }

    /**
     * 采样区域主色（量化 4bit/通道的众数），用于容器/背景色 patch；区域越界时自动裁剪。
     */
    public static String dominantColorHex(BufferedImage image, int x0, int y0, int x1, int y1) {
        if (image == null) {
            return null;
        }
        int left = Math.max(0, Math.min(x0, x1));
        int top = Math.max(0, Math.min(y0, y1));
        int right = Math.min(image.getWidth() - 1, Math.max(x0, x1));
        int bottom = Math.min(image.getHeight() - 1, Math.max(y0, y1));
        if (right < left || bottom < top) {
            return null;
        }
        int[] counts = new int[4096];
        int[] sums = new int[4096]; // 不用于精度恢复，仅众数代表色
        for (int y = top; y <= bottom; y++) {
            for (int x = left; x <= right; x++) {
                int rgb = image.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                int key = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
                counts[key]++;
                sums[key] = rgb & 0xFFFFFF;
            }
        }
        int bestKey = -1;
        int bestCount = -1;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > bestCount) {
                bestCount = counts[i];
                bestKey = i;
            }
        }
        if (bestKey < 0) {
            return null;
        }
        int r = ((bestKey >> 8) & 0xF) * 17;
        int g = ((bestKey >> 4) & 0xF) * 17;
        int b = (bestKey & 0xF) * 17;
        return String.format(Locale.ROOT, "#%02x%02x%02x", r, g, b);
    }

    /**
     * 采样区域最深像素色（文本颜色近似）；忽略极少数孤立的暗噪点：取最暗 5% 分位均值。
     */
    public static String darkestColorHex(BufferedImage image, int x0, int y0, int x1, int y1) {
        if (image == null) {
            return null;
        }
        int left = Math.max(0, Math.min(x0, x1));
        int top = Math.max(0, Math.min(y0, y1));
        int right = Math.min(image.getWidth() - 1, Math.max(x0, x1));
        int bottom = Math.min(image.getHeight() - 1, Math.max(y0, y1));
        if (right < left || bottom < top) {
            return null;
        }
        int w = right - left + 1;
        int h = bottom - top + 1;
        int sampleStep = Math.max(1, Math.min(2, Math.min(w, h) / 24));
        java.util.List<int[]> dark = new java.util.ArrayList<>();
        for (int y = top; y <= bottom; y += sampleStep) {
            for (int x = left; x <= right; x += sampleStep) {
                int rgb = image.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                int l = (int) Math.round(0.299 * r + 0.587 * g + 0.114 * b);
                dark.add(new int[]{l, r, g, b});
            }
        }
        if (dark.isEmpty()) {
            return null;
        }
        dark.sort((p, q) -> Integer.compare(p[0], q[0]));
        int take = Math.max(1, dark.size() / 20);
        long sr = 0;
        long sg = 0;
        long sb = 0;
        for (int i = 0; i < take; i++) {
            int[] p = dark.get(i);
            sr += p[1];
            sg += p[2];
            sb += p[3];
        }
        return String.format(Locale.ROOT, "#%02x%02x%02x",
                (int) (sr / take), (int) (sg / take), (int) (sb / take));
    }

    /** 判断两种 hex 颜色的欧氏距离是否超过阈值（用于避免无意义 patch）。 */
    public static double colorDistance(String hexA, String hexB) {
        if (hexA == null || hexB == null) {
            return Double.MAX_VALUE;
        }
        try {
            int[] a = parseHex(hexA);
            int[] b = parseHex(hexB);
            double dr = a[0] - b[0];
            double dg = a[1] - b[1];
            double db = a[2] - b[2];
            return Math.sqrt(dr * dr + dg * dg + db * db);
        } catch (RuntimeException e) {
            return Double.MAX_VALUE;
        }
    }

    private static int[] parseHex(String hex) {
        String v = hex.trim();
        if (v.startsWith("#")) {
            v = v.substring(1);
        }
        if (v.length() == 3) {
            v = "" + v.charAt(0) + v.charAt(0) + v.charAt(1) + v.charAt(1) + v.charAt(2) + v.charAt(2);
        }
        int rgb = Integer.parseInt(v, 16);
        return new int[]{(rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF};
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}

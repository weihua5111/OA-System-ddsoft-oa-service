package org.flowengine.studio.application.ai.vision.sir;

import org.flowengine.studio.application.ai.vision.VisionConstants;
import org.flowengine.studio.application.ai.vision.VisionException;
import org.flowengine.studio.application.ai.vision.upload.VisionImageType;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

/**
 * 20261227-chenweihua STUDIO-AI-21：长图/整页分块切片（按纵轴切分并转 PNG 供 VLM 识别）。
 */
public final class VisionImageSlicer {

    private VisionImageSlicer() {
    }

    public static boolean canSlice(VisionImageType type) {
        return type == VisionImageType.PNG || type == VisionImageType.JPEG;
    }

    public static byte[] sliceToPng(byte[] original, int yStart, int yEnd, boolean fullImage) {
        if (fullImage) {
            return original;
        }
        try {
            ImageIO.setUseCache(false);
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(original));
            if (image == null) {
                throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "分块解码失败");
            }
            int height = Math.max(1, Math.min(image.getHeight(), yEnd) - Math.max(0, yStart));
            BufferedImage sub = image.getSubimage(0, Math.max(0, yStart), image.getWidth(), height);
            BufferedImage copy = new BufferedImage(sub.getWidth(), sub.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = copy.createGraphics();
            try {
                g.drawImage(sub, 0, 0, null);
            } finally {
                g.dispose();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(copy, "png", out);
            return out.toByteArray();
        } catch (VisionException e) {
            throw e;
        } catch (Exception e) {
            throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "长图分块失败: " + e.getMessage(), e);
        }
    }
}

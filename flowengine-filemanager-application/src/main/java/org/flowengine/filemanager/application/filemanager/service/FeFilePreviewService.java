package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.img.ImgUtil;
import cn.hutool.core.io.FileUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFilePreviewCacheMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFilePreviewCachePO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;

/**
 * 20260401-文件预览服务
 * 实现：图片预览、PDF预览、缩略图生成、预览缓存
 * 对应oa-jees…系统：FilePreviewService
 */
@Slf4j
@Service
public class FeFilePreviewService {
    
    private final FeFilePreviewCacheMapper cacheMapper;

    /** 预览缓存目录 */
    @Value("${flowengine.preview.cache-dir:/tmp/flowengine/preview}")
    private String cacheDir;

    public FeFilePreviewService(FeFilePreviewCacheMapper cacheMapper) {
        this.cacheMapper = cacheMapper;
    }

    /** 缩略图最大宽度 */
    private static final int THUMBNAIL_MAX_WIDTH = 200;
    /** 缩略图最大高度 */
    private static final int THUMBNAIL_MAX_HEIGHT = 150;
    /** PDF预览最大页数 */
    private static final int PDF_PREVIEW_MAX_PAGES = 5;

    /**
     * 20260401-生成文件预览
     * @param filePath 文件物理路径
     * @param fileType 文件类型
     * @param fileSuffix 文件后缀
     * @return 预览结果
     */
    public PreviewResult generatePreview(String filePath, String fileType, String fileSuffix) {
        if (filePath == null || !Files.exists(Paths.get(filePath))) {
            return PreviewResult.fail("文件不存在");
        }

        try {
            return switch (fileType.toLowerCase()) {
                case "image" -> generateImagePreview(filePath, fileSuffix);
                case "pdf" -> generatePdfPreview(filePath);
                case "word", "excel", "ppt" -> generateOfficePreview(filePath, fileSuffix);
                default -> PreviewResult.fail("不支持预览的类型: " + fileType);
            };
        } catch (Exception e) {
            log.error("生成预览失败: filePath={}, fileType={}", filePath, fileType, e);
            return PreviewResult.fail("预览生成失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-生成图片预览
     */
    private PreviewResult generateImagePreview(String filePath, String fileSuffix) {
        try {
            // 检查缓存
            FeFilePreviewCachePO cache = getPreviewCache(filePath, fileSuffix, null);
            if (cache != null) {
                return PreviewResult.success(cache.getCachePath(), "image");
            }

            // 生成缩略图
            String thumbnailPath = generateThumbnail(filePath, fileSuffix);
            if (thumbnailPath == null) {
                return PreviewResult.fail("缩略图生成失败");
            }

            return PreviewResult.success(thumbnailPath, "image");
        } catch (Exception e) {
            log.error("生成图片预览失败: {}", filePath, e);
            return PreviewResult.fail("图片预览失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-生成PDF预览
     */
    private PreviewResult generatePdfPreview(String filePath) {
        try {
            // 检查缓存
            FeFilePreviewCachePO cache = getPreviewCache(filePath, "pdf", null);
            if (cache != null) {
                return PreviewResult.success(cache.getCachePath(), "pdf");
            }

            // PDF直接返回文件路径
            return PreviewResult.success(filePath, "pdf");
        } catch (Exception e) {
            log.error("生成PDF预览失败: {}", filePath, e);
            return PreviewResult.fail("PDF预览失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-生成Office文件预览（需要转换）
     */
    private PreviewResult generateOfficePreview(String filePath, String fileSuffix) {
        try {
            // Office文件需要转换为PDF或图片
            // 简化实现，实际需要调用LibreOffice或其他转换工具
            String previewPath = convertOfficeToPdf(filePath, fileSuffix);
            if (previewPath == null) {
                return PreviewResult.fail("Office文件预览转换失败");
            }
            return PreviewResult.success(previewPath, "pdf");
        } catch (Exception e) {
            log.error("生成Office预览失败: {}", filePath, e);
            return PreviewResult.fail("Office预览失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-生成缩略图
     */
    public String generateThumbnail(String filePath, String fileSuffix) {
        try {
            String suffix = fileSuffix.toLowerCase();
            if (!isImageFile(suffix)) {
                return generateIconThumbnail(suffix);
            }

            // 图片缩略图
            File srcFile = new File(filePath);
            BufferedImage srcImage = ImageIO.read(srcFile);
            if (srcImage == null) {
                return generateIconThumbnail(suffix);
            }

            int srcWidth = srcImage.getWidth();
            int srcHeight = srcImage.getHeight();

            // 计算缩放比例
            double scale = Math.min((double) THUMBNAIL_MAX_WIDTH / srcWidth, (double) THUMBNAIL_MAX_HEIGHT / srcHeight);
            if (scale >= 1) {
                return filePath; // 不需要缩放
            }

            int newWidth = (int) (srcWidth * scale);
            int newHeight = (int) (srcHeight * scale);

            BufferedImage thumbnail = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = thumbnail.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d.drawImage(srcImage.getScaledInstance(newWidth, newHeight, Image.SCALE_SMOOTH), 0, 0, null);
            g2d.dispose();

            // 保存缩略图
            String thumbnailDir = cacheDir + "/thumbnail/" + getDatePath();
            Files.createDirectories(Paths.get(thumbnailDir));
            String thumbnailFile = thumbnailDir + "/" + generateFileName(filePath) + "_thumb.jpg";
            ImageIO.write(thumbnail, "jpg", new File(thumbnailFile));

            return thumbnailFile;
        } catch (Exception e) {
            log.error("生成缩略图失败: {}", filePath, e);
            return null;
        }
    }

    /**
     * 20260401-生成文件图标缩略图
     */
    private String generateIconThumbnail(String fileSuffix) {
        try {
            String iconDir = cacheDir + "/icon/" + fileSuffix;
            Files.createDirectories(Paths.get(iconDir));
            String iconFile = iconDir + "/" + fileSuffix + ".png";
            File file = new File(iconFile);
            if (file.exists()) {
                return iconFile;
            }

            // 创建图标
            BufferedImage icon = new BufferedImage(THUMBNAIL_MAX_WIDTH, THUMBNAIL_MAX_HEIGHT, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = icon.createGraphics();
            g2d.setColor(new Color(240, 240, 240));
            g2d.fillRect(0, 0, THUMBNAIL_MAX_WIDTH, THUMBNAIL_MAX_HEIGHT);
            g2d.setColor(Color.DARK_GRAY);
            g2d.setFont(new Font("Arial", Font.BOLD, 24));
            String ext = fileSuffix.toUpperCase();
            if (ext.length() > 4) {
                ext = ext.substring(0, 4);
            }
            FontMetrics fm = g2d.getFontMetrics();
            int textWidth = fm.stringWidth(ext);
            g2d.drawString(ext, (THUMBNAIL_MAX_WIDTH - textWidth) / 2, THUMBNAIL_MAX_HEIGHT / 2 + 8);
            g2d.dispose();
            ImageIO.write(icon, "png", file);
            return iconFile;
        } catch (Exception e) {
            log.error("生成图标缩略图失败: suffix={}", fileSuffix, e);
            return null;
        }
    }

    /**
     * 20260401-Office文件转PDF
     */
    public String convertOfficeToPdf(String filePath, String fileSuffix) {
        try {
            String suffix = fileSuffix.toLowerCase();
            if (suffix.equals("pdf")) {
                return filePath;
            }

            // 检查缓存
            FeFilePreviewCachePO cache = getPreviewCache(filePath, suffix, null);
            if (cache != null) {
                return cache.getCachePath();
            }

            // 简化实现：实际需要调用LibreOffice命令
            // libreoffice --headless --convert-to pdf --outdir <output_dir> <file>
            log.warn("Office转PDF功能需要配置LibreOffice或其他转换工具");
            return null;
        } catch (Exception e) {
            log.error("Office转PDF失败: {}", filePath, e);
            return null;
        }
    }

    /**
     * 20260401-获取预览缓存
     */
    private FeFilePreviewCachePO getPreviewCache(String filePath, String fileSuffix, String pageRange) {
        try {
            String fileHash = calculateFileHash(filePath);
            return cacheMapper.selectByFileAndHash(filePath, fileHash);
        } catch (Exception e) {
            log.error("查询预览缓存失败: {}", filePath, e);
            return null;
        }
    }

    /**
     * 20260401-保存预览缓存
     */
    public void savePreviewCache(String filePath, String cachePath, String fileSuffix, String pageRange) {
        try {
            String fileHash = calculateFileHash(filePath);
            FeFilePreviewCachePO cache = new FeFilePreviewCachePO();
            cache.setFileId(0L); // 简化
            cache.setSourceSuffix(fileSuffix);
            cache.setCachePath(cachePath);
            cache.setSourceHash(fileHash);
            cache.setPageRange(pageRange);
            cache.setHitCount(0);
            cache.setCreateTime(LocalDateTime.now());
            cacheMapper.insert(cache);
        } catch (Exception e) {
            log.error("保存预览缓存失败: {}", filePath, e);
        }
    }

    /**
     * 20260401-计算文件MD5
     */
    private String calculateFileHash(String filePath) {
        try {
            File file = new File(filePath);
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] bytes = Files.readAllBytes(file.toPath());
            byte[] digest = md.digest(bytes);
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            log.error("计算文件哈希失败: {}", filePath, e);
            return filePath;
        }
    }

    /**
     * 20260401-获取文件MIME类型
     */
    public String getMimeType(String fileSuffix) {
        return switch (fileSuffix.toLowerCase()) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "bmp" -> "image/bmp";
            case "webp" -> "image/webp";
            case "svg" -> "image/svg+xml";
            case "pdf" -> "application/pdf";
            case "doc", "docx" -> "application/msword";
            case "xls", "xlsx" -> "application/vnd.ms-excel";
            case "ppt", "pptx" -> "application/vnd.ms-powerpoint";
            case "txt" -> "text/plain";
            default -> "application/octet-stream";
        };
    }

    /**
     * 20260401-生成预览Token（用于安全访问）
     * @param fileId 文件ID
     * @param tokenSecret Token密钥
     * @return 预览Token
     */
    public String generatePreviewToken(Long fileId, String tokenSecret) {
        try {
            String data = fileId + ":" + System.currentTimeMillis();
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((data + tokenSecret).getBytes());
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            log.error("生成预览Token失败: fileId={}", fileId, e);
            return null;
        }
    }

    /**
     * 20260401-获取预览文件路径（需要Token验证）
     * @param fileId 文件ID
     * @param previewToken 预览Token
     * @return 预览文件路径
     */
    public String getPreviewFile(Long fileId, String previewToken) {
        // 简化实现：根据fileId查询文件路径并验证Token
        log.info("获取预览文件: fileId={}", fileId);
        return null;
    }

    /**
     * 20260401-获取预览文件Content-Type
     * @param fileId 文件ID
     * @return Content-Type
     */
    public String getPreviewContentType(Long fileId) {
        // 简化实现：需要根据fileId查询文件后缀
        log.info("获取预览Content-Type: fileId={}", fileId);
        return "application/octet-stream";
    }

    /**
     * 20260401-检查文件是否支持预览
     * @param fileId 文件ID
     * @return 是否支持预览
     */
    public boolean isPreviewSupported(Long fileId) {
        // 简化实现：需要根据fileId查询文件类型
        log.info("检查预览支持: fileId={}", fileId);
        return false;
    }

    /**
     * 20260401-检查是否为图片文件
     */
    private boolean isImageFile(String suffix) {
        return switch (suffix.toLowerCase()) {
            case "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> true;
            default -> false;
        };
    }

    /**
     * 20260401-获取日期路径
     */
    private String getDatePath() {
        return java.time.LocalDate.now().toString().replace("-", "/");
    }

    /**
     * 20260401-生成文件名
     */
    private String generateFileName(String filePath) {
        String name = Paths.get(filePath).getFileName().toString();
        int dotIndex = name.lastIndexOf('.');
        return dotIndex > 0 ? name.substring(0, dotIndex) : name;
    }

    /**
     * 20260401-清理过期缓存（别名方法，供定时任务调用）
     */
    public int cleanupExpiredCache() {
        try {
            int count = cacheMapper.deleteExpired();

            File cacheDirFile = new File(cacheDir);
            LocalDateTime expireTime = LocalDateTime.now().minusDays(7);
            if (cacheDirFile.exists()) {
                cleanDirectory(cacheDirFile, expireTime);
            }

            log.info("清理过期预览缓存: {}条", count);
            return count;
        } catch (Exception e) {
            log.error("清理过期缓存失败", e);
            return 0;
        }
    }

    /**
     * 20260401-清理过期缓存
     */
    public void cleanExpiredCache() {
        try {
            cacheMapper.deleteExpired();

            // 清理缓存目录中的过期文件
            File cacheDirFile = new File(cacheDir);
            LocalDateTime expireTime = LocalDateTime.now().minusDays(7);
            if (cacheDirFile.exists()) {
                cleanDirectory(cacheDirFile, expireTime);
            }
        } catch (Exception e) {
            log.error("清理过期缓存失败", e);
        }
    }

    /**
     * 20260401-清理目录中的过期文件
     */
    private void cleanDirectory(File dir, LocalDateTime expireTime) {
        File[] files = dir.listFiles();
        if (files == null) return;

        for (File file : files) {
            if (file.isDirectory()) {
                cleanDirectory(file, expireTime);
                if (file.lastModified() < System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000) {
                    file.delete();
                }
            } else if (file.lastModified() < System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000) {
                file.delete();
            }
        }
    }

    /**
     * 20260401-预览结果
     */
    public static class PreviewResult {
        private boolean success;
        private String path;
        private String type;
        private String message;

        public static PreviewResult success(String path, String type) {
            PreviewResult result = new PreviewResult();
            result.success = true;
            result.path = path;
            result.type = type;
            return result;
        }

        public static PreviewResult fail(String message) {
            PreviewResult result = new PreviewResult();
            result.success = false;
            result.message = message;
            return result;
        }

        public boolean isSuccess() { return success; }
        public String getPath() { return path; }
        public String getType() { return type; }
        public String getMessage() { return message; }
    }
}

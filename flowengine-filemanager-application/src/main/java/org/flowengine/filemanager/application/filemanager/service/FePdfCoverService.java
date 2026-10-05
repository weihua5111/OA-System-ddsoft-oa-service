package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.application.filemanager.dto.FePdfCoverResultDTO;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * 20260408-PDF封面生成服务
 * 使用Apache PDFBox渲染PDF第一页为封面图
 *
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 * 20260909-chenweihua-统一异常处理：使用ServiceException替代RuntimeException
 * @author weihua
 */
@Slf4j
@Service
public class FePdfCoverService {

    private final FileManagerRepository fileManagerRepository;
    /** 20261005-chenweihua：文件存储端口，替代直接落盘的 FileStorageUtils */
    private final FileStorage fileStorage;

    private static final int DEFAULT_COVER_WIDTH = 190;
    private static final int DEFAULT_COVER_HEIGHT = 229;
    private static final int MAX_COVER_SIZE = 15 * 1024;

    public FePdfCoverService(FileManagerRepository fileManagerRepository, FileStorage fileStorage) {
        this.fileManagerRepository = fileManagerRepository;
        this.fileStorage = fileStorage;
    }

    /**
     * 20260904-生成单个PDF封面
     *
     * @param fileId 文件ID
     * @param coverWidth 封面宽度
     * @param coverHeight 封面高度
     * @param quality 封面质量
     * @param dpi DPI分辨率
     * @return 封面生成结果
     */
    @Transactional(rollbackFor = Exception.class)
    public FePdfCoverResultDTO generateCover(Long fileId, Integer coverWidth, Integer coverHeight,
                                            Float quality, Integer dpi) {
        int width = coverWidth != null ? coverWidth : DEFAULT_COVER_WIDTH;
        int height = coverHeight != null ? coverHeight : DEFAULT_COVER_HEIGHT;
        float q = quality != null ? quality : 0.85f;
        int d = dpi != null ? dpi : 72;

        var fileRecord = fileManagerRepository.findById(fileId);
        if (fileRecord.isEmpty()) {
            return FePdfCoverResultDTO.failure(fileId, null, "文件不存在");
        }

        var fileLibrary = fileRecord.get();
        String fileName = fileLibrary.getFileName();
        String fileHref = fileLibrary.getFileHref();
        String filePath = fileLibrary.getFilePath();

        if (fileHref == null && filePath == null) {
            return FePdfCoverResultDTO.failure(fileId, fileName, "文件路径为空");
        }

        if (!fileName.toLowerCase().endsWith(".pdf")) {
            return FePdfCoverResultDTO.failure(fileId, fileName, "不是PDF文件");
        }

        try {
            String pdfPath = resolveFilePath(fileHref, filePath);
            if (pdfPath == null) {
                return FePdfCoverResultDTO.failure(fileId, fileName, "文件不存在");
            }

            File pdfFile = new File(pdfPath);
            String coverPath = renderPdfToImage(pdfFile, width, height, q, d);

            String coverUrl = convertPathToUrl(coverPath);
            updateFileCoverUrl(fileId, coverUrl, coverPath);

            log.info("PDF封面生成成功: fileId={}, coverUrl={}", fileId, coverUrl);
            return FePdfCoverResultDTO.success(fileId, fileName, coverUrl, coverPath);

        } catch (Exception e) {
            log.error("PDF封面生成失败: fileId={}", fileId, e);
            return FePdfCoverResultDTO.failure(fileId, fileName, "生成失败: " + e.getMessage());
        }
    }

    /**
     * 批量生成PDF封面
     *
     * @param fileIds 文件ID列表
     * @param coverWidth 封面宽度
     * @param coverHeight 封面高度
     * @param quality 封面质量
     * @param dpi DPI分辨率
     * @return 封面生成结果列表
     */
    public java.util.List<FePdfCoverResultDTO> batchGenerateCovers(java.util.List<Long> fileIds, Integer coverWidth,
                                                          Integer coverHeight, Float quality, Integer dpi) {
        if (fileIds == null || fileIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<FePdfCoverResultDTO> results = new ArrayList<>();
        for (Long fileId : fileIds) {
            FePdfCoverResultDTO result = generateCover(fileId, coverWidth, coverHeight, quality, dpi);
            results.add(result);
        }
        return results;
    }

    /**
     * 异步生成封面
     */
    @Async
    public CompletableFuture<FePdfCoverResultDTO> generateCoverAsync(Long fileId, Integer coverWidth,
                                                                     Integer coverHeight, Float quality, Integer dpi) {
        return CompletableFuture.completedFuture(generateCover(fileId, coverWidth, coverHeight, quality, dpi));
    }

    /**
     * 渲染PDF第一页为图片
     */
    private String renderPdfToImage(File pdfFile, int targetWidth, int targetHeight,
                                   float quality, int dpi) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdfFile)) {
            if (document.getNumberOfPages() == 0) {
                throw new ServiceException("PDF文件页数为0");
            }

            PDFRenderer renderer = new PDFRenderer(document);
            BufferedImage originalImage = renderer.renderImageWithDPI(0, dpi);

            BufferedImage thumbnail = resizeImage(originalImage, targetWidth, targetHeight);

            // 20261005-chenweihua：封面落盘改走存储端口，按 pdf 模块 + 年月分类（对应原 MODULE_PDF）
            String saveDir = fileStorage.ensureDirectory("pdf");
            String coverFileName = pdfFile.getName().replace(".pdf", "_cover.jpg")
                    .replace(".PDF", "_cover.jpg");
            String coverFullPath = saveDir + coverFileName;

            saveWithSizeLimit(thumbnail, coverFullPath, MAX_COVER_SIZE, quality);

            return coverFullPath;
        }
    }

    /**
     * 压缩保存图片，确保文件大小不超过限制
     * 20261005-chenweihua：输出改走存储端口 writeBytes，去掉直接的 FileOutputStream
     */
    private void saveWithSizeLimit(BufferedImage image, String coverFullPath, int maxSize, float initialQuality) throws Exception {
        float q = initialQuality;
        byte[] imageBytes;

        do {
            imageBytes = compressImage(image, q);
            q -= 0.1f;
        } while (imageBytes.length > maxSize && q > 0.1f);

        if (imageBytes.length > maxSize) {
            BufferedImage smaller = resizeImage(image, DEFAULT_COVER_WIDTH * 2 / 3, DEFAULT_COVER_HEIGHT * 2 / 3);
            imageBytes = compressImage(smaller, 0.7f);
        }

        fileStorage.writeBytes(imageBytes, coverFullPath);

        log.info("封面图大小: {} KB", imageBytes.length / 1024);
    }

    /**
     * 压缩图片
     */
    private byte[] compressImage(BufferedImage image, float quality) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        if (!writers.hasNext()) {
            throw new ServiceException("不支持JPEG格式");
        }

        ImageWriter writer = writers.next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(baos)) {
            writer.setOutput(ios);

            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);

            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }

        return baos.toByteArray();
    }

    /**
     * 缩放图片，保持比例并居中裁剪
     */
    private BufferedImage resizeImage(BufferedImage original, int targetWidth, int targetHeight) {
        double scaleX = (double) targetWidth / original.getWidth();
        double scaleY = (double) targetHeight / original.getHeight();
        double scale = Math.max(scaleX, scaleY);

        int scaledWidth = (int) Math.ceil(original.getWidth() * scale);
        int scaledHeight = (int) Math.ceil(original.getHeight() * scale);

        BufferedImage output = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = output.createGraphics();

        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, targetWidth, targetHeight);

        int x = (targetWidth - scaledWidth) / 2;
        int y = 0;

        g.drawImage(original, x, y, scaledWidth, scaledHeight, null);
        g.dispose();

        return output;
    }

    /**
     * 解析文件路径
     * 20261005-chenweihua：判存走存储端口，基线改用 fileStorage.basePath()
     */
    private String resolveFilePath(String fileHref, String filePath) {
        if (filePath != null && !filePath.isEmpty() && fileStorage.exists(filePath)) {
            return filePath;
        }

        if (fileHref != null && !fileHref.isEmpty()) {
            // 尝试作为绝对路径
            if (fileStorage.exists(fileHref)) {
                return fileHref;
            }

            // 尝试拼接基础路径
            String fullPath = fileStorage.join(fileStorage.basePath(), fileHref);
            if (fileStorage.exists(fullPath)) {
                return fullPath;
            }
        }

        return null;
    }

    /**
     * 将文件路径转换为URL
     * 20261005-chenweihua：基线改用 fileStorage.basePath()
     */
    private String convertPathToUrl(String absolutePath) {
        if (absolutePath == null) return null;
        String basePath = fileStorage.basePath();
        if (absolutePath.startsWith(basePath)) {
            String relativePath = absolutePath.substring(basePath.length());
            return "/" + relativePath.replace("\\", "/");
        }
        return "/pdf/" + new File(absolutePath).getName();
    }

    /**
     * 20260904-更新文件的封面URL
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：封面写入 FileLibrary.cover，仓储映射到 cover_url
     */
    private void updateFileCoverUrl(Long fileId, String coverUrl, String coverPath) {
        var fileRecord = fileManagerRepository.findById(fileId);
        if (fileRecord.isEmpty()) {
            return;
        }
        FileLibrary fileLibrary = fileRecord.get();
        fileLibrary.setCover(coverUrl);
        fileLibrary.setUpdateTime(java.time.LocalDateTime.now());
        fileManagerRepository.update(fileLibrary);
        log.info("封面URL更新: fileId={}, coverUrl={}, coverPath={}", fileId, coverUrl, coverPath);
    }
}

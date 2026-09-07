package org.flowengine.filemanager.application.filemanager.preview;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 预览兜底服务
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：当kkFileView预览失败时，提供前端预览配置作为兜底方案
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PreviewFallbackService {

    private final FileManagerRepository fileManagerRepository;

    /**
     * 获取前端兜底配置
     * 
     * @param fileId 文件ID
     * @return 兜底配置
     */
    public FilePreviewService.FallbackConfig getFallbackConfig(Long fileId) {
        // 查询文件信息
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            throw new RuntimeException("文件不存在: " + fileId);
        }

        var fileLibrary = file.get();
        String fileSuffix = fileLibrary.getFileSuffix();
        String fileHref = fileLibrary.getFileHref();

        // 根据文件类型返回不同的兜底配置
        FilePreviewService.FallbackConfig config = new FilePreviewService.FallbackConfig();
        
        if (isOfficeFile(fileSuffix)) {
            // Office文件使用OnlyOffice预览
            config.setMode("view");
            config.setPreviewType("onlyoffice");
            Map<String, Object> options = new HashMap<>();
            options.put("fileUrl", fileHref);
            options.put("fileType", fileSuffix);
            config.setOptions(options);
        } else if (isPdfFile(fileSuffix)) {
            // PDF文件使用浏览器原生预览
            config.setMode("view");
            config.setPreviewType("native");
            Map<String, Object> options = new HashMap<>();
            options.put("fileUrl", fileHref);
            config.setOptions(options);
        } else if (isImageFile(fileSuffix)) {
            // 图片文件使用原生预览
            config.setMode("view");
            config.setPreviewType("image");
            Map<String, Object> options = new HashMap<>();
            options.put("fileUrl", fileHref);
            config.setOptions(options);
        } else {
            // 其他文件类型，提示下载
            config.setMode("download");
            config.setPreviewType("none");
            Map<String, Object> options = new HashMap<>();
            options.put("fileUrl", fileHref);
            config.setOptions(options);
        }

        return config;
    }

    /**
     * 判断是否为Office文件
     */
    private boolean isOfficeFile(String suffix) {
        if (suffix == null) return false;
        String s = suffix.toLowerCase();
        return s.equals("doc") || s.equals("docx") || s.equals("xls") || 
               s.equals("xlsx") || s.equals("ppt") || s.equals("pptx");
    }

    /**
     * 判断是否为PDF文件
     */
    private boolean isPdfFile(String suffix) {
        if (suffix == null) return false;
        return suffix.toLowerCase().equals("pdf");
    }

    /**
     * 判断是否为图片文件
     */
    private boolean isImageFile(String suffix) {
        if (suffix == null) return false;
        String s = suffix.toLowerCase();
        return s.equals("jpg") || s.equals("jpeg") || s.equals("png") || 
               s.equals("gif") || s.equals("bmp");
    }
}

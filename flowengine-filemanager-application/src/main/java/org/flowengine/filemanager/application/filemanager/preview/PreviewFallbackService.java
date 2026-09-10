package org.flowengine.filemanager.application.filemanager.preview;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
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
 * 20260909-chenweihua-统一异常处理：使用ServiceException替代ServiceException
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
            throw new ServiceException("文件不存在: " + fileId);
        }

        var fileLibrary = file.get();
        String fileHref = fileLibrary.getFileHref();
        String fileSuffix = fileLibrary.getFileSuffix();
        String fileName = fileLibrary.getFileName();

        // 根据文件类型返回前端预览配置
        FilePreviewService.FallbackConfig config = new FilePreviewService.FallbackConfig();
        config.setMode("view");
        
        // 判断前端预览类型
        String previewType = determinePreviewType(fileSuffix, fileName);
        config.setPreviewType(previewType);
        
        Map<String, Object> options = new HashMap<>();
        options.put("fileUrl", fileHref);
        options.put("fileId", fileId);
        options.put("fileName", fileName);
        options.put("fileSuffix", fileSuffix);
        config.setOptions(options);

        return config;
    }

    /**
     * 根据文件后缀名确定前端预览类型
     * 
     * @param fileSuffix 文件后缀
     * @param fileName 文件名
     * @return 预览类型
     */
    private String determinePreviewType(String fileSuffix, String fileName) {
        if (fileSuffix == null) {
            fileSuffix = "";
        }
        
        String suffix = fileSuffix.toLowerCase();
        
        // 图片类型
        if (suffix.matches("jpg|jpeg|png|gif|bmp|webp|svg")) {
            return "image";
        }
        
        // PDF类型
        if (suffix.equals("pdf")) {
            return "pdf";
        }
        
        // Office文档类型 - 前端可以预览，返回office
        if (suffix.matches("doc|docx|xls|xlsx|ppt|pptx")) {
            return "office";
        }
        
        // 文本类型
        if (suffix.matches("txt|md|json|xml|html|css|js|ts|java|py|c|cpp|h|go|rs|sql|sh|bat|yml|yaml|ini|conf|log")) {
            return "text";
        }
        
        // 不支持的类型，返回download
        return "download";
    }
}

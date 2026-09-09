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

        // 所有文件都尝试使用kkFileView预览
        FilePreviewService.FallbackConfig config = new FilePreviewService.FallbackConfig();
        config.setMode("view");
        config.setPreviewType("kkfileview");
        Map<String, Object> options = new HashMap<>();
        options.put("fileUrl", fileHref);
        config.setOptions(options);

        return config;
    }
}

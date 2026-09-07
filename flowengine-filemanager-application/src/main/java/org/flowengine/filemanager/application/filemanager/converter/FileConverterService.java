package org.flowengine.filemanager.application.filemanager.converter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.config.KkFileViewProperties;
import org.springframework.stereotype.Service;

/**
 * 文件转换服务
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：判断转换策略，调用对应转换器
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileConverterService {

    private final KkFileViewProperties properties;
    private final ImmediateConverter immediateConverter;
    private final AsyncConverter asyncConverter;

    /**
     * 触发文件转换
     * 
     * @param fileId 文件ID
     * @param filePath 文件路径
     * @param fileSize 文件大小
     */
    public void triggerConversion(Long fileId, String filePath, Long fileSize) {
        if (!properties.isEnabled()) {
            log.info("kkFileView未启用，跳过转换");
            return;
        }

        if (shouldConvertImmediately(fileSize)) {
            log.info("立即转换: fileId={}, fileSize={}", fileId, fileSize);
            immediateConverter.convert(fileId, filePath);
        } else {
            log.info("异步转换: fileId={}, fileSize={}", fileId, fileSize);
            asyncConverter.schedule(fileId, filePath);
        }
    }

    /**
     * 判断是否应该立即转换
     * 
     * @param fileSize 文件大小
     * @return 是否立即转换
     */
    private boolean shouldConvertImmediately(Long fileSize) {
        if (!properties.getLoadControl().isEnabled()) {
            return true;
        }

        // 立即转换条件：文件小于阈值
        if (fileSize != null && fileSize < properties.getLoadControl().getImmediateFileSize()) {
            return true;
        }

        // 立即转换条件：超过最大转换文件大小
        if (fileSize != null && fileSize > properties.getConvert().getMaxFileSize()) {
            return false;
        }

        // 其他情况异步转换
        return false;
    }
}

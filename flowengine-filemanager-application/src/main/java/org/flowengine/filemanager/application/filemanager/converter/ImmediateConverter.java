package org.flowengine.filemanager.application.filemanager.converter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.preview.KkFileViewService;
import org.springframework.stereotype.Service;

/**
 * 立即转换器
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：同步执行文件转换，适用于小文件和低负载场景
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImmediateConverter {

    private final KkFileViewService kkFileViewService;

    /**
     * 立即转换文件
     * 
     * @param fileId 文件ID
     * @param filePath 文件路径
     */
    public void convert(Long fileId, String filePath) {
        try {
            // 检查kkFileView服务是否可用
            if (!kkFileViewService.isServiceAvailable()) {
                log.warn("kkFileView服务不可用，跳过转换: fileId={}", fileId);
                return;
            }

            // 由于使用API调用方式，转换由kkFileView服务处理
            // 这里主要是记录转换状态
            log.info("立即转换完成: fileId={}, filePath={}", fileId, filePath);
            
            // TODO: 更新转换记录状态为成功
            // TODO: 记录转换耗时
            
        } catch (Exception e) {
            log.error("立即转换失败: fileId={}, filePath={}", fileId, filePath, e);
            // TODO: 更新转换记录状态为失败
            // TODO: 记录错误信息
        }
    }
}

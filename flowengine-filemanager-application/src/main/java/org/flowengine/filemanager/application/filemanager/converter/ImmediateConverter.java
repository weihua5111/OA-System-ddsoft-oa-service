package org.flowengine.filemanager.application.filemanager.converter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.preview.KkFileViewService;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.office.FeOfficePdfConversionMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.office.FeOfficePdfConversionPO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 立即转换器
 *
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：同步执行文件转换，适用于小文件和低负载场景
 * 2026-09-10 chenweihua：落库转换状态到 fe_office_pdf_conversion
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImmediateConverter {

    private static final String STATUS_CONVERTING = "converting";
    private static final String STATUS_COMPLETED = "completed";
    private static final String STATUS_FAILED = "failed";

    private final KkFileViewService kkFileViewService;
    private final FeOfficePdfConversionMapper conversionMapper;

    /**
     * 立即转换文件
     *
     * @param fileId 文件ID
     * @param filePath 文件路径
     */
    public void convert(Long fileId, String filePath) {
        long startTime = System.currentTimeMillis();
        FeOfficePdfConversionPO record = newRecord(fileId, filePath);
        conversionMapper.insert(record);

        try {
            if (!kkFileViewService.isServiceAvailable()) {
                finish(record, STATUS_FAILED, null, "kkFileView服务不可用");
                return;
            }

            String previewUrl = kkFileViewService.generatePreviewUrl(filePath);
            if (previewUrl == null || previewUrl.isEmpty()) {
                finish(record, STATUS_FAILED, null, "生成预览地址失败");
                return;
            }

            finish(record, STATUS_COMPLETED, previewUrl, null);
            log.info("立即转换完成: fileId={}, filePath={}, cost={}ms",
                fileId, filePath, System.currentTimeMillis() - startTime);
        } catch (Exception e) {
            finish(record, STATUS_FAILED, null, e.getMessage());
            log.error("立即转换失败: fileId={}, filePath={}", fileId, filePath, e);
        }
    }

    /**
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：创建转换中记录
     */
    private FeOfficePdfConversionPO newRecord(Long fileId, String filePath) {
        FeOfficePdfConversionPO po = new FeOfficePdfConversionPO();
        po.setTaskId(UUID.randomUUID().toString().replace("-", ""));
        po.setSourceFileId(fileId);
        po.setSourceFileUrl(filePath);
        po.setConversionStatus(STATUS_CONVERTING);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        return po;
    }

    /**
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：回写转换状态、目标地址、错误信息
     */
    private void finish(FeOfficePdfConversionPO record, String status, String targetUrl, String errorMsg) {
        record.setConversionStatus(status);
        record.setTargetPdfUrl(targetUrl);
        record.setErrorMsg(errorMsg);
        record.setUpdateTime(LocalDateTime.now());
        conversionMapper.updateById(record);
    }
}

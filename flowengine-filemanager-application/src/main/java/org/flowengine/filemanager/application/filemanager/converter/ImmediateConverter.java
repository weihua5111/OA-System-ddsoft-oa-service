package org.flowengine.filemanager.application.filemanager.converter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.preview.KkFileViewService;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.OfficePdfConversion;
import org.flowengine.filemanager.domain.model.filemanager.repository.OfficePdfConversionRepository;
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
 * 2026-12-03：Mapper/PO 依赖改为 domain 端口，public 签名不变
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImmediateConverter {

    private static final String STATUS_CONVERTING = "converting";
    private static final String STATUS_COMPLETED = "completed";
    private static final String STATUS_FAILED = "failed";

    private final KkFileViewService kkFileViewService;
    private final OfficePdfConversionRepository conversionRepository;

    /**
     * 立即转换文件
     *
     * @param fileId 文件ID
     * @param filePath 文件路径
     */
    public void convert(Long fileId, String filePath) {
        long startTime = System.currentTimeMillis();
        OfficePdfConversion record = conversionRepository.create(newRecord(fileId, filePath));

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
    private OfficePdfConversion newRecord(Long fileId, String filePath) {
        return OfficePdfConversion.builder()
                .taskId(UUID.randomUUID().toString().replace("-", ""))
                .sourceFileId(fileId)
                .sourceFileUrl(filePath)
                .conversionStatus(STATUS_CONVERTING)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();
    }

    /**
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：回写转换状态、目标地址、错误信息
     */
    private void finish(OfficePdfConversion record, String status, String targetUrl, String errorMsg) {
        record.setConversionStatus(status);
        record.setTargetPdfUrl(targetUrl);
        record.setErrorMsg(errorMsg);
        record.setUpdateTime(LocalDateTime.now());
        conversionRepository.update(record);
    }
}

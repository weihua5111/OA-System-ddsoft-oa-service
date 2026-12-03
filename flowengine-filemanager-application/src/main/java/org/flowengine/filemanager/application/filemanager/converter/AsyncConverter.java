package org.flowengine.filemanager.application.filemanager.converter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.preview.KkFileViewService;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.OfficePdfConversion;
import org.flowengine.filemanager.domain.model.filemanager.repository.OfficePdfConversionRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 异步转换器
 *
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：异步执行文件转换，适用于大文件和高负载场景
 * 2026-09-10 chenweihua：落库转换状态到 fe_office_pdf_conversion
 * 2026-12-03：Mapper/PO 依赖改为 domain 端口，public 签名不变
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AsyncConverter {

    private static final String STATUS_CONVERTING = "converting";
    private static final String STATUS_COMPLETED = "completed";
    private static final String STATUS_FAILED = "failed";

    private final KkFileViewService kkFileViewService;
    private final OfficePdfConversionRepository conversionRepository;

    private final ConcurrentHashMap<Long, String> conversionQueue = new ConcurrentHashMap<>();
    private final AtomicInteger queueLength = new AtomicInteger(0);

    /**
     * 异步调度转换任务
     *
     * @param fileId 文件ID
     * @param filePath 文件路径
     */
    @Async
    public void schedule(Long fileId, String filePath) {
        try {
            conversionQueue.put(fileId, filePath);
            queueLength.incrementAndGet();
            log.info("异步转换任务已加入队列: fileId={}, queueLength={}", fileId, queueLength.get());
            doConvert(fileId, filePath);
        } catch (Exception e) {
            log.error("异步转换任务调度失败: fileId={}, filePath={}", fileId, filePath, e);
        } finally {
            conversionQueue.remove(fileId);
            queueLength.decrementAndGet();
        }
    }

    /**
     * 执行转换并回写状态
     *
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    private void doConvert(Long fileId, String filePath) {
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
            log.info("异步转换完成: fileId={}, filePath={}, cost={}ms",
                fileId, filePath, System.currentTimeMillis() - startTime);
        } catch (Exception e) {
            finish(record, STATUS_FAILED, null, e.getMessage());
            log.error("异步转换失败: fileId={}, filePath={}", fileId, filePath, e);
        }
    }

    /**
     * 开发时间：2026-09-10
     * 作者：chenweihua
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
     */
    private void finish(OfficePdfConversion record, String status, String targetUrl, String errorMsg) {
        record.setConversionStatus(status);
        record.setTargetPdfUrl(targetUrl);
        record.setErrorMsg(errorMsg);
        record.setUpdateTime(LocalDateTime.now());
        conversionRepository.update(record);
    }

    public int getQueueLength() {
        return queueLength.get();
    }
}

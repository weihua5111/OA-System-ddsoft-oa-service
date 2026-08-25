package org.flowengine.filemanager.application.filemanager.service.office;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.office.PdfConversionRequestDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.PdfConversionResultDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.PdfPageDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.PdfPreviewDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeConversionDTO.ConversionResultDTO;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;

import java.net.MalformedURLException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * 20260417-文件管理-PDF转换服务实现
 * 基于OnlyOffice的PDF转换功能
 */
@Slf4j
@Service
public class PdfConversionServiceImpl implements PdfConversionService {

    private final RedissonClient redissonClient;
    private final OfficeConversionService officeConversionService;
    private final ObjectMapper objectMapper;

    public PdfConversionServiceImpl(RedissonClient redissonClient,
                                   OfficeConversionService officeConversionService,
                                   ObjectMapper objectMapper) {
        this.redissonClient = redissonClient;
        this.officeConversionService = officeConversionService;
        this.objectMapper = objectMapper;
    }

    private static final String PREFIX_PDF_TASK = "filemanager:pdf:task:";
    private static final String STATUS_PENDING = "pending";
    private static final String STATUS_PROCESSING = "processing";
    private static final String STATUS_COMPLETED = "completed";
    private static final String STATUS_FAILED = "failed";

    @Override
    public PdfConversionResultDTO submitConversionTask(PdfConversionRequestDTO request) {
        String taskId = IdUtil.fastSimpleUUID();
        
        try {
            PdfConversionServiceImplFactory.getLog().info("提交PDF转换任务: taskId={}, fileUrl={}", taskId, request.getFileUrl());

            PdfTaskStatus status = new PdfTaskStatus();
            status.setTaskId(taskId);
            status.setStatus(STATUS_PENDING);
            status.setProgress(0);
            status.setSourceUrl(request.getFileUrl());
            status.setStartTime(LocalDateTime.now());
            saveTaskStatus(taskId, status);

            CompletableFuture.runAsync(() -> executePdfConversion(taskId, request));

            return PdfConversionResultDTO.builder()
                    .taskId(taskId)
                    .status(STATUS_PENDING)
                    .progress(0)
                    .build();

        } catch (Exception e) {
            PdfConversionServiceImplFactory.getLog().error("提交PDF转换任务失败", e);
            return PdfConversionResultDTO.builder()
                    .taskId(taskId)
                    .status(STATUS_FAILED)
                    .errorMsg(e.getMessage())
                    .build();
        }
    }

    @Override
    public PdfPreviewDTO getPdfPreviewInfo(String taskId) {
        PdfTaskStatus status = getTaskStatus(taskId);
        if (status == null) {
            return null;
        }

        return PdfPreviewDTO.builder()
                .taskId(taskId)
                .status(status.getStatus())
                .pageCount(status.getPageCount())
                .pdfUrl(status.getResultUrl())
                .fileSize(status.getFileSize())
                .build();
    }

    @Override
    public Resource getPdfResource(String taskId) {
        PdfTaskStatus status = getTaskStatus(taskId);
        if (status == null || StrUtil.isBlank(status.getResultUrl())) {
            return null;
        }

        try {
            Path path = Paths.get(status.getResultUrl());
            return new UrlResource(path.toUri());
        } catch (MalformedURLException e) {
            PdfConversionServiceImplFactory.getLog().error("获取PDF资源失败: taskId={}", taskId, e);
            return null;
        }
    }

    @Override
    public Integer getPdfPageCount(String taskId) {
        PdfTaskStatus status = getTaskStatus(taskId);
        return status != null ? status.getPageCount() : null;
    }

    @Override
    public Resource getPageImage(String taskId, int pageNum) {
        PdfConversionServiceImplFactory.getLog().info("获取PDF页面图片: taskId={}, pageNum={}", taskId, pageNum);
        return null;
    }

    @Override
    public Resource getThumbnail(String taskId) {
        PdfConversionServiceImplFactory.getLog().info("获取PDF缩略图: taskId={}", taskId);
        return null;
    }

    @Override
    public List<PdfPageDTO> convertToImages(String fileUrl) {
        PdfConversionServiceImplFactory.getLog().info("PDF转图片列表: fileUrl={}", fileUrl);
        List<PdfPageDTO> pages = new ArrayList<>();
        return pages;
    }

    @Override
    public String getPdfPreviewUrl(String taskId) {
        PdfTaskStatus status = getTaskStatus(taskId);
        if (status == null) {
            return null;
        }
        if (STATUS_COMPLETED.equals(status.getStatus())) {
            return status.getResultUrl();
        }
        return null;
    }

    private void executePdfConversion(String taskId, PdfConversionRequestDTO request) {
        try {
            PdfTaskStatus status = getTaskStatus(taskId);
            if (status == null) {
                return;
            }
            status.setStatus(STATUS_PROCESSING);
            status.setProgress(10);
            saveTaskStatus(taskId, status);

            ConversionResultDTO result = officeConversionService.convertToPdf(request.getFileUrl());

            status.setProgress(50);
            saveTaskStatus(taskId, status);

            if (result != null && STATUS_COMPLETED.equals(result.getStatus())) {
                status.setStatus(STATUS_COMPLETED);
                status.setProgress(100);
                status.setResultUrl(result.getConvertedFileUrl());
                status.setPageCount(estimatePageCount(result.getConvertedFileUrl()));
                status.setEndTime(LocalDateTime.now());
            } else {
                status.setStatus(STATUS_FAILED);
                status.setError(result != null ? result.getErrorMsg() : "转换失败");
            }

            saveTaskStatus(taskId, status);

        } catch (Exception e) {
            PdfConversionServiceImplFactory.getLog().error("PDF转换执行失败: taskId={}", taskId, e);
            PdfTaskStatus status = getTaskStatus(taskId);
            if (status != null) {
                status.setStatus(STATUS_FAILED);
                status.setError(e.getMessage());
                saveTaskStatus(taskId, status);
            }
        }
    }

    private void saveTaskStatus(String taskId, PdfTaskStatus status) {
        String cacheKey = PREFIX_PDF_TASK + taskId;
        RBucket<String> bucket = redissonClient.getBucket(cacheKey);
        try {
            String json = objectMapper.writeValueAsString(status);
            bucket.set(json, 30, TimeUnit.MINUTES);
        } catch (Exception e) {
            PdfConversionServiceImplFactory.getLog().error("保存任务状态失败: taskId={}", taskId, e);
        }
    }

    private PdfTaskStatus getTaskStatus(String taskId) {
        String cacheKey = PREFIX_PDF_TASK + taskId;
        RBucket<String> bucket = redissonClient.getBucket(cacheKey);
        String json = bucket.get();
        if (StrUtil.isBlank(json)) {
            return null;
        }
        try {
            return objectMapper.readValue(json, PdfTaskStatus.class);
        } catch (Exception e) {
            PdfConversionServiceImplFactory.getLog().error("解析任务状态失败: taskId={}", taskId, e);
            return null;
        }
    }

    private int estimatePageCount(String fileUrl) {
        return 1;
    }

    private static class PdfTaskStatus {
        private String taskId;
        private String status;
        private int progress;
        private String sourceUrl;
        private String resultUrl;
        private Integer pageCount;
        private Long fileSize;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private String error;

        public String getTaskId() { return taskId; }
        public void setTaskId(String taskId) { this.taskId = taskId; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public int getProgress() { return progress; }
        public void setProgress(int progress) { this.progress = progress; }
        public String getSourceUrl() { return sourceUrl; }
        public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
        public String getResultUrl() { return resultUrl; }
        public void setResultUrl(String resultUrl) { this.resultUrl = resultUrl; }
        public Integer getPageCount() { return pageCount; }
        public void setPageCount(Integer pageCount) { this.pageCount = pageCount; }
        public Long getFileSize() { return fileSize; }
        public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
        public LocalDateTime getStartTime() { return startTime; }
        public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
        public LocalDateTime getEndTime() { return endTime; }
        public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
    }

    private static class PdfConversionServiceImplFactory {
        private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(PdfConversionServiceImpl.class);
        public static org.slf4j.Logger getLog() { return log; }
    }
}

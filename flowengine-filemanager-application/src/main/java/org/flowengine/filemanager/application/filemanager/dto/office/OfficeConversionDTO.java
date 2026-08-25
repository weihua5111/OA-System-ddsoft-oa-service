package org.flowengine.filemanager.application.filemanager.dto.office;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260405-Office文档转换DTO
 */
public class OfficeConversionDTO {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConversionRequestDTO {
        private String fileUrl;
        private String fileName;
        private String fileExtension;
        private String outputFormat;
        private Long fileId;
        private Long userId;
        
        public String getFileUrl() { return fileUrl; }
        public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }
        public String getFileName() { return fileName; }
        public void setFileName(String fileName) { this.fileName = fileName; }
        public String getFileExtension() { return fileExtension; }
        public void setFileExtension(String fileExtension) { this.fileExtension = fileExtension; }
        public String getOutputFormat() { return outputFormat; }
        public void setOutputFormat(String outputFormat) { this.outputFormat = outputFormat; }
        public Long getFileId() { return fileId; }
        public void setFileId(Long fileId) { this.fileId = fileId; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String fileUrl;
            private String fileName;
            private String fileExtension;
            private String outputFormat;
            private Long fileId;
            private Long userId;
            
            public Builder fileUrl(String v) { this.fileUrl = v; return this; }
            public Builder fileName(String v) { this.fileName = v; return this; }
            public Builder fileExtension(String v) { this.fileExtension = v; return this; }
            public Builder outputFormat(String v) { this.outputFormat = v; return this; }
            public Builder fileId(Long v) { this.fileId = v; return this; }
            public Builder userId(Long v) { this.userId = v; return this; }
            
            public ConversionRequestDTO build() {
                ConversionRequestDTO dto = new ConversionRequestDTO();
                dto.fileUrl = this.fileUrl;
                dto.fileName = this.fileName;
                dto.fileExtension = this.fileExtension;
                dto.outputFormat = this.outputFormat;
                dto.fileId = this.fileId;
                dto.userId = this.userId;
                return dto;
            }
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConversionResultDTO {
        private String taskId;
        private String status;
        private Integer progress;
        private String convertedFileUrl;
        private Long fileSize;
        private String errorMsg;
        private Long createTime;
        private Long completeTime;
        private Integer estimatedRemaining;
        
        public String getTaskId() { return taskId; }
        public void setTaskId(String taskId) { this.taskId = taskId; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public Integer getProgress() { return progress; }
        public void setProgress(Integer progress) { this.progress = progress; }
        public String getConvertedFileUrl() { return convertedFileUrl; }
        public void setConvertedFileUrl(String convertedFileUrl) { this.convertedFileUrl = convertedFileUrl; }
        public Long getFileSize() { return fileSize; }
        public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
        public String getErrorMsg() { return errorMsg; }
        public void setErrorMsg(String errorMsg) { this.errorMsg = errorMsg; }
        public Long getCreateTime() { return createTime; }
        public void setCreateTime(Long createTime) { this.createTime = createTime; }
        public Long getCompleteTime() { return completeTime; }
        public void setCompleteTime(Long completeTime) { this.completeTime = completeTime; }
        public Integer getEstimatedRemaining() { return estimatedRemaining; }
        public void setEstimatedRemaining(Integer estimatedRemaining) { this.estimatedRemaining = estimatedRemaining; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String taskId;
            private String status;
            private Integer progress;
            private String convertedFileUrl;
            private Long fileSize;
            private String errorMsg;
            private Long createTime;
            private Long completeTime;
            private Integer estimatedRemaining;
            
            public Builder taskId(String v) { this.taskId = v; return this; }
            public Builder status(String v) { this.status = v; return this; }
            public Builder progress(Integer v) { this.progress = v; return this; }
            public Builder convertedFileUrl(String v) { this.convertedFileUrl = v; return this; }
            public Builder fileSize(Long v) { this.fileSize = v; return this; }
            public Builder errorMsg(String v) { this.errorMsg = v; return this; }
            public Builder createTime(Long v) { this.createTime = v; return this; }
            public Builder completeTime(Long v) { this.completeTime = v; return this; }
            public Builder estimatedRemaining(Integer v) { this.estimatedRemaining = v; return this; }
            
            public ConversionResultDTO build() {
                ConversionResultDTO dto = new ConversionResultDTO();
                dto.taskId = this.taskId;
                dto.status = this.status;
                dto.progress = this.progress;
                dto.convertedFileUrl = this.convertedFileUrl;
                dto.fileSize = this.fileSize;
                dto.errorMsg = this.errorMsg;
                dto.createTime = this.createTime;
                dto.completeTime = this.completeTime;
                dto.estimatedRemaining = this.estimatedRemaining;
                return dto;
            }
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConversionStatusDTO {
        private String taskId;
        private String status;
        private Integer progress;
        private String outputUrl;
        private String error;
        private Integer estimatedTime;
        private String sourceUrl;
        private String targetFormat;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private String resultUrl;
        private Long fileSize;
        
        public String getTaskId() { return taskId; }
        public void setTaskId(String taskId) { this.taskId = taskId; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public Integer getProgress() { return progress; }
        public void setProgress(Integer progress) { this.progress = progress; }
        public String getOutputUrl() { return outputUrl; }
        public void setOutputUrl(String outputUrl) { this.outputUrl = outputUrl; }
        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
        public Integer getEstimatedTime() { return estimatedTime; }
        public void setEstimatedTime(Integer estimatedTime) { this.estimatedTime = estimatedTime; }
        public String getSourceUrl() { return sourceUrl; }
        public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
        public String getTargetFormat() { return targetFormat; }
        public void setTargetFormat(String targetFormat) { this.targetFormat = targetFormat; }
        public LocalDateTime getStartTime() { return startTime; }
        public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
        public LocalDateTime getEndTime() { return endTime; }
        public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
        public String getResultUrl() { return resultUrl; }
        public void setResultUrl(String resultUrl) { this.resultUrl = resultUrl; }
        public Long getFileSize() { return fileSize; }
        public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String taskId;
            private String status;
            private Integer progress;
            private String outputUrl;
            private String error;
            private Integer estimatedTime;
            private String sourceUrl;
            private String targetFormat;
            private LocalDateTime startTime;
            private LocalDateTime endTime;
            private String resultUrl;
            private Long fileSize;
            
            public Builder taskId(String v) { this.taskId = v; return this; }
            public Builder status(String v) { this.status = v; return this; }
            public Builder progress(Integer v) { this.progress = v; return this; }
            public Builder outputUrl(String v) { this.outputUrl = v; return this; }
            public Builder error(String v) { this.error = v; return this; }
            public Builder estimatedTime(Integer v) { this.estimatedTime = v; return this; }
            public Builder sourceUrl(String v) { this.sourceUrl = v; return this; }
            public Builder targetFormat(String v) { this.targetFormat = v; return this; }
            public Builder startTime(LocalDateTime v) { this.startTime = v; return this; }
            public Builder endTime(LocalDateTime v) { this.endTime = v; return this; }
            public Builder resultUrl(String v) { this.resultUrl = v; return this; }
            public Builder fileSize(Long v) { this.fileSize = v; return this; }
            
            public ConversionStatusDTO build() {
                ConversionStatusDTO dto = new ConversionStatusDTO();
                dto.taskId = this.taskId;
                dto.status = this.status;
                dto.progress = this.progress;
                dto.outputUrl = this.outputUrl;
                dto.error = this.error;
                dto.estimatedTime = this.estimatedTime;
                dto.sourceUrl = this.sourceUrl;
                dto.targetFormat = this.targetFormat;
                dto.startTime = this.startTime;
                dto.endTime = this.endTime;
                dto.resultUrl = this.resultUrl;
                dto.fileSize = this.fileSize;
                return dto;
            }
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ThumbnailRequestDTO {
        private String fileUrl;
        private Integer width;
        private Integer height;
        private Long fileId;
        
        public String getFileUrl() { return fileUrl; }
        public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }
        public Integer getWidth() { return width; }
        public void setWidth(Integer width) { this.width = width; }
        public Integer getHeight() { return height; }
        public void setHeight(Integer height) { this.height = height; }
        public Long getFileId() { return fileId; }
        public void setFileId(Long fileId) { this.fileId = fileId; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String fileUrl;
            private Integer width;
            private Integer height;
            private Long fileId;
            
            public Builder fileUrl(String v) { this.fileUrl = v; return this; }
            public Builder width(Integer v) { this.width = v; return this; }
            public Builder height(Integer v) { this.height = v; return this; }
            public Builder fileId(Long v) { this.fileId = v; return this; }
            
            public ThumbnailRequestDTO build() {
                ThumbnailRequestDTO dto = new ThumbnailRequestDTO();
                dto.fileUrl = this.fileUrl;
                dto.width = this.width;
                dto.height = this.height;
                dto.fileId = this.fileId;
                return dto;
            }
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ThumbnailResultDTO {
        private String thumbnailUrl;
        private Integer width;
        private Integer height;
        private Long fileSize;
        
        public String getThumbnailUrl() { return thumbnailUrl; }
        public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }
        public Integer getWidth() { return width; }
        public void setWidth(Integer width) { this.width = width; }
        public Integer getHeight() { return height; }
        public void setHeight(Integer height) { this.height = height; }
        public Long getFileSize() { return fileSize; }
        public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String thumbnailUrl;
            private Integer width;
            private Integer height;
            private Long fileSize;
            
            public Builder thumbnailUrl(String v) { this.thumbnailUrl = v; return this; }
            public Builder width(Integer v) { this.width = v; return this; }
            public Builder height(Integer v) { this.height = v; return this; }
            public Builder fileSize(Long v) { this.fileSize = v; return this; }
            
            public ThumbnailResultDTO build() {
                ThumbnailResultDTO dto = new ThumbnailResultDTO();
                dto.thumbnailUrl = this.thumbnailUrl;
                dto.width = this.width;
                dto.height = this.height;
                dto.fileSize = this.fileSize;
                return dto;
            }
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BatchConversionRequestDTO {
        private List<ConversionRequestDTO> files;
        private String outputFormat;
        
        public List<ConversionRequestDTO> getFiles() { return files; }
        public void setFiles(List<ConversionRequestDTO> files) { this.files = files; }
        public String getOutputFormat() { return outputFormat; }
        public void setOutputFormat(String outputFormat) { this.outputFormat = outputFormat; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private List<ConversionRequestDTO> files;
            private String outputFormat;
            
            public Builder files(List<ConversionRequestDTO> v) { this.files = v; return this; }
            public Builder outputFormat(String v) { this.outputFormat = v; return this; }
            
            public BatchConversionRequestDTO build() {
                BatchConversionRequestDTO dto = new BatchConversionRequestDTO();
                dto.files = this.files;
                dto.outputFormat = this.outputFormat;
                return dto;
            }
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BatchConversionResultDTO {
        private List<String> taskIds;
        private Integer successCount;
        private Integer failedCount;
        private List<String> errors;
        
        public List<String> getTaskIds() { return taskIds; }
        public void setTaskIds(List<String> taskIds) { this.taskIds = taskIds; }
        public Integer getSuccessCount() { return successCount; }
        public void setSuccessCount(Integer successCount) { this.successCount = successCount; }
        public Integer getFailedCount() { return failedCount; }
        public void setFailedCount(Integer failedCount) { this.failedCount = failedCount; }
        public List<String> getErrors() { return errors; }
        public void setErrors(List<String> errors) { this.errors = errors; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private List<String> taskIds;
            private Integer successCount;
            private Integer failedCount;
            private List<String> errors;
            
            public Builder taskIds(List<String> v) { this.taskIds = v; return this; }
            public Builder successCount(Integer v) { this.successCount = v; return this; }
            public Builder failedCount(Integer v) { this.failedCount = v; return this; }
            public Builder errors(List<String> v) { this.errors = v; return this; }
            
            public BatchConversionResultDTO build() {
                BatchConversionResultDTO dto = new BatchConversionResultDTO();
                dto.taskIds = this.taskIds;
                dto.successCount = this.successCount;
                dto.failedCount = this.failedCount;
                dto.errors = this.errors;
                return dto;
            }
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SupportedFormatsDTO {
        private List<String> inputFormats;
        private List<String> outputFormats;
        private String defaultOutputFormat;
        
        public List<String> getInputFormats() { return inputFormats; }
        public void setInputFormats(List<String> inputFormats) { this.inputFormats = inputFormats; }
        public List<String> getOutputFormats() { return outputFormats; }
        public void setOutputFormats(List<String> outputFormats) { this.outputFormats = outputFormats; }
        public String getDefaultOutputFormat() { return defaultOutputFormat; }
        public void setDefaultOutputFormat(String defaultOutputFormat) { this.defaultOutputFormat = defaultOutputFormat; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private List<String> inputFormats;
            private List<String> outputFormats;
            private String defaultOutputFormat;
            
            public Builder inputFormats(List<String> v) { this.inputFormats = v; return this; }
            public Builder outputFormats(List<String> v) { this.outputFormats = v; return this; }
            public Builder defaultOutputFormat(String v) { this.defaultOutputFormat = v; return this; }
            
            public SupportedFormatsDTO build() {
                SupportedFormatsDTO dto = new SupportedFormatsDTO();
                dto.inputFormats = this.inputFormats;
                dto.outputFormats = this.outputFormats;
                dto.defaultOutputFormat = this.defaultOutputFormat;
                return dto;
            }
        }
    }
}
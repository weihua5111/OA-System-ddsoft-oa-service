package org.flowengine.filemanager.application.filemanager.dto.office;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 20260405-嵌入预览DTO
 */
public class EmbedPreviewDTO {

    /**
     * 嵌入预览请求
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EmbedPreviewRequestDTO {
        private Long fileId;
        private String fileUrl;
        private String fileName;
        private String fileExtension;
        private String mode;
        private String previewType;
        private Long userId;
        private String userName;
        
        // Lombok @Data 手动生成
        public Long getFileId() { return fileId; }
        public void setFileId(Long fileId) { this.fileId = fileId; }
        public String getFileUrl() { return fileUrl; }
        public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }
        public String getFileName() { return fileName; }
        public void setFileName(String fileName) { this.fileName = fileName; }
        public String getFileExtension() { return fileExtension; }
        public void setFileExtension(String fileExtension) { this.fileExtension = fileExtension; }
        public String getMode() { return mode; }
        public void setMode(String mode) { this.mode = mode; }
        public String getPreviewType() { return previewType; }
        public void setPreviewType(String previewType) { this.previewType = previewType; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getUserName() { return userName; }
        public void setUserName(String userName) { this.userName = userName; }
        
        // Lombok @Builder 手动生成
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private Long fileId;
            private String fileUrl;
            private String fileName;
            private String fileExtension;
            private String mode;
            private String previewType;
            private Long userId;
            private String userName;
            
            public Builder fileId(Long fileId) { this.fileId = fileId; return this; }
            public Builder fileUrl(String fileUrl) { this.fileUrl = fileUrl; return this; }
            public Builder fileName(String fileName) { this.fileName = fileName; return this; }
            public Builder fileExtension(String fileExtension) { this.fileExtension = fileExtension; return this; }
            public Builder mode(String mode) { this.mode = mode; return this; }
            public Builder previewType(String previewType) { this.previewType = previewType; return this; }
            public Builder userId(Long userId) { this.userId = userId; return this; }
            public Builder userName(String userName) { this.userName = userName; return this; }
            
            public EmbedPreviewRequestDTO build() {
                EmbedPreviewRequestDTO dto = new EmbedPreviewRequestDTO();
                dto.fileId = this.fileId;
                dto.fileUrl = this.fileUrl;
                dto.fileName = this.fileName;
                dto.fileExtension = this.fileExtension;
                dto.mode = this.mode;
                dto.previewType = this.previewType;
                dto.userId = this.userId;
                dto.userName = this.userName;
                return dto;
            }
        }
    }

    /**
     * 嵌入预览配置（返回给前端初始化编辑器）
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EmbedPreviewConfigDTO {
        private String documentServerUrl;
        private String documentKey;
        private String documentTitle;
        private String documentType;
        private String fileType;
        private String documentUrl;
        private String mode;
        private String token;
        private String previewType;
        private String embedUrl;
        private String popupUrl;
        private String fullscreenUrl;
        private String callbackUrl;
        private UserInfoDTO user;
        private CustomizationDTO customization;
        
        // Lombok @Data 手动生成
        public String getDocumentServerUrl() { return documentServerUrl; }
        public void setDocumentServerUrl(String documentServerUrl) { this.documentServerUrl = documentServerUrl; }
        public String getDocumentKey() { return documentKey; }
        public void setDocumentKey(String documentKey) { this.documentKey = documentKey; }
        public String getDocumentTitle() { return documentTitle; }
        public void setDocumentTitle(String documentTitle) { this.documentTitle = documentTitle; }
        public String getDocumentType() { return documentType; }
        public void setDocumentType(String documentType) { this.documentType = documentType; }
        public String getFileType() { return fileType; }
        public void setFileType(String fileType) { this.fileType = fileType; }
        public String getDocumentUrl() { return documentUrl; }
        public void setDocumentUrl(String documentUrl) { this.documentUrl = documentUrl; }
        public String getMode() { return mode; }
        public void setMode(String mode) { this.mode = mode; }
        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }
        public String getPreviewType() { return previewType; }
        public void setPreviewType(String previewType) { this.previewType = previewType; }
        public String getEmbedUrl() { return embedUrl; }
        public void setEmbedUrl(String embedUrl) { this.embedUrl = embedUrl; }
        public String getPopupUrl() { return popupUrl; }
        public void setPopupUrl(String popupUrl) { this.popupUrl = popupUrl; }
        public String getFullscreenUrl() { return fullscreenUrl; }
        public void setFullscreenUrl(String fullscreenUrl) { this.fullscreenUrl = fullscreenUrl; }
        public String getCallbackUrl() { return callbackUrl; }
        public void setCallbackUrl(String callbackUrl) { this.callbackUrl = callbackUrl; }
        public UserInfoDTO getUser() { return user; }
        public void setUser(UserInfoDTO user) { this.user = user; }
        public CustomizationDTO getCustomization() { return customization; }
        public void setCustomization(CustomizationDTO customization) { this.customization = customization; }
        
        // Lombok @Builder 手动生成
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String documentServerUrl;
            private String documentKey;
            private String documentTitle;
            private String documentType;
            private String fileType;
            private String documentUrl;
            private String mode;
            private String token;
            private String previewType;
            private String embedUrl;
            private String popupUrl;
            private String fullscreenUrl;
            private String callbackUrl;
            private UserInfoDTO user;
            private CustomizationDTO customization;
            
            public Builder documentServerUrl(String v) { this.documentServerUrl = v; return this; }
            public Builder documentKey(String v) { this.documentKey = v; return this; }
            public Builder documentTitle(String v) { this.documentTitle = v; return this; }
            public Builder documentType(String v) { this.documentType = v; return this; }
            public Builder fileType(String v) { this.fileType = v; return this; }
            public Builder documentUrl(String v) { this.documentUrl = v; return this; }
            public Builder mode(String v) { this.mode = v; return this; }
            public Builder token(String v) { this.token = v; return this; }
            public Builder previewType(String v) { this.previewType = v; return this; }
            public Builder embedUrl(String v) { this.embedUrl = v; return this; }
            public Builder popupUrl(String v) { this.popupUrl = v; return this; }
            public Builder fullscreenUrl(String v) { this.fullscreenUrl = v; return this; }
            public Builder callbackUrl(String v) { this.callbackUrl = v; return this; }
            public Builder user(UserInfoDTO v) { this.user = v; return this; }
            public Builder customization(CustomizationDTO v) { this.customization = v; return this; }
            
            public EmbedPreviewConfigDTO build() {
                EmbedPreviewConfigDTO dto = new EmbedPreviewConfigDTO();
                dto.documentServerUrl = this.documentServerUrl;
                dto.documentKey = this.documentKey;
                dto.documentTitle = this.documentTitle;
                dto.documentType = this.documentType;
                dto.fileType = this.fileType;
                dto.documentUrl = this.documentUrl;
                dto.mode = this.mode;
                dto.token = this.token;
                dto.previewType = this.previewType;
                dto.embedUrl = this.embedUrl;
                dto.popupUrl = this.popupUrl;
                dto.fullscreenUrl = this.fullscreenUrl;
                dto.callbackUrl = this.callbackUrl;
                dto.user = this.user;
                dto.customization = this.customization;
                return dto;
            }
        }
    }

    /**
     * 用户信息
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserInfoDTO {
        private String id;
        private String name;
        
        // Lombok @Data 手动生成
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        // Lombok @Builder 手动生成
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String id;
            private String name;
            
            public Builder id(String v) { this.id = v; return this; }
            public Builder name(String v) { this.name = v; return this; }
            
            public UserInfoDTO build() {
                UserInfoDTO dto = new UserInfoDTO();
                dto.id = this.id;
                dto.name = this.name;
                return dto;
            }
        }
    }

    /**
     * 自定义配置
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomizationDTO {
        private Boolean forcesave;
        private Boolean recent;
        private Boolean chat;
        private Boolean feedback;
        private String toolbarDocked;
        private String gobackUrl;
        
        // Lombok @Data 手动生成
        public Boolean getForcesave() { return forcesave; }
        public void setForcesave(Boolean forcesave) { this.forcesave = forcesave; }
        public Boolean getRecent() { return recent; }
        public void setRecent(Boolean recent) { this.recent = recent; }
        public Boolean getChat() { return chat; }
        public void setChat(Boolean chat) { this.chat = chat; }
        public Boolean getFeedback() { return feedback; }
        public void setFeedback(Boolean feedback) { this.feedback = feedback; }
        public String getToolbarDocked() { return toolbarDocked; }
        public void setToolbarDocked(String toolbarDocked) { this.toolbarDocked = toolbarDocked; }
        public String getGobackUrl() { return gobackUrl; }
        public void setGobackUrl(String gobackUrl) { this.gobackUrl = gobackUrl; }
        
        // Lombok @Builder 手动生成
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private Boolean forcesave;
            private Boolean recent;
            private Boolean chat;
            private Boolean feedback;
            private String toolbarDocked;
            private String gobackUrl;
            
            public Builder forcesave(Boolean v) { this.forcesave = v; return this; }
            public Builder recent(Boolean v) { this.recent = v; return this; }
            public Builder chat(Boolean v) { this.chat = v; return this; }
            public Builder feedback(Boolean v) { this.feedback = v; return this; }
            public Builder toolbarDocked(String v) { this.toolbarDocked = v; return this; }
            public Builder gobackUrl(String v) { this.gobackUrl = v; return this; }
            
            public CustomizationDTO build() {
                CustomizationDTO dto = new CustomizationDTO();
                dto.forcesave = this.forcesave;
                dto.recent = this.recent;
                dto.chat = this.chat;
                dto.feedback = this.feedback;
                dto.toolbarDocked = this.toolbarDocked;
                dto.gobackUrl = this.gobackUrl;
                return dto;
            }
        }
    }

    /**
     * 嵌入预览响应
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EmbedPreviewResponseDTO {
        private Boolean success;
        private String message;
        private EmbedPreviewConfigDTO config;
        private String previewUrl;
        private String downloadUrl;
        
        // Lombok @Data 手动生成
        public Boolean getSuccess() { return success; }
        public void setSuccess(Boolean success) { this.success = success; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        public EmbedPreviewConfigDTO getConfig() { return config; }
        public void setConfig(EmbedPreviewConfigDTO config) { this.config = config; }
        public String getPreviewUrl() { return previewUrl; }
        public void setPreviewUrl(String previewUrl) { this.previewUrl = previewUrl; }
        public String getDownloadUrl() { return downloadUrl; }
        public void setDownloadUrl(String downloadUrl) { this.downloadUrl = downloadUrl; }
        
        // Lombok @Builder 手动生成
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private Boolean success;
            private String message;
            private EmbedPreviewConfigDTO config;
            private String previewUrl;
            private String downloadUrl;
            
            public Builder success(Boolean v) { this.success = v; return this; }
            public Builder message(String v) { this.message = v; return this; }
            public Builder config(EmbedPreviewConfigDTO v) { this.config = v; return this; }
            public Builder previewUrl(String v) { this.previewUrl = v; return this; }
            public Builder downloadUrl(String v) { this.downloadUrl = v; return this; }
            
            public EmbedPreviewResponseDTO build() {
                EmbedPreviewResponseDTO dto = new EmbedPreviewResponseDTO();
                dto.success = this.success;
                dto.message = this.message;
                dto.config = this.config;
                dto.previewUrl = this.previewUrl;
                dto.downloadUrl = this.downloadUrl;
                return dto;
            }
        }
    }

    /**
     * 批量嵌入预览请求
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BatchEmbedPreviewRequestDTO {
        private List<Long> fileIds;
        private String mode;
        
        // Lombok @Data 手动生成
        public List<Long> getFileIds() { return fileIds; }
        public void setFileIds(List<Long> fileIds) { this.fileIds = fileIds; }
        public String getMode() { return mode; }
        public void setMode(String mode) { this.mode = mode; }
        
        // Lombok @Builder 手动生成
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private List<Long> fileIds;
            private String mode;
            
            public Builder fileIds(List<Long> v) { this.fileIds = v; return this; }
            public Builder mode(String v) { this.mode = v; return this; }
            
            public BatchEmbedPreviewRequestDTO build() {
                BatchEmbedPreviewRequestDTO dto = new BatchEmbedPreviewRequestDTO();
                dto.fileIds = this.fileIds;
                dto.mode = this.mode;
                return dto;
            }
        }
    }

    /**
     * 批量嵌入预览响应
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BatchEmbedPreviewResponseDTO {
        private List<EmbedPreviewConfigDTO> configs;
        private List<Long> failedFileIds;
        
        // Lombok @Data 手动生成
        public List<EmbedPreviewConfigDTO> getConfigs() { return configs; }
        public void setConfigs(List<EmbedPreviewConfigDTO> configs) { this.configs = configs; }
        public List<Long> getFailedFileIds() { return failedFileIds; }
        public void setFailedFileIds(List<Long> failedFileIds) { this.failedFileIds = failedFileIds; }
        
        // Lombok @Builder 手动生成
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private List<EmbedPreviewConfigDTO> configs;
            private List<Long> failedFileIds;
            
            public Builder configs(List<EmbedPreviewConfigDTO> v) { this.configs = v; return this; }
            public Builder failedFileIds(List<Long> v) { this.failedFileIds = v; return this; }
            
            public BatchEmbedPreviewResponseDTO build() {
                BatchEmbedPreviewResponseDTO dto = new BatchEmbedPreviewResponseDTO();
                dto.configs = this.configs;
                dto.failedFileIds = this.failedFileIds;
                return dto;
            }
        }
    }
}
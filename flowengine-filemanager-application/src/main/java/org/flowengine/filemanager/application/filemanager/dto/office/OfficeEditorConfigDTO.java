package org.flowengine.filemanager.application.filemanager.dto.office;

import java.util.List;

/**
 * 20260405-OnlyOffice 编辑器配置 DTO
 */
public class OfficeEditorConfigDTO {

    private String type;
    private String documentType;
    private DocumentDTO document;
    private EditorConfigDTO editorConfig;
    private String token;

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getDocumentType() { return documentType; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }
    public DocumentDTO getDocument() { return document; }
    public void setDocument(DocumentDTO document) { this.document = document; }
    public EditorConfigDTO getEditorConfig() { return editorConfig; }
    public void setEditorConfig(EditorConfigDTO editorConfig) { this.editorConfig = editorConfig; }
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public static Builder builder() { return new Builder(); }
    public static class Builder {
        private String type;
        private String documentType;
        private DocumentDTO document;
        private EditorConfigDTO editorConfig;
        private String token;
        
        public Builder type(String v) { this.type = v; return this; }
        public Builder documentType(String v) { this.documentType = v; return this; }
        public Builder document(DocumentDTO v) { this.document = v; return this; }
        public Builder editorConfig(EditorConfigDTO v) { this.editorConfig = v; return this; }
        public Builder token(String v) { this.token = v; return this; }
        
        public OfficeEditorConfigDTO build() {
            OfficeEditorConfigDTO dto = new OfficeEditorConfigDTO();
            dto.type = this.type;
            dto.documentType = this.documentType;
            dto.document = this.document;
            dto.editorConfig = this.editorConfig;
            dto.token = this.token;
            return dto;
        }
    }

    public static class DocumentDTO {
        private String key;
        private String title;
        private String fileType;
        private String url;
        private FileInfoDTO fileInfo;
        
        public String getKey() { return key; }
        public void setKey(String key) { this.key = key; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getFileType() { return fileType; }
        public void setFileType(String fileType) { this.fileType = fileType; }
        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public FileInfoDTO getFileInfo() { return fileInfo; }
        public void setFileInfo(FileInfoDTO fileInfo) { this.fileInfo = fileInfo; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String key;
            private String title;
            private String fileType;
            private String url;
            private FileInfoDTO fileInfo;
            
            public Builder key(String v) { this.key = v; return this; }
            public Builder title(String v) { this.title = v; return this; }
            public Builder fileType(String v) { this.fileType = v; return this; }
            public Builder url(String v) { this.url = v; return this; }
            public Builder fileInfo(FileInfoDTO v) { this.fileInfo = v; return this; }
            
            public DocumentDTO build() {
                DocumentDTO dto = new DocumentDTO();
                dto.key = this.key;
                dto.title = this.title;
                dto.fileType = this.fileType;
                dto.url = this.url;
                dto.fileInfo = this.fileInfo;
                return dto;
            }
        }
    }

    public static class FileInfoDTO {
        private Long created;
        private Long modified;
        private String folder;
        private Long size;
        
        public Long getCreated() { return created; }
        public void setCreated(Long created) { this.created = created; }
        public Long getModified() { return modified; }
        public void setModified(Long modified) { this.modified = modified; }
        public String getFolder() { return folder; }
        public void setFolder(String folder) { this.folder = folder; }
        public Long getSize() { return size; }
        public void setSize(Long size) { this.size = size; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private Long created;
            private Long modified;
            private String folder;
            private Long size;
            
            public Builder created(Long v) { this.created = v; return this; }
            public Builder modified(Long v) { this.modified = v; return this; }
            public Builder folder(String v) { this.folder = v; return this; }
            public Builder size(Long v) { this.size = v; return this; }
            
            public FileInfoDTO build() {
                FileInfoDTO dto = new FileInfoDTO();
                dto.created = this.created;
                dto.modified = this.modified;
                dto.folder = this.folder;
                dto.size = this.size;
                return dto;
            }
        }
    }

    public static class EditorConfigDTO {
        private String mode;
        private UserDTO user;
        private String callbackUrl;
        private CustomizationDTO customization;
        private EmbeddedDTO embedded;
        private String lang;
        
        public String getMode() { return mode; }
        public void setMode(String mode) { this.mode = mode; }
        public UserDTO getUser() { return user; }
        public void setUser(UserDTO user) { this.user = user; }
        public String getCallbackUrl() { return callbackUrl; }
        public void setCallbackUrl(String callbackUrl) { this.callbackUrl = callbackUrl; }
        public CustomizationDTO getCustomization() { return customization; }
        public void setCustomization(CustomizationDTO customization) { this.customization = customization; }
        public EmbeddedDTO getEmbedded() { return embedded; }
        public void setEmbedded(EmbeddedDTO embedded) { this.embedded = embedded; }
        public String getLang() { return lang; }
        public void setLang(String lang) { this.lang = lang; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String mode;
            private UserDTO user;
            private String callbackUrl;
            private CustomizationDTO customization;
            private EmbeddedDTO embedded;
            private String lang;
            
            public Builder mode(String v) { this.mode = v; return this; }
            public Builder user(UserDTO v) { this.user = v; return this; }
            public Builder callbackUrl(String v) { this.callbackUrl = v; return this; }
            public Builder customization(CustomizationDTO v) { this.customization = v; return this; }
            public Builder embedded(EmbeddedDTO v) { this.embedded = v; return this; }
            public Builder lang(String v) { this.lang = v; return this; }
            
            public EditorConfigDTO build() {
                EditorConfigDTO dto = new EditorConfigDTO();
                dto.mode = this.mode;
                dto.user = this.user;
                dto.callbackUrl = this.callbackUrl;
                dto.customization = this.customization;
                dto.embedded = this.embedded;
                dto.lang = this.lang;
                return dto;
            }
        }
    }

    public static class UserDTO {
        private String id;
        private String name;
        
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String id;
            private String name;
            
            public Builder id(String v) { this.id = v; return this; }
            public Builder name(String v) { this.name = v; return this; }
            
            public UserDTO build() {
                UserDTO dto = new UserDTO();
                dto.id = this.id;
                dto.name = this.name;
                return dto;
            }
        }
    }

    public static class CustomizationDTO {
        private Boolean forcesave;
        private GobackDTO goback;
        private Boolean recent;
        private Boolean chat;
        private Boolean feedback;
        private String embedUrl;
        private String saveUrl;
        private String shareUrl;
        private String toolbarDocked;
        
        public Boolean getForcesave() { return forcesave; }
        public void setForcesave(Boolean forcesave) { this.forcesave = forcesave; }
        public GobackDTO getGoback() { return goback; }
        public void setGoback(GobackDTO goback) { this.goback = goback; }
        public Boolean getRecent() { return recent; }
        public void setRecent(Boolean recent) { this.recent = recent; }
        public Boolean getChat() { return chat; }
        public void setChat(Boolean chat) { this.chat = chat; }
        public Boolean getFeedback() { return feedback; }
        public void setFeedback(Boolean feedback) { this.feedback = feedback; }
        public String getEmbedUrl() { return embedUrl; }
        public void setEmbedUrl(String embedUrl) { this.embedUrl = embedUrl; }
        public String getSaveUrl() { return saveUrl; }
        public void setSaveUrl(String saveUrl) { this.saveUrl = saveUrl; }
        public String getShareUrl() { return shareUrl; }
        public void setShareUrl(String shareUrl) { this.shareUrl = shareUrl; }
        public String getToolbarDocked() { return toolbarDocked; }
        public void setToolbarDocked(String toolbarDocked) { this.toolbarDocked = toolbarDocked; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private Boolean forcesave;
            private GobackDTO goback;
            private Boolean recent;
            private Boolean chat;
            private Boolean feedback;
            private String embedUrl;
            private String saveUrl;
            private String shareUrl;
            private String toolbarDocked;
            
            public Builder forcesave(Boolean v) { this.forcesave = v; return this; }
            public Builder goback(GobackDTO v) { this.goback = v; return this; }
            public Builder recent(Boolean v) { this.recent = v; return this; }
            public Builder chat(Boolean v) { this.chat = v; return this; }
            public Builder feedback(Boolean v) { this.feedback = v; return this; }
            public Builder embedUrl(String v) { this.embedUrl = v; return this; }
            public Builder saveUrl(String v) { this.saveUrl = v; return this; }
            public Builder shareUrl(String v) { this.shareUrl = v; return this; }
            public Builder toolbarDocked(String v) { this.toolbarDocked = v; return this; }
            
            public CustomizationDTO build() {
                CustomizationDTO dto = new CustomizationDTO();
                dto.forcesave = this.forcesave;
                dto.goback = this.goback;
                dto.recent = this.recent;
                dto.chat = this.chat;
                dto.feedback = this.feedback;
                dto.embedUrl = this.embedUrl;
                dto.saveUrl = this.saveUrl;
                dto.shareUrl = this.shareUrl;
                dto.toolbarDocked = this.toolbarDocked;
                return dto;
            }
        }
    }

    public static class GobackDTO {
        private String url;
        
        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String url;
            
            public Builder url(String v) { this.url = v; return this; }
            
            public GobackDTO build() {
                GobackDTO dto = new GobackDTO();
                dto.url = this.url;
                return dto;
            }
        }
    }

    public static class EmbeddedDTO {
        private String saveUrl;
        private String embedUrl;
        private String shareUrl;
        private String toolbarDocked;
        
        public String getSaveUrl() { return saveUrl; }
        public void setSaveUrl(String saveUrl) { this.saveUrl = saveUrl; }
        public String getEmbedUrl() { return embedUrl; }
        public void setEmbedUrl(String embedUrl) { this.embedUrl = embedUrl; }
        public String getShareUrl() { return shareUrl; }
        public void setShareUrl(String shareUrl) { this.shareUrl = shareUrl; }
        public String getToolbarDocked() { return toolbarDocked; }
        public void setToolbarDocked(String toolbarDocked) { this.toolbarDocked = toolbarDocked; }
        
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String saveUrl;
            private String embedUrl;
            private String shareUrl;
            private String toolbarDocked;
            
            public Builder saveUrl(String v) { this.saveUrl = v; return this; }
            public Builder embedUrl(String v) { this.embedUrl = v; return this; }
            public Builder shareUrl(String v) { this.shareUrl = v; return this; }
            public Builder toolbarDocked(String v) { this.toolbarDocked = v; return this; }
            
            public EmbeddedDTO build() {
                EmbeddedDTO dto = new EmbeddedDTO();
                dto.saveUrl = this.saveUrl;
                dto.embedUrl = this.embedUrl;
                dto.shareUrl = this.shareUrl;
                dto.toolbarDocked = this.toolbarDocked;
                return dto;
            }
        }
    }
}

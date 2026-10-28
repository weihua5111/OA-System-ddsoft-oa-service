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
        /**
         * 20261025-chenweihua-新增：文档权限，对应 DS 的 document.permissions。
         *
         * <p>只读 / 可编辑的区别靠 {@code edit}；「修订不可删除」靠 {@code review}。</p>
         */
        private PermissionsDTO permissions;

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
        public PermissionsDTO getPermissions() { return permissions; }
        public void setPermissions(PermissionsDTO permissions) { this.permissions = permissions; }

        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String key;
            private String title;
            private String fileType;
            private String url;
            private FileInfoDTO fileInfo;
            private PermissionsDTO permissions;

            public Builder key(String v) { this.key = v; return this; }
            public Builder title(String v) { this.title = v; return this; }
            public Builder fileType(String v) { this.fileType = v; return this; }
            public Builder url(String v) { this.url = v; return this; }
            public Builder fileInfo(FileInfoDTO v) { this.fileInfo = v; return this; }
            public Builder permissions(PermissionsDTO v) { this.permissions = v; return this; }

            public DocumentDTO build() {
                DocumentDTO dto = new DocumentDTO();
                dto.key = this.key;
                dto.title = this.title;
                dto.fileType = this.fileType;
                dto.url = this.url;
                dto.fileInfo = this.fileInfo;
                dto.permissions = this.permissions;
                return dto;
            }
        }
    }

    /**
     * 20261025-chenweihua-新增：文档权限，对应 DS 的 {@code document.permissions}。
     *
     * <p><b>官方口径（DS 审阅文档）</b>：</p>
     * <ul>
     *   <li>{@code edit=true} + {@code review=true}：可编辑、可接受/拒绝修订、可切换审阅模式；</li>
     *   <li>{@code edit=true} + {@code review=false}：可编辑、可产生修订，但<b>不能接受/拒绝修订</b>；</li>
     *   <li>{@code edit=false}：只读。</li>
     * </ul>
     */
    public static class PermissionsDTO {
        /** 是否可编辑。false = 只读打开 */
        private Boolean edit;
        /** 是否可接受/拒绝审阅修订。false = 修订不可删除 */
        private Boolean review;

        public Boolean getEdit() { return edit; }
        public void setEdit(Boolean edit) { this.edit = edit; }
        public Boolean getReview() { return review; }
        public void setReview(Boolean review) { this.review = review; }

        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private Boolean edit;
            private Boolean review;

            public Builder edit(Boolean v) { this.edit = v; return this; }
            public Builder review(Boolean v) { this.review = v; return this; }

            public PermissionsDTO build() {
                PermissionsDTO dto = new PermissionsDTO();
                dto.edit = this.edit;
                dto.review = this.review;
                return dto;
            }
        }
    }

    /**
     * 20261025-chenweihua-新增：审阅相关配置，对应 DS 的 {@code editorConfig.customization.review}。
     *
     * <p><b>写法说明</b>：DS 10.0 的 CHANGELOG 明确写着移除了废弃的
     * {@code customization.trackChanges} / {@code customization.reviewDisplay} /
     * {@code customization.showReviewChanges}，<b>只能</b>用 {@code customization.review.*}。</p>
     */
    public static class ReviewDTO {
        /** 打开编辑器时是否已进入审阅（修订）模式 */
        private Boolean trackChanges;
        /** 是否隐藏「审阅模式」切换按钮 —— 隐藏后审阅模式就是强制的 */
        private Boolean hideReviewDisplay;
        /** 显示方式：markup = 显示修订标记 / original = 显示原文 */
        private String reviewDisplay;
        /** 是否显示所有修订 */
        private Boolean showReviewChanges;

        public Boolean getTrackChanges() { return trackChanges; }
        public void setTrackChanges(Boolean trackChanges) { this.trackChanges = trackChanges; }
        public Boolean getHideReviewDisplay() { return hideReviewDisplay; }
        public void setHideReviewDisplay(Boolean hideReviewDisplay) { this.hideReviewDisplay = hideReviewDisplay; }
        public String getReviewDisplay() { return reviewDisplay; }
        public void setReviewDisplay(String reviewDisplay) { this.reviewDisplay = reviewDisplay; }
        public Boolean getShowReviewChanges() { return showReviewChanges; }
        public void setShowReviewChanges(Boolean showReviewChanges) { this.showReviewChanges = showReviewChanges; }

        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private Boolean trackChanges;
            private Boolean hideReviewDisplay;
            private String reviewDisplay;
            private Boolean showReviewChanges;

            public Builder trackChanges(Boolean v) { this.trackChanges = v; return this; }
            public Builder hideReviewDisplay(Boolean v) { this.hideReviewDisplay = v; return this; }
            public Builder reviewDisplay(String v) { this.reviewDisplay = v; return this; }
            public Builder showReviewChanges(Boolean v) { this.showReviewChanges = v; return this; }

            public ReviewDTO build() {
                ReviewDTO dto = new ReviewDTO();
                dto.trackChanges = this.trackChanges;
                dto.hideReviewDisplay = this.hideReviewDisplay;
                dto.reviewDisplay = this.reviewDisplay;
                dto.showReviewChanges = this.showReviewChanges;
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
        private CoEditingDTO coEditing;
        private String lang;
        /**
         * 20261025-chenweihua-新增：聊天开关，对应 DS 的 editorConfig.chat.show。
         *
         * <p>DS 8.x 用对象形式控制聊天；旧版用 customization.chat 布尔。
         * 两个都下发，保证不同 DS 版本都生效。</p>
         */
        private ChatDTO chat;
        /**
         * 20261025-chenweihua-新增：评论开关，对应 DS 的 editorConfig.comments.show。
         *
         * <p>评论是 DS 里最重的插件（独立插件包 + 批注面板 + 空评论列表请求）。
         * 独占编辑场景里没人写也没人看，关掉能明显缩短打开文档的等待。</p>
         */
        private CommentsDTO comments;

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
        public CoEditingDTO getCoEditing() { return coEditing; }
        public void setCoEditing(CoEditingDTO coEditing) { this.coEditing = coEditing; }
        public String getLang() { return lang; }
        public void setLang(String lang) { this.lang = lang; }
        public ChatDTO getChat() { return chat; }
        public void setChat(ChatDTO chat) { this.chat = chat; }
        public CommentsDTO getComments() { return comments; }
        public void setComments(CommentsDTO comments) { this.comments = comments; }

        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String mode;
            private UserDTO user;
            private String callbackUrl;
            private CustomizationDTO customization;
            private EmbeddedDTO embedded;
            private CoEditingDTO coEditing;
            private String lang;
            private ChatDTO chat;
            private CommentsDTO comments;

            public Builder mode(String v) { this.mode = v; return this; }
            public Builder user(UserDTO v) { this.user = v; return this; }
            public Builder callbackUrl(String v) { this.callbackUrl = v; return this; }
            public Builder customization(CustomizationDTO v) { this.customization = v; return this; }
            public Builder embedded(EmbeddedDTO v) { this.embedded = v; return this; }
            public Builder coEditing(CoEditingDTO v) { this.coEditing = v; return this; }
            public Builder lang(String v) { this.lang = v; return this; }
            public Builder chat(ChatDTO v) { this.chat = v; return this; }
            public Builder comments(CommentsDTO v) { this.comments = v; return this; }

            public EditorConfigDTO build() {
                EditorConfigDTO dto = new EditorConfigDTO();
                dto.mode = this.mode;
                dto.user = this.user;
                dto.callbackUrl = this.callbackUrl;
                dto.customization = this.customization;
                dto.embedded = this.embedded;
                dto.coEditing = this.coEditing;
                dto.lang = this.lang;
                dto.chat = this.chat;
                dto.comments = this.comments;
                return dto;
            }
        }
    }

    /**
     * 20261025-chenweihua-新增：聊天开关。
     */
    public static class ChatDTO {
        private Boolean show;

        public Boolean getShow() { return show; }
        public void setShow(Boolean show) { this.show = show; }

        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private Boolean show;
            public Builder show(Boolean v) { this.show = v; return this; }
            public ChatDTO build() {
                ChatDTO dto = new ChatDTO();
                dto.show = this.show;
                return dto;
            }
        }
    }

    /**
     * 20261025-chenweihua-新增：评论开关。
     */
    public static class CommentsDTO {
        private Boolean show;

        public Boolean getShow() { return show; }
        public void setShow(Boolean show) { this.show = show; }

        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private Boolean show;
            public Builder show(Boolean v) { this.show = v; return this; }
            public CommentsDTO build() {
                CommentsDTO dto = new CommentsDTO();
                dto.show = this.show;
                return dto;
            }
        }
    }

    /**
     * 20261025-chenweihua-新增：协同模式配置，对应 DS 的 editorConfig.coEditing。
     *
     * <p>不传这个节点，DS 一律按 fast（多人可同时改同一段落）处理。</p>
     */
    public static class CoEditingDTO {
        /** 协同模式：strict（严谨/独占）/ fast（快速协同） */
        private String mode;
        /** 是否允许用户在编辑器内自行切换协同模式 */
        private Boolean change;

        public String getMode() { return mode; }
        public void setMode(String mode) { this.mode = mode; }
        public Boolean getChange() { return change; }
        public void setChange(Boolean change) { this.change = change; }

        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String mode;
            private Boolean change;

            public Builder mode(String v) { this.mode = v; return this; }
            public Builder change(Boolean v) { this.change = v; return this; }

            public CoEditingDTO build() {
                CoEditingDTO dto = new CoEditingDTO();
                dto.mode = this.mode;
                dto.change = this.change;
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
        /**
         * 20261025-chenweihua-新增：评论开关（旧版字段，DS 8 读 editorConfig.comments.show，
         * 两个一起下发是为了兼容不同 DS 版本）。
         */
        private Boolean comments;
        /**
         * 20261025-chenweihua-新增：自动保存开关。
         *
         * <p>关掉后编辑器不再周期性地把改动推给后端，改为用户主动保存时推。
         * 独占编辑 + 只读预览场景下这能明显减少回源次数；
         * 但会改变「改完不点保存就关页面会不会丢」的预期，所以做成配置项而非写死。</p>
         */
        private Boolean autosave;
        /**
         * 20261025-chenweihua-新增：审阅配置，对应 DS 的 {@code editorConfig.customization.review}。
         *
         * <p>DS 10.0 起只能用这个节点，旧的 {@code customization.trackChanges} 等已被移除。</p>
         */
        private ReviewDTO review;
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
        public Boolean getComments() { return comments; }
        public void setComments(Boolean comments) { this.comments = comments; }
        public Boolean getAutosave() { return autosave; }
        public void setAutosave(Boolean autosave) { this.autosave = autosave; }
        public ReviewDTO getReview() { return review; }
        public void setReview(ReviewDTO review) { this.review = review; }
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
            private Boolean comments;
            private Boolean autosave;
            private ReviewDTO review;
            private String embedUrl;
            private String saveUrl;
            private String shareUrl;
            private String toolbarDocked;

            public Builder forcesave(Boolean v) { this.forcesave = v; return this; }
            public Builder goback(GobackDTO v) { this.goback = v; return this; }
            public Builder recent(Boolean v) { this.recent = v; return this; }
            public Builder chat(Boolean v) { this.chat = v; return this; }
            public Builder feedback(Boolean v) { this.feedback = v; return this; }
            public Builder comments(Boolean v) { this.comments = v; return this; }
            public Builder autosave(Boolean v) { this.autosave = v; return this; }
            public Builder review(ReviewDTO v) { this.review = v; return this; }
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
                dto.comments = this.comments;
                dto.autosave = this.autosave;
                dto.review = this.review;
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

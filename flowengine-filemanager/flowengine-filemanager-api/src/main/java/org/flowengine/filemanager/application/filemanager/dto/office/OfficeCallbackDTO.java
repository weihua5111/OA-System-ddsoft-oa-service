package org.flowengine.filemanager.application.filemanager.dto.office;

/**
 * 20260405-OnlyOffice 回调请求 DTO
 */
public class OfficeCallbackDTO {

    /**
     * 回调状态
     * -1: 未知错误
     * 0: 文档未找到
     * 1: 文档正在编辑
     * 2: 文档已准备好保存
     * 3: 文档保存错误
     * 4: 文档已关闭无修改
     * 6: 文档正在编辑且已保存
     * 7: 强制保存错误
     */
    private Integer status;

    /**
     * 文档Key(唯一标识)
     */
    private String key;

    /**
     * 编辑后文档的下载URL
     */
    private String url;

    /**
     * 文件ID
     */
    private String fileId;

    /**
     * 文件名
     */
    private String fileName;

    /**
     * 文件格式
     */
    private String fileType;

    /**
     * 用户访问Token
     */
    private String userAccessToken;

    /**
     * 用户认证Token
     */
    private String userAuthToken;

    /**
     * 是否为临时文件
     */
    private Integer tempFileType;

    /**
     * 回调方法
     */
    private String callbackMethod;

    /**
     * 用户地址
     */
    private String userAddress;

    // ==================== Lombok @Data 手动生成的 getter/setter ====================

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getFileId() { return fileId; }
    public void setFileId(String fileId) { this.fileId = fileId; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public String getUserAccessToken() { return userAccessToken; }
    public void setUserAccessToken(String userAccessToken) { this.userAccessToken = userAccessToken; }

    public String getUserAuthToken() { return userAuthToken; }
    public void setUserAuthToken(String userAuthToken) { this.userAuthToken = userAuthToken; }

    public Integer getTempFileType() { return tempFileType; }
    public void setTempFileType(Integer tempFileType) { this.tempFileType = tempFileType; }

    public String getCallbackMethod() { return callbackMethod; }
    public void setCallbackMethod(String callbackMethod) { this.callbackMethod = callbackMethod; }

    public String getUserAddress() { return userAddress; }
    public void setUserAddress(String userAddress) { this.userAddress = userAddress; }

    // Lombok @Builder 手动生成
    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final OfficeCallbackDTO instance = new OfficeCallbackDTO();

        public Builder status(Integer status) { instance.status = status; return this; }
        public Builder key(String key) { instance.key = key; return this; }
        public Builder url(String url) { instance.url = url; return this; }
        public Builder fileId(String fileId) { instance.fileId = fileId; return this; }
        public Builder fileName(String fileName) { instance.fileName = fileName; return this; }
        public Builder fileType(String fileType) { instance.fileType = fileType; return this; }
        public Builder userAccessToken(String userAccessToken) { instance.userAccessToken = userAccessToken; return this; }
        public Builder userAuthToken(String userAuthToken) { instance.userAuthToken = userAuthToken; return this; }
        public Builder tempFileType(Integer tempFileType) { instance.tempFileType = tempFileType; return this; }
        public Builder callbackMethod(String callbackMethod) { instance.callbackMethod = callbackMethod; return this; }
        public Builder userAddress(String userAddress) { instance.userAddress = userAddress; return this; }

        public OfficeCallbackDTO build() { return instance; }
    }

    // Lombok @NoArgsConstructor / @AllArgsConstructor 手动生成
    public OfficeCallbackDTO() {}

    public OfficeCallbackDTO(Integer status, String key, String url, String fileId, String fileName,
                           String fileType, String userAccessToken, String userAuthToken,
                           Integer tempFileType, String callbackMethod, String userAddress) {
        this.status = status;
        this.key = key;
        this.url = url;
        this.fileId = fileId;
        this.fileName = fileName;
        this.fileType = fileType;
        this.userAccessToken = userAccessToken;
        this.userAuthToken = userAuthToken;
        this.tempFileType = tempFileType;
        this.callbackMethod = callbackMethod;
        this.userAddress = userAddress;
    }

    // Lombok @Data 手动生成的 equals/hashCode/toString
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof OfficeCallbackDTO)) return false;
        OfficeCallbackDTO that = (OfficeCallbackDTO) o;
        return key != null && key.equals(that.key);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "OfficeCallbackDTO{status=" + status + ", key='" + key + "', fileId='" + fileId + "'}";
    }

    /**
     * 获取状态描述
     */
    public String getStatusDesc() {
        if (status == null) return "未知状态";
        return switch (status) {
            case -1 -> "未知错误";
            case 0 -> "文档未找到";
            case 1 -> "文档正在编辑";
            case 2 -> "文档已准备好保存";
            case 3 -> "文档保存错误";
            case 4 -> "文档已关闭无修改";
            case 6 -> "文档正在编辑且已保存";
            case 7 -> "强制保存错误";
            default -> "未知状态: " + status;
        };
    }

    /**
     * 是否需要保存
     */
    public boolean needSave() {
        return status != null && (status == 2 || status == 6);
    }

    /**
     * 是否编辑完成
     */
    public boolean isEditComplete() {
        return status != null && (status == 2 || status == 4 || status == 6);
    }
}

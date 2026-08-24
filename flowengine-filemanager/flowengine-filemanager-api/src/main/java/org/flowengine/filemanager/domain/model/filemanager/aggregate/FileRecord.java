package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import java.time.LocalDateTime;

/**
 * 20260402-文件记录聚合根
 * 对应表: fe_file_record
 *
 * 文件操作记录实体，记录用户对文件的各类操作行为
 *
 * @author 陈伟华
 */
public class FileRecord {

    /** 记录ID */
    private Long id;

    /** 文件ID */
    private Long fileId;

    /** 文件名称 */
    private String fileName;

    /** 文件类型 */
    private String fileType;

    /** 文件完整路径 */
    private String fileFullPath;

    /** 记录类型: 1-访问, 2-下载, 3-创建, 4-编辑, 5-权限更新, 6-移动, 7-删除 */
    private String recordType;

    /** 记录信息 */
    private String recordInfo;

    /** IP地址 */
    private String ip;

    /** 设备类型 */
    private String device;

    /** 操作人ID */
    private String operationUserId;

    /** 操作人姓名 */
    private String operationUserName;

    /** 父文件ID */
    private Long fileParentId;

    /** 日志层级 */
    private Integer logFloor;

    /** 日志顶级目录ID */
    private Long logParentId;

    /** 访问日志标记: 1-是 */
    private String openLogType;

    /** 编辑日志标记: 1-是 */
    private String editLogType;

    /** 粘贴日志标记: 1-是 */
    private String pasteLogType;

    /** 删除日志标记: 1-是 */
    private String delLogType;

    /** 已读标记: 0-未读, 1-已读 */
    private String readFlag;

    /** 已读时间 */
    private LocalDateTime readTime;

    /** 租户编码 */
    private String tenantCode;

    /** 删除标志 */
    private String delFlag;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 文件扩展名 */
    private String fileExtension;

    /** 文件URL */
    private String fileUrl;

    /** 版本号 */
    private Integer versionNum;

    // ==================== Lombok @Data 手动生成的 getter/setter ====================

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public String getFileFullPath() { return fileFullPath; }
    public void setFileFullPath(String fileFullPath) { this.fileFullPath = fileFullPath; }

    public String getRecordType() { return recordType; }
    public void setRecordType(String recordType) { this.recordType = recordType; }

    public String getRecordInfo() { return recordInfo; }
    public void setRecordInfo(String recordInfo) { this.recordInfo = recordInfo; }

    public String getIp() { return ip; }
    public void setIp(String ip) { this.ip = ip; }

    public String getDevice() { return device; }
    public void setDevice(String device) { this.device = device; }

    public String getOperationUserId() { return operationUserId; }
    public void setOperationUserId(String operationUserId) { this.operationUserId = operationUserId; }

    public String getOperationUserName() { return operationUserName; }
    public void setOperationUserName(String operationUserName) { this.operationUserName = operationUserName; }

    public Long getFileParentId() { return fileParentId; }
    public void setFileParentId(Long fileParentId) { this.fileParentId = fileParentId; }

    public Integer getLogFloor() { return logFloor; }
    public void setLogFloor(Integer logFloor) { this.logFloor = logFloor; }

    public Long getLogParentId() { return logParentId; }
    public void setLogParentId(Long logParentId) { this.logParentId = logParentId; }

    public String getOpenLogType() { return openLogType; }
    public void setOpenLogType(String openLogType) { this.openLogType = openLogType; }

    public String getEditLogType() { return editLogType; }
    public void setEditLogType(String editLogType) { this.editLogType = editLogType; }

    public String getPasteLogType() { return pasteLogType; }
    public void setPasteLogType(String pasteLogType) { this.pasteLogType = pasteLogType; }

    public String getDelLogType() { return delLogType; }
    public void setDelLogType(String delLogType) { this.delLogType = delLogType; }

    public String getReadFlag() { return readFlag; }
    public void setReadFlag(String readFlag) { this.readFlag = readFlag; }

    public LocalDateTime getReadTime() { return readTime; }
    public void setReadTime(LocalDateTime readTime) { this.readTime = readTime; }

    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }

    public String getFileExtension() { return fileExtension; }
    public void setFileExtension(String fileExtension) { this.fileExtension = fileExtension; }

    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }

    public Integer getVersionNum() { return versionNum != null ? versionNum : 1; }
    public void setVersionNum(Integer versionNum) { this.versionNum = versionNum; }

    // Lombok @Builder 手动生成
    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final FileRecord instance = new FileRecord();

        public Builder id(Long id) { instance.id = id; return this; }
        public Builder fileId(Long fileId) { instance.fileId = fileId; return this; }
        public Builder fileName(String fileName) { instance.fileName = fileName; return this; }
        public Builder fileType(String fileType) { instance.fileType = fileType; return this; }
        public Builder fileFullPath(String fileFullPath) { instance.fileFullPath = fileFullPath; return this; }
        public Builder recordType(String recordType) { instance.recordType = recordType; return this; }
        public Builder recordInfo(String recordInfo) { instance.recordInfo = recordInfo; return this; }
        public Builder ip(String ip) { instance.ip = ip; return this; }
        public Builder device(String device) { instance.device = device; return this; }
        public Builder operationUserId(String operationUserId) { instance.operationUserId = operationUserId; return this; }
        public Builder operationUserName(String operationUserName) { instance.operationUserName = operationUserName; return this; }
        public Builder fileParentId(Long fileParentId) { instance.fileParentId = fileParentId; return this; }
        public Builder logFloor(Integer logFloor) { instance.logFloor = logFloor; return this; }
        public Builder logParentId(Long logParentId) { instance.logParentId = logParentId; return this; }
        public Builder openLogType(String openLogType) { instance.openLogType = openLogType; return this; }
        public Builder editLogType(String editLogType) { instance.editLogType = editLogType; return this; }
        public Builder pasteLogType(String pasteLogType) { instance.pasteLogType = pasteLogType; return this; }
        public Builder delLogType(String delLogType) { instance.delLogType = delLogType; return this; }
        public Builder readFlag(String readFlag) { instance.readFlag = readFlag; return this; }
        public Builder readTime(LocalDateTime readTime) { instance.readTime = readTime; return this; }
        public Builder tenantCode(String tenantCode) { instance.tenantCode = tenantCode; return this; }
        public Builder delFlag(String delFlag) { instance.delFlag = delFlag; return this; }
        public Builder createBy(String createBy) { instance.createBy = createBy; return this; }
        public Builder createTime(LocalDateTime createTime) { instance.createTime = createTime; return this; }
        public Builder updateBy(String updateBy) { instance.updateBy = updateBy; return this; }
        public Builder updateTime(LocalDateTime updateTime) { instance.updateTime = updateTime; return this; }
        public Builder fileExtension(String fileExtension) { instance.fileExtension = fileExtension; return this; }
        public Builder fileUrl(String fileUrl) { instance.fileUrl = fileUrl; return this; }
        public Builder versionNum(Integer versionNum) { instance.versionNum = versionNum; return this; }

        public FileRecord build() { return instance; }
    }

    // Lombok @NoArgsConstructor / @AllArgsConstructor 手动生成
    public FileRecord() {}

    public FileRecord(Long id, Long fileId, String fileName, String fileType, String fileFullPath,
                      String recordType, String recordInfo, String ip, String device,
                      String operationUserId, String operationUserName, Long fileParentId,
                      Integer logFloor, Long logParentId, String openLogType, String editLogType,
                      String pasteLogType, String delLogType, String readFlag, LocalDateTime readTime,
                      String tenantCode, String delFlag, String createBy, LocalDateTime createTime,
                      String updateBy, LocalDateTime updateTime, String fileExtension, String fileUrl,
                      Integer versionNum) {
        this.id = id;
        this.fileId = fileId;
        this.fileName = fileName;
        this.fileType = fileType;
        this.fileFullPath = fileFullPath;
        this.recordType = recordType;
        this.recordInfo = recordInfo;
        this.ip = ip;
        this.device = device;
        this.operationUserId = operationUserId;
        this.operationUserName = operationUserName;
        this.fileParentId = fileParentId;
        this.logFloor = logFloor;
        this.logParentId = logParentId;
        this.openLogType = openLogType;
        this.editLogType = editLogType;
        this.pasteLogType = pasteLogType;
        this.delLogType = delLogType;
        this.readFlag = readFlag;
        this.readTime = readTime;
        this.tenantCode = tenantCode;
        this.delFlag = delFlag;
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
        this.fileExtension = fileExtension;
        this.fileUrl = fileUrl;
        this.versionNum = versionNum;
    }

    // Lombok @Data 手动生成的 equals/hashCode/toString
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FileRecord)) return false;
        FileRecord that = (FileRecord) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "FileRecord{id=" + id + ", fileId=" + fileId + ", fileName='" + fileName +
               "', recordType='" + recordType + "'}";
    }

    // ==================== 记录类型常量 ====================

    /** 访问 */
    public static final String RECORD_TYPE_ACCESS = "1";

    /** 下载 */
    public static final String RECORD_TYPE_DOWNLOAD = "2";

    /** 创建 */
    public static final String RECORD_TYPE_CREATE = "3";

    /** 编辑 */
    public static final String RECORD_TYPE_EDIT = "4";

    /** 权限更新 */
    public static final String RECORD_TYPE_AUTH_UPDATE = "5";

    /** 移动 */
    public static final String RECORD_TYPE_MOVE = "6";

    /** 删除 */
    public static final String RECORD_TYPE_DELETE = "7";

    // ==================== 聚合根业务方法 ====================

    /**
     * 20260402-创建访问记录
     *
     * @param fileId 文件ID
     * @param fileName 文件名称
     * @param fileType 文件类型
     * @param userId 操作人ID
     * @param userName 操作人姓名
     * @param ip IP地址
     * @param device 设备类型
     * @param tenantCode 租户编码
     * @return 新的文件记录
     */
    public static FileRecord createAccessRecord(Long fileId, String fileName, String fileType,
                                                String userId, String userName, String ip,
                                                String device, String tenantCode) {
        return FileRecord.builder()
                .fileId(fileId)
                .fileName(fileName)
                .fileType(fileType)
                .recordType(RECORD_TYPE_ACCESS)
                .openLogType("1")
                .operationUserId(userId)
                .operationUserName(userName)
                .ip(ip)
                .device(device)
                .readFlag("0")
                .tenantCode(tenantCode)
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 20260402-创建下载记录
     *
     * @param fileId 文件ID
     * @param fileName 文件名称
     * @param fileType 文件类型
     * @param userId 操作人ID
     * @param userName 操作人姓名
     * @param ip IP地址
     * @param tenantCode 租户编码
     * @return 新的文件记录
     */
    public static FileRecord createDownloadRecord(Long fileId, String fileName, String fileType,
                                                  String userId, String userName, String ip,
                                                  String tenantCode) {
        return FileRecord.builder()
                .fileId(fileId)
                .fileName(fileName)
                .fileType(fileType)
                .recordType(RECORD_TYPE_DOWNLOAD)
                .operationUserId(userId)
                .operationUserName(userName)
                .ip(ip)
                .readFlag("0")
                .tenantCode(tenantCode)
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 20260402-创建编辑记录
     *
     * @param fileId 文件ID
     * @param fileName 文件名称
     * @param userId 操作人ID
     * @param userName 操作人姓名
     * @param editInfo 编辑信息
     * @param tenantCode 租户编码
     * @return 新的文件记录
     */
    public static FileRecord createEditRecord(Long fileId, String fileName,
                                              String userId, String userName,
                                              String editInfo, String tenantCode) {
        return FileRecord.builder()
                .fileId(fileId)
                .fileName(fileName)
                .recordType(RECORD_TYPE_EDIT)
                .recordInfo(editInfo)
                .editLogType("1")
                .operationUserId(userId)
                .operationUserName(userName)
                .readFlag("0")
                .tenantCode(tenantCode)
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 20260402-创建权限更新记录
     *
     * @param fileId 文件ID
     * @param fileName 文件名称
     * @param userId 操作人ID
     * @param userName 操作人姓名
     * @param authInfo 权限更新信息
     * @param tenantCode 租户编码
     * @return 新的文件记录
     */
    public static FileRecord createAuthUpdateRecord(Long fileId, String fileName,
                                                    String userId, String userName,
                                                    String authInfo, String tenantCode) {
        return FileRecord.builder()
                .fileId(fileId)
                .fileName(fileName)
                .recordType(RECORD_TYPE_AUTH_UPDATE)
                .recordInfo(authInfo)
                .operationUserId(userId)
                .operationUserName(userName)
                .readFlag("0")
                .tenantCode(tenantCode)
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 20260402-创建删除记录
     *
     * @param fileId 文件ID
     * @param fileName 文件名称
     * @param parentId 父文件ID
     * @param userId 操作人ID
     * @param userName 操作人姓名
     * @param tenantCode 租户编码
     * @return 新的文件记录
     */
    public static FileRecord createDeleteRecord(Long fileId, String fileName, Long parentId,
                                                String userId, String userName, String tenantCode) {
        return FileRecord.builder()
                .fileId(fileId)
                .fileName(fileName)
                .fileParentId(parentId)
                .recordType(RECORD_TYPE_DELETE)
                .delLogType("1")
                .operationUserId(userId)
                .operationUserName(userName)
                .readFlag("0")
                .tenantCode(tenantCode)
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 20260402-标记为已读
     */
    public void markAsRead() {
        this.readFlag = "1";
        this.readTime = LocalDateTime.now();
    }

    /**
     * 20260402-标记为未读
     */
    public void markAsUnread() {
        this.readFlag = "0";
        this.readTime = null;
    }

    /**
     * 20260402-检查是否为访问记录
     *
     * @return true 表示是访问记录
     */
    public boolean isAccessRecord() {
        return RECORD_TYPE_ACCESS.equals(recordType);
    }

    /**
     * 20260402-检查是否为下载记录
     *
     * @return true 表示是下载记录
     */
    public boolean isDownloadRecord() {
        return RECORD_TYPE_DOWNLOAD.equals(recordType);
    }

    /**
     * 20260402-检查是否为已读
     *
     * @return true 表示已读
     */
    public boolean isRead() {
        return "1".equals(readFlag);
    }

    /**
     * 20260402-获取记录类型描述
     *
     * @return 记录类型描述
     */
    public String getRecordTypeDesc() {
        if (recordType == null) {
            return "未知";
        }
        switch (recordType) {
            case RECORD_TYPE_ACCESS:
                return "访问";
            case RECORD_TYPE_DOWNLOAD:
                return "下载";
            case RECORD_TYPE_CREATE:
                return "创建";
            case RECORD_TYPE_EDIT:
                return "编辑";
            case RECORD_TYPE_AUTH_UPDATE:
                return "权限更新";
            case RECORD_TYPE_MOVE:
                return "移动";
            case RECORD_TYPE_DELETE:
                return "删除";
            default:
                return "未知";
        }
    }

    /**
     * 20260402-检查是否需要通知
     *
     * @return true 表示需要通知
     */
    public boolean needsNotification() {
        return RECORD_TYPE_CREATE.equals(recordType)
                || RECORD_TYPE_DELETE.equals(recordType)
                || RECORD_TYPE_AUTH_UPDATE.equals(recordType);
    }
}

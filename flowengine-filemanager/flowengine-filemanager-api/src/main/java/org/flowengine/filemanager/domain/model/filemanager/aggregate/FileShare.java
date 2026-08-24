package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import java.time.LocalDateTime;

/**
 * 20260402-文件分享聚合根
 * 对应表: fe_file_manager_share
 *
 * 文件分享实体，管理文件的分享功能和权限控制
 *
 * @author 陈伟华
 */
public class FileShare {

    /** 分享ID */
    private Long id;

    /** 分享码 */
    private String shareCode;

    /** 文件ID */
    private Long fileId;

    /** 文件ID列表（多文件分享） */
    private String fileIds;

    /** 分享类型 */
    private String shareType;

    /** 分享范围 */
    private String shareRange;

    /** 提取密码 */
    private String password;

    /** 生效时间 */
    private LocalDateTime effectiveTime;

    /** 过期时间 */
    private LocalDateTime expireTime;

    /** 允许下载: 0-否, 1-是 */
    private String btnDown;

    /** 允许编辑: 0-否, 1-是 */
    private String btnEdit;

    /** 允许另存为: 0-否, 1-是 */
    private String btnSaveas;

    /** 查看次数 */
    private Integer viewCount;

    /** 删除标志 */
    private String delFlag;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 租户编码 */
    private String tenantCode;

    // ==================== Lombok @Data / @Builder 手动生成 ====================

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getShareCode() { return shareCode; }
    public void setShareCode(String shareCode) { this.shareCode = shareCode; }

    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }

    public String getFileIds() { return fileIds; }
    public void setFileIds(String fileIds) { this.fileIds = fileIds; }

    public String getShareType() { return shareType; }
    public void setShareType(String shareType) { this.shareType = shareType; }

    public String getShareRange() { return shareRange; }
    public void setShareRange(String shareRange) { this.shareRange = shareRange; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public LocalDateTime getEffectiveTime() { return effectiveTime; }
    public void setEffectiveTime(LocalDateTime effectiveTime) { this.effectiveTime = effectiveTime; }

    public LocalDateTime getExpireTime() { return expireTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }

    public String getBtnDown() { return btnDown; }
    public void setBtnDown(String btnDown) { this.btnDown = btnDown; }

    public String getBtnEdit() { return btnEdit; }
    public void setBtnEdit(String btnEdit) { this.btnEdit = btnEdit; }

    public String getBtnSaveas() { return btnSaveas; }
    public void setBtnSaveas(String btnSaveas) { this.btnSaveas = btnSaveas; }

    public Integer getViewCount() { return viewCount; }
    public void setViewCount(Integer viewCount) { this.viewCount = viewCount; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }

    // Lombok @Builder 手动生成
    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final FileShare instance = new FileShare();

        public Builder id(Long id) { instance.id = id; return this; }
        public Builder shareCode(String shareCode) { instance.shareCode = shareCode; return this; }
        public Builder fileId(Long fileId) { instance.fileId = fileId; return this; }
        public Builder fileIds(String fileIds) { instance.fileIds = fileIds; return this; }
        public Builder shareType(String shareType) { instance.shareType = shareType; return this; }
        public Builder shareRange(String shareRange) { instance.shareRange = shareRange; return this; }
        public Builder password(String password) { instance.password = password; return this; }
        public Builder effectiveTime(LocalDateTime effectiveTime) { instance.effectiveTime = effectiveTime; return this; }
        public Builder expireTime(LocalDateTime expireTime) { instance.expireTime = expireTime; return this; }
        public Builder btnDown(String btnDown) { instance.btnDown = btnDown; return this; }
        public Builder btnEdit(String btnEdit) { instance.btnEdit = btnEdit; return this; }
        public Builder btnSaveas(String btnSaveas) { instance.btnSaveas = btnSaveas; return this; }
        public Builder viewCount(Integer viewCount) { instance.viewCount = viewCount; return this; }
        public Builder delFlag(String delFlag) { instance.delFlag = delFlag; return this; }
        public Builder createBy(String createBy) { instance.createBy = createBy; return this; }
        public Builder createTime(LocalDateTime createTime) { instance.createTime = createTime; return this; }
        public Builder tenantCode(String tenantCode) { instance.tenantCode = tenantCode; return this; }

        public FileShare build() { return instance; }
    }

    // Lombok @NoArgsConstructor / @AllArgsConstructor 手动生成
    public FileShare() {}

    public FileShare(Long id, String shareCode, Long fileId, String fileIds, String shareType,
                    String shareRange, String password, LocalDateTime effectiveTime,
                    LocalDateTime expireTime, String btnDown, String btnEdit, String btnSaveas,
                    Integer viewCount, String delFlag, String createBy, LocalDateTime createTime,
                    String tenantCode) {
        this.id = id;
        this.shareCode = shareCode;
        this.fileId = fileId;
        this.fileIds = fileIds;
        this.shareType = shareType;
        this.shareRange = shareRange;
        this.password = password;
        this.effectiveTime = effectiveTime;
        this.expireTime = expireTime;
        this.btnDown = btnDown;
        this.btnEdit = btnEdit;
        this.btnSaveas = btnSaveas;
        this.viewCount = viewCount;
        this.delFlag = delFlag;
        this.createBy = createBy;
        this.createTime = createTime;
        this.tenantCode = tenantCode;
    }

    // Lombok @Data 手动生成的 equals/hashCode/toString
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FileShare)) return false;
        FileShare that = (FileShare) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "FileShare{id=" + id + ", shareCode='" + shareCode + "', shareType='" + shareType + "'}";
    }

    // ==================== 分享类型常量 ====================

    /** 私密分享 */
    public static final String SHARE_TYPE_PRIVATE = "private";

    /** 公共分享 */
    public static final String SHARE_TYPE_PUBLIC = "public";

    /** 定向分享 */
    public static final String SHARE_TYPE_SPECIFIC = "specific";

    // ==================== 分享范围常量 ====================

    /** 仅本人 */
    public static final String SHARE_RANGE_SELF = "self";

    /** 组织内 */
    public static final String SHARE_RANGE_ORG = "org";

    /** 所有人 */
    public static final String SHARE_RANGE_ALL = "all";

    // ==================== 权限常量 ====================

    public static final String FLAG_YES = "1";
    public static final String FLAG_NO = "0";

    // ==================== 聚合根业务方法 ====================

    /**
     * 20260402-创建私密分享
     *
     * @param shareCode 分享码
     * @param fileId 文件ID
     * @param password 提取密码
     * @param expireDays 过期天数（0表示永不过期）
     * @param creator 创建人
     * @param tenantCode 租户编码
     * @return 新的文件分享
     */
    public static FileShare createPrivateShare(String shareCode, Long fileId, String password,
                                               int expireDays, String creator, String tenantCode) {
        FileShare share = FileShare.builder()
                .shareCode(shareCode)
                .fileId(fileId)
                .shareType(SHARE_TYPE_PRIVATE)
                .password(password)
                .shareRange(SHARE_RANGE_SELF)
                .btnDown(FLAG_YES)
                .btnEdit(FLAG_NO)
                .btnSaveas(FLAG_YES)
                .viewCount(0)
                .delFlag("0")
                .createBy(creator)
                .createTime(LocalDateTime.now())
                .tenantCode(tenantCode)
                .build();

        if (expireDays > 0) {
            share.expireTime = LocalDateTime.now().plusDays(expireDays);
        }

        return share;
    }

    /**
     * 20260402-创建公共分享
     *
     * @param shareCode 分享码
     * @param fileId 文件ID
     * @param shareRange 分享范围
     * @param expireDays 过期天数
     * @param creator 创建人
     * @param tenantCode 租户编码
     * @return 新的文件分享
     */
    public static FileShare createPublicShare(String shareCode, Long fileId, String shareRange,
                                              int expireDays, String creator, String tenantCode) {
        FileShare share = FileShare.builder()
                .shareCode(shareCode)
                .fileId(fileId)
                .shareType(SHARE_TYPE_PUBLIC)
                .shareRange(shareRange)
                .btnDown(FLAG_YES)
                .btnEdit(FLAG_NO)
                .btnSaveas(FLAG_YES)
                .viewCount(0)
                .delFlag("0")
                .createBy(creator)
                .createTime(LocalDateTime.now())
                .tenantCode(tenantCode)
                .build();

        if (expireDays > 0) {
            share.expireTime = LocalDateTime.now().plusDays(expireDays);
        }

        return share;
    }

    /**
     * 20260402-创建多文件分享
     *
     * @param shareCode 分享码
     * @param fileIds 文件ID列表
     * @param password 提取密码
     * @param creator 创建人
     * @param tenantCode 租户编码
     * @return 新的文件分享
     */
    public static FileShare createMultiFileShare(String shareCode, String fileIds, String password,
                                                  String creator, String tenantCode) {
        return FileShare.builder()
                .shareCode(shareCode)
                .fileIds(fileIds)
                .shareType(SHARE_TYPE_PUBLIC)
                .password(password)
                .shareRange(SHARE_RANGE_ALL)
                .btnDown(FLAG_YES)
                .btnEdit(FLAG_NO)
                .btnSaveas(FLAG_YES)
                .viewCount(0)
                .delFlag("0")
                .createBy(creator)
                .createTime(LocalDateTime.now())
                .tenantCode(tenantCode)
                .build();
    }

    /**
     * 20260402-检查分享是否有效
     *
     * @return true 表示分享有效
     */
    public boolean isValid() {
        if ("1".equals(delFlag)) {
            return false;
        }

        LocalDateTime now = LocalDateTime.now();

        if (effectiveTime != null && now.isBefore(effectiveTime)) {
            return false;
        }

        if (expireTime != null && now.isAfter(expireTime)) {
            return false;
        }

        return true;
    }

    /**
     * 20260402-检查是否已过期
     *
     * @return true 表示已过期
     */
    public boolean isExpired() {
        return expireTime != null && LocalDateTime.now().isAfter(expireTime);
    }

    /**
     * 20260402-检查是否需要密码
     *
     * @return true 表示需要密码
     */
    public boolean requiresPassword() {
        return password != null && !password.isEmpty();
    }

    /**
     * 20260402-验证密码
     *
     * @param inputPassword 输入的密码
     * @return true 表示密码正确
     */
    public boolean verifyPassword(String inputPassword) {
        if (!requiresPassword()) {
            return true;
        }
        return password.equals(inputPassword);
    }

    /**
     * 20260402-检查是否允许下载
     *
     * @return true 表示允许下载
     */
    public boolean canDownload() {
        return FLAG_YES.equals(btnDown) && isValid();
    }

    /**
     * 20260402-检查是否允许编辑
     *
     * @return true 表示允许编辑
     */
    public boolean canEdit() {
        return FLAG_YES.equals(btnEdit) && isValid();
    }

    /**
     * 20260402-检查是否允许另存为
     *
     * @return true 表示允许另存为
     */
    public boolean canSaveAs() {
        return FLAG_YES.equals(btnSaveas) && isValid();
    }

    /**
     * 20260402-增加查看次数
     */
    public void incrementViewCount() {
        if (this.viewCount == null) {
            this.viewCount = 0;
        }
        this.viewCount++;
    }

    /**
     * 20260402-启用下载权限
     */
    public void enableDownload() {
        this.btnDown = FLAG_YES;
    }

    /**
     * 20260402-禁用下载权限
     */
    public void disableDownload() {
        this.btnDown = FLAG_NO;
    }

    /**
     * 20260402-启用编辑权限
     */
    public void enableEdit() {
        this.btnEdit = FLAG_YES;
    }

    /**
     * 20260402-禁用编辑权限
     */
    public void disableEdit() {
        this.btnEdit = FLAG_NO;
    }

    /**
     * 20260402-更新过期时间
     *
     * @param days 新增天数
     */
    public void extendExpiration(int days) {
        if (days > 0) {
            if (this.expireTime == null) {
                this.expireTime = LocalDateTime.now().plusDays(days);
            } else {
                this.expireTime = this.expireTime.plusDays(days);
            }
        }
    }

    /**
     * 20260402-设置永不过期
     */
    public void setNeverExpire() {
        this.expireTime = null;
    }

    /**
     * 20260402-标记删除
     */
    public void markDeleted() {
        this.delFlag = "1";
    }

    /**
     * 20260402-获取剩余有效天数
     *
     * @return 剩余天数（-1表示永不过期，0表示已过期）
     */
    public long getRemainingDays() {
        if (expireTime == null) {
            return -1;
        }
        long days = java.time.Duration.between(LocalDateTime.now(), expireTime).toDays();
        return Math.max(0, days);
    }

    /**
     * 20260402-获取分享状态描述
     *
     * @return 分享状态描述
     */
    public String getStatusDesc() {
        if ("1".equals(delFlag)) {
            return "已删除";
        }
        if (isExpired()) {
            return "已过期";
        }
        if (effectiveTime != null && LocalDateTime.now().isBefore(effectiveTime)) {
            return "未生效";
        }
        return "有效";
    }
}

package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import java.time.LocalDateTime;

/**
 * 20260904-文件权限聚合根
 * 对应表: fe_file_manager_auth
 *
 * 文件权限实体，管理用户对文件的访问权限
 *
 * @author 陈伟华
 */
public class FileAuth {

    /** 权限ID */
    private Long id;

    /** 文件ID */
    private Long fileId;

    /** 权限类型: user-用户, role-角色, dept-部门, userGrade-用户级别, deptGrade-部门级别, companyGrade-公司级别, owner-所有者 */
    private String authType;

    /** 权限对象ID */
    private String authObjId;

    /** 权限对象名称 */
    private String authObjName;

    /** 权限对象类型: user/role/dept/grade */
    private String authObjType;

    /** 读取权限: 0-否, 1-是 */
    private String readAuth;

    /** 下载权限: 0-否, 1-是 */
    private String downAuth;

    /** 编辑权限: 0-否, 1-是 */
    private String editAuth;

    /** 删除权限: 0-否, 1-是 */
    private String delAuth;

    /** 创建权限: 0-否, 1-是 */
    private String createAuth;

    /** 所有者权限: 0-否, 1-是 */
    private String ownerAuth;

    /** 日志读取权限: 0-否, 1-是 */
    private String loggerAuth;

    /** 继承权限标记: 0-非继承, 1-继承 */
    private String inheritFlag;

    /** 租户编码 */
    private String tenantCode;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 乐观锁版本号 */
    private Integer version;

    // ==================== Lombok @Data 手动生成的 getter/setter ====================

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }

    public String getAuthType() { return authType; }
    public void setAuthType(String authType) { this.authType = authType; }

    public String getAuthObjId() { return authObjId; }
    public void setAuthObjId(String authObjId) { this.authObjId = authObjId; }

    public String getAuthObjName() { return authObjName; }
    public void setAuthObjName(String authObjName) { this.authObjName = authObjName; }

    public String getAuthObjType() { return authObjType; }
    public void setAuthObjType(String authObjType) { this.authObjType = authObjType; }

    public String getReadAuth() { return readAuth; }
    public void setReadAuth(String readAuth) { this.readAuth = readAuth; }

    public String getDownAuth() { return downAuth; }
    public void setDownAuth(String downAuth) { this.downAuth = downAuth; }

    public String getEditAuth() { return editAuth; }
    public void setEditAuth(String editAuth) { this.editAuth = editAuth; }

    public String getDelAuth() { return delAuth; }
    public void setDelAuth(String delAuth) { this.delAuth = delAuth; }

    public String getCreateAuth() { return createAuth; }
    public void setCreateAuth(String createAuth) { this.createAuth = createAuth; }

    public String getOwnerAuth() { return ownerAuth; }
    public void setOwnerAuth(String ownerAuth) { this.ownerAuth = ownerAuth; }

    public String getLoggerAuth() { return loggerAuth; }
    public void setLoggerAuth(String loggerAuth) { this.loggerAuth = loggerAuth; }

    public String getInheritFlag() { return inheritFlag; }
    public void setInheritFlag(String inheritFlag) { this.inheritFlag = inheritFlag; }

    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    // Lombok @Builder 手动生成
    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final FileAuth instance = new FileAuth();

        public Builder id(Long id) { instance.id = id; return this; }
        public Builder fileId(Long fileId) { instance.fileId = fileId; return this; }
        public Builder authType(String authType) { instance.authType = authType; return this; }
        public Builder authObjId(String authObjId) { instance.authObjId = authObjId; return this; }
        public Builder authObjName(String authObjName) { instance.authObjName = authObjName; return this; }
        public Builder authObjType(String authObjType) { instance.authObjType = authObjType; return this; }
        public Builder readAuth(String readAuth) { instance.readAuth = readAuth; return this; }
        public Builder downAuth(String downAuth) { instance.downAuth = downAuth; return this; }
        public Builder editAuth(String editAuth) { instance.editAuth = editAuth; return this; }
        public Builder delAuth(String delAuth) { instance.delAuth = delAuth; return this; }
        public Builder createAuth(String createAuth) { instance.createAuth = createAuth; return this; }
        public Builder ownerAuth(String ownerAuth) { instance.ownerAuth = ownerAuth; return this; }
        public Builder loggerAuth(String loggerAuth) { instance.loggerAuth = loggerAuth; return this; }
        public Builder inheritFlag(String inheritFlag) { instance.inheritFlag = inheritFlag; return this; }
        public Builder tenantCode(String tenantCode) { instance.tenantCode = tenantCode; return this; }
        public Builder createBy(String createBy) { instance.createBy = createBy; return this; }
        public Builder createTime(LocalDateTime createTime) { instance.createTime = createTime; return this; }
        public Builder updateBy(String updateBy) { instance.updateBy = updateBy; return this; }
        public Builder updateTime(LocalDateTime updateTime) { instance.updateTime = updateTime; return this; }
        public Builder version(Integer version) { instance.version = version; return this; }

        public FileAuth build() { return instance; }
    }

    // Lombok @NoArgsConstructor / @AllArgsConstructor 手动生成
    public FileAuth() {}

    public FileAuth(Long id, Long fileId, String authType, String authObjId, String authObjName,
                    String authObjType, String readAuth, String downAuth, String editAuth,
                    String delAuth, String createAuth, String ownerAuth, String loggerAuth,
                    String inheritFlag, String tenantCode, String createBy, LocalDateTime createTime,
                    String updateBy, LocalDateTime updateTime, Integer version) {
        this.id = id;
        this.fileId = fileId;
        this.authType = authType;
        this.authObjId = authObjId;
        this.authObjName = authObjName;
        this.authObjType = authObjType;
        this.readAuth = readAuth;
        this.downAuth = downAuth;
        this.editAuth = editAuth;
        this.delAuth = delAuth;
        this.createAuth = createAuth;
        this.ownerAuth = ownerAuth;
        this.loggerAuth = loggerAuth;
        this.inheritFlag = inheritFlag;
        this.tenantCode = tenantCode;
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
        this.version = version;
    }

    // Lombok @Data 手动生成的 equals/hashCode/toString
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FileAuth)) return false;
        FileAuth that = (FileAuth) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "FileAuth{id=" + id + ", fileId=" + fileId + ", authType='" + authType + "'}";
    }

    // ==================== 权限类型常量 ====================

    /** 用户权限 */
    public static final String AUTH_TYPE_USER = "user";

    /** 角色权限 */
    public static final String AUTH_TYPE_ROLE = "role";

    /** 部门权限 */
    public static final String AUTH_TYPE_DEPT = "dept";

    /** 用户级别权限 */
    public static final String AUTH_TYPE_USER_GRADE = "userGrade";

    /** 部门级别权限 */
    public static final String AUTH_TYPE_DEPT_GRADE = "deptGrade";

    /** 公司级别权限 */
    public static final String AUTH_TYPE_COMPANY_GRADE = "companyGrade";

    /** 所有者权限 */
    public static final String AUTH_TYPE_OWNER = "owner";

    // ==================== 标志常量 ====================

    public static final String FLAG_YES = "1";
    public static final String FLAG_NO = "0";

    // ==================== 聚合根业务方法 ====================

    /**
     * 20260904-创建用户权限
     *
     * @param fileId 文件ID
     * @param userId 用户ID
     * @param userName 用户名
     * @param creator 创建人
     * @param tenantCode 租户编码
     * @return 新的权限实体
     */
    public static FileAuth createUserAuth(Long fileId, String userId, String userName,
                                          String creator, String tenantCode) {
        return FileAuth.builder()
                .fileId(fileId)
                .authType(AUTH_TYPE_USER)
                .authObjId(userId)
                .authObjName(userName)
                .authObjType("user")
                .readAuth(FLAG_NO)
                .downAuth(FLAG_NO)
                .editAuth(FLAG_NO)
                .delAuth(FLAG_NO)
                .createAuth(FLAG_NO)
                .ownerAuth(FLAG_NO)
                .loggerAuth(FLAG_NO)
                .inheritFlag(FLAG_NO)
                .tenantCode(tenantCode)
                .createBy(creator)
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 20260904-检查是否有读取权限
     *
     * @return true 表示有读取权限
     */
    public boolean hasReadAuth() {
        return FLAG_YES.equals(readAuth);
    }

    /**
     * 20260904-检查是否有下载权限
     *
     * @return true 表示有下载权限
     */
    public boolean hasDownAuth() {
        return FLAG_YES.equals(downAuth);
    }

    /**
     * 20260904-检查是否有编辑权限
     *
     * @return true 表示有编辑权限
     */
    public boolean hasEditAuth() {
        return FLAG_YES.equals(editAuth);
    }

    /**
     * 20260904-检查是否有删除权限
     *
     * @return true 表示有删除权限
     */
    public boolean hasDelAuth() {
        return FLAG_YES.equals(delAuth);
    }

    /**
     * 20260904-检查是否有创建权限
     *
     * @return true 表示有创建权限
     */
    public boolean hasCreateAuth() {
        return FLAG_YES.equals(createAuth);
    }

    /**
     * 20260904-检查是否为所有者
     *
     * @return true 表示是所有者
     */
    public boolean isOwner() {
        return FLAG_YES.equals(ownerAuth);
    }

    /**
     * 20260904-检查是否有日志读取权限
     *
     * @return true 表示有日志读取权限
     */
    public boolean hasLoggerAuth() {
        return FLAG_YES.equals(loggerAuth);
    }

    /**
     * 20260904-检查是否为继承权限
     *
     * @return true 表示是继承权限
     */
    public boolean isInherited() {
        return FLAG_YES.equals(inheritFlag);
    }

    /**
     * 20260904-授予读取权限
     */
    public void grantReadAuth() {
        this.readAuth = FLAG_YES;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-撤销读取权限
     */
    public void revokeReadAuth() {
        this.readAuth = FLAG_NO;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-授予下载权限
     */
    public void grantDownAuth() {
        this.downAuth = FLAG_YES;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-撤销下载权限
     */
    public void revokeDownAuth() {
        this.downAuth = FLAG_NO;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-授予编辑权限
     */
    public void grantEditAuth() {
        this.editAuth = FLAG_YES;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-撤销编辑权限
     */
    public void revokeEditAuth() {
        this.editAuth = FLAG_NO;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-授予删除权限
     */
    public void grantDelAuth() {
        this.delAuth = FLAG_YES;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-撤销删除权限
     */
    public void revokeDelAuth() {
        this.delAuth = FLAG_NO;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-授予创建权限
     */
    public void grantCreateAuth() {
        this.createAuth = FLAG_YES;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-撤销创建权限
     */
    public void revokeCreateAuth() {
        this.createAuth = FLAG_NO;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-授予所有者权限
     */
    public void grantOwnerAuth() {
        this.ownerAuth = FLAG_YES;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-撤销所有者权限
     */
    public void revokeOwnerAuth() {
        this.ownerAuth = FLAG_NO;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-授予日志读取权限
     */
    public void grantLoggerAuth() {
        this.loggerAuth = FLAG_YES;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-撤销日志读取权限
     */
    public void revokeLoggerAuth() {
        this.loggerAuth = FLAG_NO;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-标记为继承权限
     */
    public void markAsInherited() {
        this.inheritFlag = FLAG_YES;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-标记为非继承权限
     */
    public void markAsNotInherited() {
        this.inheritFlag = FLAG_NO;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-授予全部权限
     */
    public void grantAllAuth() {
        this.readAuth = FLAG_YES;
        this.downAuth = FLAG_YES;
        this.editAuth = FLAG_YES;
        this.delAuth = FLAG_YES;
        this.createAuth = FLAG_YES;
        this.ownerAuth = FLAG_YES;
        this.loggerAuth = FLAG_YES;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260904-撤销全部权限
     */
    public void revokeAllAuth() {
        this.readAuth = FLAG_NO;
        this.downAuth = FLAG_NO;
        this.editAuth = FLAG_NO;
        this.delAuth = FLAG_NO;
        this.createAuth = FLAG_NO;
        this.ownerAuth = FLAG_NO;
        this.loggerAuth = FLAG_NO;
        this.updateTime = LocalDateTime.now();
    }
}
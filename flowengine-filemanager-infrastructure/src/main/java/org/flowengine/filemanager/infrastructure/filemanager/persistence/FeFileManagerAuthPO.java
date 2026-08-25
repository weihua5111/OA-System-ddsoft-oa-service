package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-文件权限 PO
 * 20260401-完善：添加loggerAuth日志读取权限
 */
@Data
@TableName("fe_file_manager_auth")
public class FeFileManagerAuthPO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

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
    @TableField("read_auth")
    private String readAuth;

    /** 下载权限: 0-否, 1-是 */
    @TableField("down_auth")
    private String downAuth;

    /** 编辑权限: 0-否, 1-是 */
    @TableField("edit_auth")
    private String editAuth;

    /** 删除权限: 0-否, 1-是 */
    @TableField("del_auth")
    private String delAuth;

    /** 创建权限: 0-否, 1-是 */
    @TableField("create_auth")
    private String createAuth;

    /** 所有者权限: 0-否, 1-是 */
    @TableField("owner_auth")
    private String ownerAuth;

    /** 日志读取权限: 0-否, 1-是 */
    @TableField("logger_auth")
    private String loggerAuth;

    /** 继承权限标记: 0-非继承, 1-继承 */
    @TableField("inherit_flag")
    private String inheritFlag;

    /** 租户编码 */
    private String tenantCode;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 乐观锁版本号 */
    @Version
    private Integer version;

    // Lombok @Data 手动生成方法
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
    
    @Override
    public String toString() {
        return "FeFileManagerAuthPO{id=" + id + ", fileId=" + fileId + ", authType='" + authType + "'}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeFileManagerAuthPO)) return false;
        FeFileManagerAuthPO that = (FeFileManagerAuthPO) o;
        return id != null && id.equals(that.id);
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

/**
 * 20260328-陈伟华-文件权限授权 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "文件权限授权")
public class FeFileAuthGrantDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "授权对象类型：user=用户，role=角色，dept=部门")
    private String authObjType;

    @Schema(description = "授权对象ID")
    private String authObjId;

    @Schema(description = "授权对象名称")
    private String authObjName;

    @Schema(description = "可读权限")
    private String readAuth = "0";

    @Schema(description = "可下载权限")
    private String downAuth = "0";

    @Schema(description = "可编辑权限")
    private String editAuth = "0";

    @Schema(description = "可删除权限")
    private String delAuth = "0";

    @Schema(description = "可新建权限")
    private String createAuth = "0";

    @Schema(description = "拥有者权限")
    private String ownerAuth = "0";

    public FeFileAuthGrantDTO() {}

    public FeFileAuthGrantDTO(String authObjType, String authObjId, String authObjName,
                             String readAuth, String downAuth, String editAuth,
                             String delAuth, String createAuth, String ownerAuth) {
        this.authObjType = authObjType;
        this.authObjId = authObjId;
        this.authObjName = authObjName;
        this.readAuth = readAuth != null ? readAuth : "0";
        this.downAuth = downAuth != null ? downAuth : "0";
        this.editAuth = editAuth != null ? editAuth : "0";
        this.delAuth = delAuth != null ? delAuth : "0";
        this.createAuth = createAuth != null ? createAuth : "0";
        this.ownerAuth = ownerAuth != null ? ownerAuth : "0";
    }

    // Getter/Setter
    public String getAuthObjType() { return authObjType; }
    public void setAuthObjType(String authObjType) { this.authObjType = authObjType; }

    public String getAuthObjId() { return authObjId; }
    public void setAuthObjId(String authObjId) { this.authObjId = authObjId; }

    public String getAuthObjName() { return authObjName; }
    public void setAuthObjName(String authObjName) { this.authObjName = authObjName; }

    public String getReadAuth() { return readAuth != null ? readAuth : "0"; }
    public void setReadAuth(String readAuth) { this.readAuth = readAuth != null ? readAuth : "0"; }

    public String getDownAuth() { return downAuth != null ? downAuth : "0"; }
    public void setDownAuth(String downAuth) { this.downAuth = downAuth != null ? downAuth : "0"; }

    public String getEditAuth() { return editAuth != null ? editAuth : "0"; }
    public void setEditAuth(String editAuth) { this.editAuth = editAuth != null ? editAuth : "0"; }

    public String getDelAuth() { return delAuth != null ? delAuth : "0"; }
    public void setDelAuth(String delAuth) { this.delAuth = delAuth != null ? delAuth : "0"; }

    public String getCreateAuth() { return createAuth != null ? createAuth : "0"; }
    public void setCreateAuth(String createAuth) { this.createAuth = createAuth != null ? createAuth : "0"; }

    public String getOwnerAuth() { return ownerAuth != null ? ownerAuth : "0"; }
    public void setOwnerAuth(String ownerAuth) { this.ownerAuth = ownerAuth != null ? ownerAuth : "0"; }
}

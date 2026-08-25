package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.util.List;

/**
 * 20260328-陈伟华-文件分享请求 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "文件分享请求")
public class FeFileShareDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "文件ID（单文件分享）")
    private Long fileId;

    @Schema(description = "文件ID列表（批量分享）")
    private List<Long> fileIds;

    @Schema(description = "分享类型：1=内部 2=外部")
    private String shareType = "1";

    @Schema(description = "分享范围：1=所有文件 2=指定文件")
    private String shareRange = "1";

    @Schema(description = "分享密码（外部分享时有效）")
    private String password;

    @Schema(description = "生效时间")
    private String effectiveTime;

    @Schema(description = "过期时间")
    private String expireTime;

    @Schema(description = "允许下载")
    private String btnDown = "1";

    @Schema(description = "允许编辑")
    private String btnEdit = "0";

    @Schema(description = "允许另存")
    private String btnSaveas = "0";

    @Schema(description = "指定分享用户列表")
    private List<FeShareUserDTO> shareUsers;

    @Schema(description = "分享值（内部/外部链接）")
    private String shareValue;

    public FeFileShareDTO() {}

    public FeFileShareDTO(Long fileId, List<Long> fileIds, String shareType, String shareRange,
                         String password, String effectiveTime, String expireTime,
                         String btnDown, String btnEdit, String btnSaveas, List<FeShareUserDTO> shareUsers) {
        this.fileId = fileId;
        this.fileIds = fileIds;
        this.shareType = shareType != null ? shareType : "1";
        this.shareRange = shareRange != null ? shareRange : "1";
        this.password = password;
        this.effectiveTime = effectiveTime;
        this.expireTime = expireTime;
        this.btnDown = btnDown != null ? btnDown : "1";
        this.btnEdit = btnEdit != null ? btnEdit : "0";
        this.btnSaveas = btnSaveas != null ? btnSaveas : "0";
        this.shareUsers = shareUsers;
    }

    // Getter/Setter
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }

    public List<Long> getFileIds() { return fileIds; }
    public void setFileIds(List<Long> fileIds) { this.fileIds = fileIds; }

    public String getShareType() { return shareType != null ? shareType : "1"; }
    public void setShareType(String shareType) { this.shareType = shareType != null ? shareType : "1"; }

    public String getShareRange() { return shareRange != null ? shareRange : "1"; }
    public void setShareRange(String shareRange) { this.shareRange = shareRange != null ? shareRange : "1"; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getEffectiveTime() { return effectiveTime; }
    public void setEffectiveTime(String effectiveTime) { this.effectiveTime = effectiveTime; }

    public String getExpireTime() { return expireTime; }
    public void setExpireTime(String expireTime) { this.expireTime = expireTime; }

    public String getBtnDown() { return btnDown != null ? btnDown : "1"; }
    public void setBtnDown(String btnDown) { this.btnDown = btnDown != null ? btnDown : "1"; }

    public String getBtnEdit() { return btnEdit != null ? btnEdit : "0"; }
    public void setBtnEdit(String btnEdit) { this.btnEdit = btnEdit != null ? btnEdit : "0"; }

    public String getBtnSaveas() { return btnSaveas != null ? btnSaveas : "0"; }
    public void setBtnSaveas(String btnSaveas) { this.btnSaveas = btnSaveas != null ? btnSaveas : "0"; }

    public List<FeShareUserDTO> getShareUsers() { return shareUsers; }
    public void setShareUsers(List<FeShareUserDTO> shareUsers) { this.shareUsers = shareUsers; }

    public String getShareValue() { return shareValue; }
    public void setShareValue(String shareValue) { this.shareValue = shareValue; }
}

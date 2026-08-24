package org.flowengine.admin.application.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 菜单验证结果VO
 */
@Schema(description = "菜单验证结果")
public class SysMenuVerifyResultVO {

    /** 菜单ID */
    @Schema(description = "菜单ID")
    private Long menuId;

    /** 是否需要验证 */
    @Schema(description = "是否需要验证")
    private Boolean needVerify;

    /** 验证类型 */
    @Schema(description = "验证类型")
    private Integer verifyType;

    /** 是否已验证通过 */
    @Schema(description = "是否已验证通过")
    private Boolean verified;

    /** 验证消息 */
    @Schema(description = "验证消息")
    private String message;

    /** 验证Token */
    @Schema(description = "验证Token")
    private String verifyToken;

    /** 验证过期时间 */
    @Schema(description = "验证过期时间")
    private Long expireTime;

    public SysMenuVerifyResultVO() {}

    public Long getMenuId() { return menuId; }
    public void setMenuId(Long menuId) { this.menuId = menuId; }

    public Boolean getNeedVerify() { return needVerify; }
    public void setNeedVerify(Boolean needVerify) { this.needVerify = needVerify; }

    public Integer getVerifyType() { return verifyType; }
    public void setVerifyType(Integer verifyType) { this.verifyType = verifyType; }

    public Boolean getVerified() { return verified; }
    public void setVerified(Boolean verified) { this.verified = verified; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getVerifyToken() { return verifyToken; }
    public void setVerifyToken(String verifyToken) { this.verifyToken = verifyToken; }

    public Long getExpireTime() { return expireTime; }
    public void setExpireTime(Long expireTime) { this.expireTime = expireTime; }
}

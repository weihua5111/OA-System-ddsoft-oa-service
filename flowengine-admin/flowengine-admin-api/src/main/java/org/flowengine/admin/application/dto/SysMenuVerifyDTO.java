package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 菜单验证审批DTO
 */
@Schema(description = "菜单验证审批DTO")
public class SysMenuVerifyDTO {

    /** 菜单ID */
    @NotNull(message = "菜单ID不能为空")
    @Schema(description = "菜单ID")
    private Long menuId;

    /** 验证方式: password-密码验证 */
    @Schema(description = "验证方式")
    private String verifyType;

    /** 验证密码(密码验证时必填) */
    @Schema(description = "验证密码")
    private String password;

    /** 验证码(短信验证时必填) */
    @Schema(description = "验证码")
    private String code;

    public SysMenuVerifyDTO() {}

    public Long getMenuId() { return menuId; }
    public void setMenuId(Long menuId) { this.menuId = menuId; }

    public String getVerifyType() { return verifyType; }
    public void setVerifyType(String verifyType) { this.verifyType = verifyType; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
}

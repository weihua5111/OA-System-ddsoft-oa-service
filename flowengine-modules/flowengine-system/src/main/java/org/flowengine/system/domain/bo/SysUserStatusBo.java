package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 启用/停用用户 bo
 *
 * 单独建 bo 的原因同 {@link SysUserSettingsBo}：本接口只接收 userId 与 status，
 * 复用 SysUserBo 会被 userName/nickName 的 @NotBlank 拦下。
 */
@Data
public class SysUserStatusBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户 ID
     */
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /**
     * 账号状态（0正常 1停用）
     */
    @NotBlank(message = "用户状态不能为空")
    @Pattern(regexp = "^[01]$", message = "用户状态只能是 0 或 1")
    private String status;
}

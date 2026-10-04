package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 管理员重置密码 bo
 *
 * 单独建 bo 的原因同 {@link SysUserSettingsBo}：本接口只接收 userId 与 password，
 * 复用 SysUserBo 会被 userName/nickName 的 @NotBlank 拦下。
 */
@Data
public class SysUserResetPwdBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户 ID
     */
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /**
     * 新密码（明文，入参侧另有 @ApiEncrypt 加密传输）
     */
    @NotBlank(message = "新密码不能为空")
    private String password;
}

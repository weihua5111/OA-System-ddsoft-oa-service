package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 个人设置 bo（语言与主题）
 *
 * 单独建 bo 而不是复用 {@link SysUserBo}：本接口只接受 locale/themeSettings 两个字段，
 * 而 SysUserBo 的 userName/nickName 带 @NotBlank，@Validated 会把「只改主题」的请求判为非法。
 * 入参类型要与真实契约一致，否则约束写得再对也只在拒绝正常请求。
 */
@Data
public class SysUserSettingsBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 语言
     */
    @Size(max = 20, message = "语言长度不能超过{max}个字符")
    private String locale;

    /**
     * 主题设置（JSON 字符串）
     */
    private String themeSettings;
}

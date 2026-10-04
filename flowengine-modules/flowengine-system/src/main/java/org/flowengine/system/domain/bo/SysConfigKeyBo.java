package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 按 configKey 更新参数值 bo
 *
 * 单独建 bo 而不是复用 {@link SysConfigBo}：本接口只接收 configKey + configValue，
 * 而 SysConfigBo 的 configName 是 @NotBlank，@Validated 会把「只改一个开关值」的
 * 请求判为非法。SysConfigBo 的必填项没有分组，无法靠 groups 规避。
 */
@Data
public class SysConfigKeyBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 参数键名
     */
    @NotBlank(message = "参数键名不能为空")
    @Size(max = 100, message = "参数键名长度不能超过{max}个字符")
    private String configKey;

    /**
     * 参数键值
     */
    @NotBlank(message = "参数键值不能为空")
    private String configValue;
}

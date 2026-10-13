package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 登录页面完整设置 BO（接收前端保存请求）
 *
 * @author 陈伟华
 * @date 2026-08-12
 */
@Data
public class LoginSettingsBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 当前选中的模板 ID
     * 枚举值：system / default / feishu / modern / darktech / minimal / gradient / custom
     *
     * 20261013-chenweihua：新增 custom「全自定义」—— 不使用内置模板渲染，
     * 把未登录 / 登录失效时的落地路由交给管理员配置的任意站内页面。
     */
    @NotBlank(message = "activeTemplate 不能为空")
    @Pattern(
        regexp = "^(system|default|feishu|modern|darktech|minimal|gradient|custom)$",
        message = "activeTemplate 值不合法"
    )
    private String activeTemplate;

    /** 8 个模板的配置，key 为模板 ID */
    @NotNull(message = "templates 不能为空")
    private Map<String, LoginTemplateConfigBo> templates;
}

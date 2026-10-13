package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 登录页面完整设置 VO
 *
 * @author 陈伟华
 * @date 2026-08-12
 */
@Data
public class LoginSettingsVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 当前选中的模板 ID */
    private String activeTemplate;

    /** 8 个模板的配置，key 为模板 ID */
    private Map<String, LoginTemplateConfigVo> templates;
}

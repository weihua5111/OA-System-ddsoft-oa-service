package org.flowengine.app.web.domain.vo;

import lombok.Data;

/**
 * 主题配置VO
 */
@Data
public class SystemThemeConfigVo {
    private Long id;
    private String name;
    private String configKey;
    private String effectiveUser;
    private String effectiveDepartment;
    private String effectiveRole;
    private Integer enabled;
    private Integer isDefault;
    private String currentThemeId;
    private Object customTheme;
    private String createTime;
    private String updateTime;
}

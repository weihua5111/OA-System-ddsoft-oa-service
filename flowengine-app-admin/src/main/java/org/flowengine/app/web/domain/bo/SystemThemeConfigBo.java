package org.flowengine.app.web.domain.bo;

import lombok.Data;

/**
 * 主题配置BO
 */
@Data
public class SystemThemeConfigBo {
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
    private Integer pageNum;
    private Integer pageSize;
}

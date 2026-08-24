package org.flowengine.app.web.domain.vo;

import lombok.Data;

/**
 * 标签栏配置VO
 */
@Data
public class SystemTabbarConfigVo {
    private Long id;
    private String name;
    private String configKey;
    private String effectiveUser;
    private String effectiveDepartment;
    private String effectiveRole;
    private Integer enabled;
    private Integer isDefault;
    private Integer customButton;
    private Integer buttonHeight;
    private Object tabBarButtons;
    private Object customButtons;
    private String createTime;
    private String updateTime;
}

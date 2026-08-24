package org.flowengine.app.web.domain.vo;

import lombok.Data;

/**
 * 基础配置VO
 */
@Data
public class SystemBasicConfigVo {
    private Long id;
    private String name;
    private String configKey;
    private String effectiveUser;
    private String effectiveDepartment;
    private String effectiveRole;
    private Integer enabled;
    private Integer isDefault;
    private Long createUser;
    private String creator;
    private String createTime;
    private String updateTime;
}

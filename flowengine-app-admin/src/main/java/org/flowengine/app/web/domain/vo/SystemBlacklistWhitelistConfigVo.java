package org.flowengine.app.web.domain.vo;

import lombok.Data;

/**
 * 黑白名单配置VO
 */
@Data
public class SystemBlacklistWhitelistConfigVo {
    private Long id;
    private String name;
    private String effectiveUser;
    private String effectiveDepartment;
    private String effectiveRole;
    private Integer enabled;
    private Object blacklist;
    private Object whitelist;
    private String createTime;
    private String updateTime;
    private Long tenantId;
}

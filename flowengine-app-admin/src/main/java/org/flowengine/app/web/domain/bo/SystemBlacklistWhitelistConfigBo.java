package org.flowengine.app.web.domain.bo;

import lombok.Data;

/**
 * 黑白名单配置BO
 */
@Data
public class SystemBlacklistWhitelistConfigBo {
    private Long id;
    private String name;
    private String effectiveUser;
    private String effectiveDepartment;
    private String effectiveRole;
    private Integer enabled;
    private Object blacklist;
    private Object whitelist;
    private Integer pageNum;
    private Integer pageSize;
}

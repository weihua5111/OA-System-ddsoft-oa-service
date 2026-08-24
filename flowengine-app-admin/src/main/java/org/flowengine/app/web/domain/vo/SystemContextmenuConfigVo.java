package org.flowengine.app.web.domain.vo;

import lombok.Data;

/**
 * 右键菜单配置VO
 */
@Data
public class SystemContextmenuConfigVo {
    private Long id;
    private String name;
    private String effectiveUser;
    private String effectiveDepartment;
    private String effectiveRole;
    private Integer enabled;
    private Integer customContextMenu;
    private Object contextMenuItems;
    private Object customContextMenuItems;
    private Object excludedPages;
    private String createTime;
    private String updateTime;
    private Long tenantId;
}

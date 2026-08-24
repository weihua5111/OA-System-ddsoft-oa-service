package org.flowengine.app.web.domain.bo;

import lombok.Data;

/**
 * 右键菜单配置BO
 */
@Data
public class SystemContextmenuConfigBo {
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
    private Integer pageNum;
    private Integer pageSize;
}

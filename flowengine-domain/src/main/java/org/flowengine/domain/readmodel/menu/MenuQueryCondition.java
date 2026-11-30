package org.flowengine.domain.readmodel.menu;

import lombok.Data;

/**
 * 菜单查询条件
 *
 * ：菜单查询条件
 */
@Data
public class MenuQueryCondition {

    private String menuName;

    private String status;

    private String tenantId;

    private Long parentId;

    private String menuType;

    private String visible;
}

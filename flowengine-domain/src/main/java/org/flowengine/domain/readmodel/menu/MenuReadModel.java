package org.flowengine.domain.readmodel.menu;

import lombok.Data;
import lombok.Builder;
import java.time.LocalDateTime;

/**
 * 菜单读模型（只读快照）
 *
 * @author 陈伟华
 * @note 20260410-新增：菜单读模型
 */
@Data
@Builder
public class MenuReadModel {

    private Long menuId;

    private String menuName;

    private Long parentId;

    private Integer orderNum;

    private String path;

    private String component;

    private String query;

    private String isFrame;

    private String isCache;

    private String menuType;

    private String visible;

    private String status;

    private String perms;

    private String icon;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;

    private String remark;
}

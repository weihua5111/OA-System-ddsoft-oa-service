package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 右键菜单配置实体
 */
@Data
@TableName("system_contextmenu_config")
public class SystemContextmenuConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    /** 生效用户 */
    private String effectiveUser;

    /** 生效部门 */
    private String effectiveDepartment;

    /** 生效角色 */
    private String effectiveRole;

    /** 是否启用 */
    private Integer enabled;

    /** 20261120-chenweihua：映射 is_default 列（迁移 V20261120_02 已补列）——默认行(1)与表格行(0)分行存储，缺该映射无法按行类型读写/过滤 */
    private Integer isDefault;

    /** 是否启用自定义菜单 */
    private Integer customContextMenu;

    /** 菜单项JSON（系统预设） */
    private String contextMenuItems;

    /** 自定义菜单项JSON */
    private String customContextMenuItems;

    /** 排除页面URL数组JSON */
    private String excludedPages;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private String createUser;
    private String updateUser;
    private Long tenantId;

    @TableLogic
    private Integer delFlag;
}

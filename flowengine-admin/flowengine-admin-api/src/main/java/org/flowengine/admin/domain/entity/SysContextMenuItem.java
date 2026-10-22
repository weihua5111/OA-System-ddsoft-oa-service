package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 右键菜单项实体
 * 
 * <p>
 * 定义右键菜单的具体操作项
 */
@Data
@TableName("sys_context_menu_item")
public class SysContextMenuItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId
    private Long id;

    /** 右键菜单ID */
    private Long contextMenuId;

    /** 菜单项名称 */
    private String name;

    /** 图标 */
    private String icon;

    /** 
     * 动作类型: 
     * url-打开链接, 
     * function-执行函数, 
     * confirm-确认操作
     */
    private String actionType;

    /** 动作值 */
    private String actionValue;

    /** 排序 */
    private Integer sort;

    /** 状态（0=停用，1=启用） */
    private Integer status;

    /** 删除标记: 0-正常, 1-删除 */
    // 20261022-chenweihua：实表的软删列名是 is_deleted（smallint），不是 del_flag；
    // 字段类型随列类型改为 Integer，否则 MyBatis-Plus 写入时会因参数类型与列类型不符而报错。
    @TableLogic
    @TableField("is_deleted")
    private Integer delFlag;

    // ==================== 审计字段 ====================

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    // ==================== 常量定义 ====================

    /** 动作类型常量 */
    public static final class ActionType {
        /** 打开链接 */
        public static final String URL = "url";
        /** 执行函数 */
        public static final String FUNCTION = "function";
        /** 确认操作 */
        public static final String CONFIRM = "confirm";

        private ActionType() {}
    }

    /** 状态常量 */
    public static final class Status {
        /** 停用 */
        public static final int DISABLED = 0;
        /** 启用 */
        public static final int ENABLED = 1;

        private Status() {}
    }
}


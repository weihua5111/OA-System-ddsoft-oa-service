package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 右键菜单类型实体
 * 
 * <p>
 * 用于定义可复用的右键菜单配置，可绑定到多个菜单
 */
@Data
@TableName("sys_context_menu")
public class SysContextMenu implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId
    private Long id;

    /** 右键菜单名称 */
    private String name;

    /** 右键菜单编码 (唯一) */
    private String code;

    /** 绑定的菜单ID列表 (逗号分隔) */
    private String menuIds;

    /** 状态（0=停用，1=启用） */
    private Integer status;

    /** 右键菜单项列表（非数据库字段） */
    @TableField(exist = false)
    private List<SysContextMenuItem> items;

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

    /** 状态常量 */
    public static final class Status {
        /** 停用 */
        public static final int DISABLED = 0;
        /** 启用 */
        public static final int ENABLED = 1;

        private Status() {}
    }
}


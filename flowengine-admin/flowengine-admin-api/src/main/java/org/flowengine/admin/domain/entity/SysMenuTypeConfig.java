package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 菜单类型扩展配置实体
 * 
 * <p>
 * 扩展菜单类型的显示配置，如显示类型、悬浮位置等
 */
@Data
@TableName("sys_menu_type_config")
public class SysMenuTypeConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId
    private Long id;

    /** 菜单类型ID */
    private Long menuTypeId;

    /** 
     * 显示类型: 
     * hover-悬浮显示, 
     * rightclick-右键显示
     */
    private String displayType;

    /** 生效页面URL (支持正则表达式) */
    private String effectPage;

    /** 
     * 悬浮位置: 
     * left-center-左中, 
     * left-bottom-左下, 
     * right-center-右中, 
     * right-bottom-右下
     */
    private String floatPosition;

    /** 是否可移动: yes/no */
    private String isMovable;

    /** 是否默认收起: yes/no */
    private String isCollapsed;

    /** 删除标记: 0-正常, 1-删除 */
    @TableLogic
    private String delFlag;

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

    /** 显示类型常量 */
    public static final class DisplayType {
        /** 悬浮显示 */
        public static final String HOVER = "hover";
        /** 右键显示 */
        public static final String RIGHTCLICK = "rightclick";

        private DisplayType() {}
    }

    /** 悬浮位置常量 */
    public static final class FloatPosition {
        /** 左中 */
        public static final String LEFT_CENTER = "left-center";
        /** 左下 */
        public static final String LEFT_BOTTOM = "left-bottom";
        /** 右中 */
        public static final String RIGHT_CENTER = "right-center";
        /** 右下 */
        public static final String RIGHT_BOTTOM = "right-bottom";

        private FloatPosition() {}
    }

    /** 是否常量 */
    public static final class YesOrNo {
        /** 是 */
        public static final String YES = "yes";
        /** 否 */
        public static final String NO = "no";

        private YesOrNo() {}
    }
}


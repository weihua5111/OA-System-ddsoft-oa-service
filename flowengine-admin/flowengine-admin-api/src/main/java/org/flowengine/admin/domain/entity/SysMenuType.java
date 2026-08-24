package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 菜单类型实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_menu_type")
public class SysMenuType implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(value = "type_id", type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 类型信息 ====================
    private String name;

    @TableField(exist = false)
    private String code;

    @TableField(exist = false)
    private String description;

    // ==================== 扩展字段（兼容旧代码）====================
    @TableField("sub_name_one")
    private String subNameOne;

    @TableField("sub_name_two")
    private String subNameTwo;

    @TableField("sub_name_tre")
    private String subNameTre;

    @TableField("sub_name_one_color")
    private String subNameOneColor;

    private String color;

    @TableField("menu_local")
    private String menuLocal;

    @TableField("layout")
    private String layout;

    @TableField("icon_path")
    private String iconPath;

    @TableField("icon_local")
    private String iconLocal;

    @TableField("img_list")
    private String imgList;

    @TableField("font_size")
    private String fontSize;

    private String more;

    @TableField("more_counts")
    private Integer moreCounts;

    @TableField("more_css")
    private String moreCss;

    @TableField("push_type")
    private String pushType;

    @TableField("point_url")
    private String pointUrl;

    @TableField("window_width")
    private String windowWidth;

    @TableField("window_height")
    private String windowHeight;

    @TableField("display_type")
    private String displayType;

    @TableField("effect_page")
    private String effectPage;

    @TableField("float_position")
    private String floatPosition;

    @TableField("is_movable")
    private String isMovable;

    @TableField("is_collapsed")
    private String isCollapsed;

    @TableField("context_menu_id")
    private String contextMenuId;

    @TableField("order_num")
    private Integer orderNum;

    // ==================== 状态配置 ====================
    @TableField("is_default")
    private String isDefault;

    private String type;

    private String status;

    @TableField(exist = false)
    private Integer choose;

    public void setChoose(Integer choose) {
        this.choose = choose;
    }

    // 20260527-解决JS大数精度丢失：将id转为字符串返回
    @TableField(exist = false)
    private String idStr;

    public String getIdStr() {
        return idStr;
    }

    public void setIdStr(String idStr) {
        this.idStr = idStr;
    }

    // ==================== 扩展配置 ====================
    @TableField(exist = false)
    private String extend1;

    // 20260519-陈伟华-菜单管理100%对齐：支持菜单类型多配置数组回显（旧jees-系统configs行为）
    @TableField(exist = false)
    private List<SysMenuTypeConfig> configs;

    // ==================== 通用字段 ====================
    private String remark;

    @TableField(exist = false)
    private Long tenantId;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    // ==================== 常量定义 ====================
    public static final int STATUS_DISABLED = 0;
    public static final int STATUS_ENABLED = 1;
    public static final int CHOOSE_NO = 0;
    public static final int CHOOSE_YES = 1;

    // ==================== 兼容方法 ====================
    public Long getTypeId() {
        return this.id;
    }

    public void setTypeId(Long typeId) {
        this.id = typeId;
    }

    // ==================== 状态转换方法 ====================
    /**
     * 获取状态值（兼容String和Integer）
     */
    public int getStatusValue() {
        if (status == null) return STATUS_DISABLED;
        try {
            return Integer.parseInt(status);
        } catch (NumberFormatException e) {
            return STATUS_DISABLED;
        }
    }

    /**
     * 检查是否启用
     */
    public boolean isEnabled() {
        return getStatusValue() == STATUS_ENABLED;
    }

    /**
     * 检查是否禁用
     */
    public boolean isDisabled() {
        return getStatusValue() == STATUS_DISABLED;
    }
}

package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统菜单Domain实体
 * 参照oa-jees… Menu实体，保留核心字段
 */
@Data
@TableName("sys_menu")
public class SysMenuEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // 20261016-陈伟华-大数 ID 一律序列化为字符串：
    //   menu_id/parent_id/type 是 19 位雪花 ID，超出 JS Number.MAX_SAFE_INTEGER(2^53-1)，
    //   以 JSON number 下发会在浏览器 JSON.parse 阶段不可逆地丢精度
    //   （2056661566607929346 落到 double 是 ...344，字符串化后成为 ...300，库里已出现过该脏值），
    //   前端再把变形值提交回来，就会写脏 sys_menu.type / parent_id 与 sys_role_menu.menu_id。
    //   项目无全局 Long→String 的 Jackson 配置，故在实体字段级声明，覆盖所有直接返回本实体的接口
    //   （/fe/admin/sys/menu/**、/fe/menu/**）。反序列化方向不受影响（前端传字符串，Jackson 能解析回 Long）。
    @TableId("menu_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long menuId;

    /** 菜单名称 */
    private String menuName;

    /** 父菜单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    /** 父菜单ID列表（如0,1,2格式） */
    @TableField(exist = false)
    private String parentIds;

    /** 排序顺序 */
    private Integer sort;

    /** 菜单类型ID */
    @TableField("type")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long typeId;

    /** 路由地址 */
    private String path;

    /** 组件路径 */
    private String component;

    /** 路由名称（用于缓存） */
    private String routeName;

    /** 是否外链（0=否，1=是） */
    private String isFrame;

    /** 是否缓存（0=缓存，1=不缓存） */
    private String isCache;

    /** 菜单类型（0=目录，1=菜单，2=按钮） */
    private String menuType;

    /** 菜单状态（0=显示，1=隐藏） */
    private String visible;

    /** 菜单状态（0=正常，1=停用） */
    private String status;

    /** 权限标识 */
    private String perms;

    /** 图标 */
    private String icon;

    /** 删除标志（0=存在，1=删除） */
    private String delFlag;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;

    // ==================== 扩展字段（来自oa-jees… Menu实体） ====================

    /** 链接地址 */
    private String href;

    /** 链接目标 */
    private String target;

    /** 顶部菜单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long topMenuId;

    /** 应用图标 */
    private String appIcon;

    /** 是否折叠（0=不折叠，1=折叠） */
    private String isFolding;

    /** 折叠样式（0=自然下拉，1=应用模式，2=下拉展开） */
    private Integer foldingType;

    /** 菜单位置 */
    private String menuAddress;

    /** 菜单分类 */
    private String menuCategory;

    /** 是否在菜单中显示（0=隐藏，1=显示） */
    private Integer isShow;

    // 20260718-陈伟华-新增：打开方式（由用户在菜单节点编辑时选择：self=当前窗口、newPage=新窗口、modal=弹窗）
    /** 打开方式 */
    @TableField("open_way")
    private String openWay;

    /** 默认文字颜色 */
    @TableField(exist = false)
    private String color;

    /** 选中颜色 */
    @TableField(exist = false)
    private String selectedColor;

    /** 选中字体大小 */
    @TableField(exist = false)
    private Integer selectedFontSize;

    /** 默认字体大小 */
    @TableField(exist = false)
    private String fontSize;

    /** 验证类型 */
    @TableField(exist = false)
    private String reqType;

    /** 验证密码 */
    @TableField(exist = false)
    private String pwd;

    /** 微标显示 */
    @TableField(exist = false)
    private String microscale;

    /** 微标接口 */
    @TableField(exist = false)
    private String microscaleUrl;

    /** 微标格式 */
    @TableField(exist = false)
    private String forma;

    /** 微标位置 */
    @TableField(exist = false)
    private String site;

    /** 更多样式 */
    @TableField(exist = false)
    private String moreCss;

    /** 右键菜单ID（字符串兼容前端） */
    @TableField(exist = false)
    private String contextMenuId;

    /** 使用人员ID列表 */
    @TableField(exist = false)
    private List<Long> useUserIds;

    /** 使用部门ID列表 */
    @TableField(exist = false)
    private List<Long> useOfficeIds;

    /** 使用角色ID列表 */
    @TableField(exist = false)
    private List<Long> useRoleIds;

    /** 子菜单列表 */
    @TableField(exist = false)
    private List<SysMenuEntity> children;

    /** 是否有子菜单 */
    private Boolean hasChildren;

    // ==================== 菜单类型常量 ====================
    public static final String MENU_TYPE_DIR = "M";     // 目录
    public static final String MENU_TYPE_MENU = "C";    // 菜单
    public static final String MENU_TYPE_BUTTON = "F";  // 按钮

    // ==================== 显示状态常量 ====================
    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_HIDDEN = "1";
}

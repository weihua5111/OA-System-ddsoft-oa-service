package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置 - 市场应用分类配置实体
 * 参考旧版AppTypeSetting实现
 *
 */
@Data
@TableName("sys_market_app_classify")
public class MarketAppClassify implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 基本信息 ====================
    /** 分类名称 */
    private String name;

    /** 分类编码 */
    private String code;

    /** 分类图标 */
    private String icon;

    /** 父级ID */
    private Long parentId;

    /** 层级路径 */
    private String path;

    // ==================== 显示配置 ====================
    /** 是否显示，0-隐藏，1-显示 */
    private String isShow;

    /** 排序 */
    private Integer sort;

    /** PC版本设计 */
    private String head;

    /**
     * 选择应用
     *
     * <p>原字段名为 {@code select}，与 SQL 保留字冲突：MyBatis-Plus 生成的
     * {@code SELECT ... select ...} 不带引号，会直接语法错。改为 {@code selectApp}，
     * 落到 {@code select_app} 列 —— 与同结构的孪生表 {@code sys_app_classify.select_app}
     * 及 {@link AppClassifyEntity#selectApp} 保持一致。
     */
    private String selectApp;

    // ==================== 格式配置 ====================
    /** 背景颜色 */
    private String backgroundColor;

    /** 文字颜色 */
    private String textColor;

    /** 边框颜色 */
    private String borderColor;

    /** 圆角大小 */
    private Integer borderRadius;

    // ==================== 权限配置 ====================
    /** 关联用户ID(JSON数组) */
    private String userIds;

    /** 关联部门ID(JSON数组) */
    private String deptIds;

    /** 关联角色ID(JSON数组) */
    private String roleIds;

    // ==================== 通用字段 ====================
    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

    /** 创建者*/
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者*/
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志，0-未删除，1-已删除*/
    @TableLogic
    private String delFlag;

    // ==================== 常量定义 ====================
    public static final String SHOW = "1";
    public static final String HIDE = "0";
}


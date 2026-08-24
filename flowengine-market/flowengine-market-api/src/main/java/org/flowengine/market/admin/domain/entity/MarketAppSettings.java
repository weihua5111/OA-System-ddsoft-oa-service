package org.flowengine.market.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 应用市场设置实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_app_settings")
public class MarketAppSettings implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 名称 */
    private String name;

    /** Logo */
    private String logo;

    /** 描述 */
    private String description;

    /** 市场类型: 1-应用市场 2-表单市场 3-流程市场 */
    private String marketType;

    /** 市场菜单(JSON) */
    private String marketMenu;

    /** 轮播图1 */
    private String carousel1;

    /** 轮播图2 */
    private String carousel2;

    /** 轮播图3 */
    private String carousel3;

    /** 轮播图4 */
    private String carousel4;

    /** 表单设置类型 */
    private String formSettingType;

    /** 选择的表单 */
    private String selectedForm;

    /** 表单轮播图1 */
    private String formCarousel1;

    /** 表单轮播图2 */
    private String formCarousel2;

    /** 流程设置类型 */
    private String processSettingType;

    /** 选择的流程 */
    private String selectedProcess;

    /** 流程轮播图1 */
    private String processCarousel1;

    /** 流程轮播图2 */
    private String processCarousel2;

    /** 是否免登录: 0-否 1-是 */
    private Integer isFreeLogin;

    /** 状态: 0-未发布 1-已发布 */
    private Integer status;

    /** 排序 */
    private Integer sort;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    @TableLogic
    private Integer delFlag;
}

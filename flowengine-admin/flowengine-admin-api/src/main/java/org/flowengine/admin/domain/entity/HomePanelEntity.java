package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 首页面板模板实体
 * <p>
 * 用于管理首页面板模板，支持管理员创建模板并分配给用户/部门/角色
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("fe_home_panel")
public class HomePanelEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID (自增)
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 面板代码
     */
    private String panelCode;

    /**
     * 模板名称
     */
    private String panelName;

    /**
     * 面板配置(JSON格式)
     */
    private String panelConfig;

    /**
     * 是否默认 0-否 1-是
     */
    private String isDefault;

    /**
     * 创建用户ID
     */
    private String userId;

    /**
     * 创建者
     */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 删除标志（0:正常, 1:删除）
     */
    @TableLogic
    private String delFlag;

    /**
     * 租户编码
     */
    private String tenantCode;
}

package org.flowengine.appbusiness.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 业务专题实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_business_special")
public class FeBusinessSpecialPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 专题编码 */
    private String specialCode;

    /** 专题名称 */
    private String specialName;

    /** 专题类型 */
    private String specialType;

    /** 专题描述 */
    private String description;

    /** 专题图标 */
    private String icon;

    /** 封面图 */
    private String coverImage;

    /** 业务配置JSON */
    private String businessConfig;

    /** 登录配置JSON */
    private String loginConfig;

    /** 是否启用：0-禁用 1-启用 */
    private Boolean enabled;

    /** 是否需要登录：0-否 1-是 */
    private Boolean requireLogin;

    /** 排序 */
    private Integer sort;

    /** 备注 */
    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Boolean delFlag;
}
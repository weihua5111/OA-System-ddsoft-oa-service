package org.flowengine.configuration.domain.model.configuration.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-首页设置实体
 * 迁移自 jeespring-framework IndexSetting
 */
@Data
@Accessors(chain = true)
@TableName("sys_index_setting")
public class IndexSetting implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 设置ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 首页背景类型（列名 layout_type，避免 PostgreSQL 保留字 type） */
    @TableField("layout_type")
    private String layoutType;

    /** 首页背景值 */
    private String typeValue;

    /** 首页内容 */
    private String content;

    /** 专题类型 */
    private String thematicType;

    /** 专题栏目 */
    private String thematicColumn;

    /** 专题 */
    private String thematic;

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

    /** 删除标志 */
    @TableLogic
    private Integer delFlag;

    /** 租户编号 */
    private String tenantCode;
}

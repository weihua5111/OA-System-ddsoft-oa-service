package org.flowengine.business.domain.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 业务配置实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_business_config")
public class FeBusinessConfigPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 分类ID */
    private Long categoryId;

    /** 配置编码 */
    private String configCode;

    /** 配置名称 */
    private String configName;

    /** 配置键 */
    private String configKey;

    /** 配置值 */
    private String configValue;

    /** 配置类型：1-文本 2-数字 3-布尔 4-JSON 5-富文本 */
    private Integer configType;

    /** 配置分组 */
    private String configGroup;

    /** 是否系统内置：0-否 1-是 */
    private Boolean isSystem;

    /** 是否启用：0-禁用 1-启用 */
    private Boolean enabled;

    /** 排序 */
    private Integer sort;

    /** 备注 */
    private String remark;

    /** 扩展配置（JSON格式） */
    private String extConfig;

    /** 是否可导出：0-否 1-是 */
    private Boolean exportable;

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

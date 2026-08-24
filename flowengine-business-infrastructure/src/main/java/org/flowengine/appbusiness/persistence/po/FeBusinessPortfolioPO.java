package org.flowengine.appbusiness.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 业务组合实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_business_portfolio")
public class FeBusinessPortfolioPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 组合编码 */
    private String portfolioCode;

    /** 组合名称 */
    private String portfolioName;

    /** 组合类型：1-标准组合 2-定制组合 */
    private Integer portfolioType;

    /** 业务ID列表（JSON格式） */
    private String businessIds;

    /** 组合描述 */
    private String description;

    /** 配置JSON */
    private String configJson;

    /** 预览图 */
    private String previewImage;

    /** 是否启用：0-禁用 1-启用 */
    private Boolean enabled;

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
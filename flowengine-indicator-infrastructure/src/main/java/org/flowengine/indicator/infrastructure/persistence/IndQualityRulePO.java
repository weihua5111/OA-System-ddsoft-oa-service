package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 质量规则持久化对象（ind_quality_rule）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_quality_rule")
public class IndQualityRulePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String nature;

    private String rule;

    private String item;

    private Integer sortNo;

    private String tenantId;
}

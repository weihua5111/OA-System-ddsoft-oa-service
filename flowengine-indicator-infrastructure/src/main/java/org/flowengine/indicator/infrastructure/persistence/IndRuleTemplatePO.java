package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 预警规则模板持久化对象（ind_rule_template）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_rule_template")
public class IndRuleTemplatePO {

    /** 模板号（数字主键，契约 RuleTemplate.id 是 number） */
    @TableId(type = IdType.INPUT)
    private Integer id;

    private String type;

    private String name;

    private String tenantId;
}

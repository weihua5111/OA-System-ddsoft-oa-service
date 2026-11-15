package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 预警规则模板（契约 RuleTemplate）。id 是<b>数字</b>模板号（前端按 id-1 取名称），
 * 数据库是 integer 主键，直接用 Integer 承接，序列化为 JSON number 满足契约。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "预警规则模板")
public class IndRuleTemplate {

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer id;

    private String type;

    private String name;
}

package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 人才列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：name 模糊，其余精确。
 */
@Data
@Accessors(chain = true)
public class HrTalentQuery {

    /** 人才姓名（模糊） */
    private String name;

    /** 来源：internal / candidate */
    private String source;

    /** 内部员工 id */
    private Long userId;

    /** 绩效评级 */
    private String performance;

    /** 潜力评级 */
    private String potential;
}
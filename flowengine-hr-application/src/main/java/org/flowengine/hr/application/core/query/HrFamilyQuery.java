package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 家庭成员列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：name 模糊，userId/relation 精确。
 */
@Data
@Accessors(chain = true)
public class HrFamilyQuery {

    /** 员工 id */
    private Long userId;

    /** 成员姓名（模糊） */
    private String name;

    /** 与本人关系（精确） */
    private String relation;
}
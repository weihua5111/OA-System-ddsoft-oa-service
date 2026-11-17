package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 教育经历列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：school 模糊，userId/degree 精确。
 */
@Data
@Accessors(chain = true)
public class HrEducationQuery {

    /** 员工 id */
    private Long userId;

    /** 学校（模糊） */
    private String school;

    /** 学历/学位（精确） */
    private String degree;
}
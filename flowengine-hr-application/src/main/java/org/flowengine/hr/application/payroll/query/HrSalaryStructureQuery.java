package org.flowengine.hr.application.payroll.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 薪资结构列表查询条件（对齐仓储 selectPage 过滤能力：name 模糊/scope 精确）。
 * 20261117-chenweihua。
 */
@Data
@Accessors(chain = true)
public class HrSalaryStructureQuery {

    /** 结构名称（模糊） */
    private String name;

    /** 适用范围描述（精确） */
    private String scope;
}

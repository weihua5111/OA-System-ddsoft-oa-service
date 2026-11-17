package org.flowengine.hr.application.talent.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 绩效指标列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：definition 长文本与权重列不作过滤。
 */
@Data
@Accessors(chain = true)
public class HrPerfIndicatorQuery {

    /** 指标名称（精确） */
    private String name;

    /** 取数方式：manual / system / okr（精确） */
    private String dataSource;

    /** 适用序列：管理 / 专业 / 技术 / 操作（精确） */
    private String sequence;
}

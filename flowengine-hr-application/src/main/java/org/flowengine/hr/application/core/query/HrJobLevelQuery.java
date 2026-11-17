package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 职级列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：name 模糊，code/sequence 精确。
 */
@Data
@Accessors(chain = true)
public class HrJobLevelQuery {

    /** 职级编码（精确） */
    private String code;

    /** 职级名称（模糊） */
    private String name;

    /** 序列：管理 / 专业 / 技术 / 操作 */
    private String sequence;
}
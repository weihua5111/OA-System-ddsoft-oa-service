package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 变更留痕列表查询条件（对齐仓储 selectPage 过滤能力，按变更时间倒序）。
 * 20261117-chenweihua：entityName 模糊，其余精确；台账页按 entityId 追溯单条实体全部变更。
 */
@Data
@Accessors(chain = true)
public class HrChangeLogQuery {

    /** 实体类型 */
    private String entity;

    /** 实体 id */
    private Long entityId;

    /** 实体名称（模糊） */
    private String entityName;

    /** 变更字段名 */
    private String field;

    /** 来源单据标识 */
    private String sourceDoc;

    /** 操作人姓名（精确） */
    private String operator;
}
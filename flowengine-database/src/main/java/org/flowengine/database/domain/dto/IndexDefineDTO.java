package org.flowengine.database.domain.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 20261013-chenweihua: 索引定义。
 *
 * @author chenweihua
 */
@Data
public class IndexDefineDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 索引名。为空则由服务端按「表名_列名_idx」生成 */
    private String indexName;

    /** 目标表（建索引时必填） */
    private String tableName;

    /** 列名数组 */
    private List<String> columns;

    /** 是否唯一索引 */
    private Boolean unique;

    /**
     * partial index 的 WHERE 条件。
     *
     * <p>🔴 与 {@link ColumnDefineDTO#getDefaultValue()} 同类的风险：
     * 该字符串会拼进 {@code CREATE INDEX … WHERE …}，必须走
     * {@code IdentifierValidator.validateWhereCondition()} 的受限校验，不允许裸拼。</p>
     */
    private String whereCondition;
}
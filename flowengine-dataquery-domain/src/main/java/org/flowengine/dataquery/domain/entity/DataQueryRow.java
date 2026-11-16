package org.flowengine.dataquery.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 表格行数据（表 fe_data_query_data）。
 *
 * <p>20261116-chenweihua：vals 用「列下标字符串 → 单元格文本」，
 * 而不是「列名 → 值」—— 表头允许重名，按名称存会互相覆盖。
 */
@Data
@Accessors(chain = true)
public class DataQueryRow implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long queryId;

    /** 原始表格行号（1 起），便于溯源到 Excel 行 */
    private Integer rowNo;

    /** 列下标 → 单元格文本 */
    private Map<String, String> vals = new LinkedHashMap<>();

    /** 查询列取值归一化拼接（trim + 小写 + \u0001 分隔），等值索引 */
    private String matchKey;
}

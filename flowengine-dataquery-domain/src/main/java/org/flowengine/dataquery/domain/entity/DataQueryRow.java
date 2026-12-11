package org.flowengine.dataquery.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.rule.DataQueryRules;
import org.flowengine.dataquery.domain.value.ColumnDef;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 表格行数据（表 fe_data_query_data）。
 *
 * <p>：vals 用「列下标字符串 → 单元格文本」，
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

    /**
     * 查询列变更后按新顺序重算 match_key（归一化口径与入库拼键完全一致）。
     * 超过索引上限即拒绝：不重算的后果是「配置改了但查询查不到」，且没有任何报错提示。
     */
    public void rebuildMatchKey(List<ColumnDef> queryColumns) {
        String key = DataQueryRules.buildMatchKey(vals, queryColumns);
        if (key.length() > DataQueryCodes.MATCH_KEY_MAX_LENGTH) {
            throw new ServiceException(
                    "原表格第 " + rowNo + " 行的查询列取值合计 " + key.length()
                            + " 个字符，超过索引上限 " + DataQueryCodes.MATCH_KEY_MAX_LENGTH + " 个字符；"
                            + "请减少查询列或重新上传表格",
                    DataQueryCodes.BAD_REQUEST);
        }
        this.matchKey = key;
    }
}

package org.flowengine.dataquery.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.value.QueryCondition;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 查询日志（表 fe_data_query_log）。
 * 一条日志记录一次公开端查询请求，包括被拒绝的那类
 * （次数用完 / 已过期 / 条件不全），否则「为什么用户查不动」无从追查。
 */
@Data
@Accessors(chain = true)
public class DataQueryLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long queryId;

    /** user / ip */
    private String subjectType;

    /** userId 或 IP */
    private String subjectKey;

    /** 本次提交的条件（未归一化的原值） */
    private List<QueryCondition> conditions = new ArrayList<>();

    /** 命中行数 */
    private Integer resultCount;

    /** 是否扣了次数 */
    private String deducted;

    /** success / no_match / limit_exceeded / expired / disabled / bad_request / too_frequent / login_required */
    private String outcome;

    private Integer elapsedMs;

    private String ip;

    private LocalDateTime createTime;

    private String delFlag;

    private String tenantId;

    /** 日志里的条件值做长度截断：日志用于复盘「谁在查什么」，不需要保存整段超长文本 */
    public static List<QueryCondition> sanitizeConditions(List<QueryCondition> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            return List.of();
        }
        return conditions.stream()
                .map(item -> {
                    String value = item.getValue();
                    if (value != null && value.length() > DataQueryCodes.MAX_CONDITION_VALUE_LENGTH) {
                        value = value.substring(0, DataQueryCodes.MAX_CONDITION_VALUE_LENGTH);
                    }
                    return new QueryCondition(item.getIdx(), value);
                })
                .toList();
    }
}

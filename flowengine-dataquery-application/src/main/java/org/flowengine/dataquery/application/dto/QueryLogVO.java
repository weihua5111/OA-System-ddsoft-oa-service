package org.flowengine.dataquery.application.dto;

import org.flowengine.dataquery.domain.value.QueryCondition;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 查询日志出参。
 */
public record QueryLogVO(String id,
                         LocalDateTime createTime,
                         String subjectType,
                         String subjectKey,
                         List<QueryCondition> conditions,
                         int resultCount,
                         boolean deducted,
                         String outcome,
                         Integer elapsedMs,
                         String ip) implements Serializable {
}

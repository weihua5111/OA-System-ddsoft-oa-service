package org.flowengine.dataquery.application.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 列表行出参。id 用字符串出参，避免前端精度丢失。
 */
public record DataQueryListVO(String id,
                              String sysName,
                              String logoUrl,
                              String status,
                              Integer dataRowCount,
                              String createBy,
                              LocalDateTime createTime) implements Serializable {
}

package org.flowengine.dataquery.application.dto;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 配置详情出参（编辑页回显 / 详情页只读）。
 */
public record DataQueryDetailVO(String id,
                                String sysName,
                                String logoUrl,
                                String promptText,
                                Integer headerRow,
                                Integer startRow,
                                List<ColumnVO> resultColumns,
                                List<ColumnVO> queryColumns,
                                List<ColumnVO> columnNames,
                                Integer queryLimit,
                                LocalDateTime deadline,
                                boolean anonymous,
                                String status,
                                String fileName,
                                boolean hasSourceFile,
                                Integer dataRowCount,
                                String accessCode,
                                String createBy,
                                LocalDateTime createTime,
                                Integer version) implements Serializable {
}

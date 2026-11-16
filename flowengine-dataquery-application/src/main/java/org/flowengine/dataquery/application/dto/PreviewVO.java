package org.flowengine.dataquery.application.dto;

import java.io.Serializable;
import java.util.List;

/**
 * 表格预解析出参：可选列 + 数据行数 + 前几行样例。
 * 20261116-chenweihua：样例行用于让用户确认「表头行 / 开始行」是否设对了，
 * 比只看列名可靠得多（表头行设错时列名会变成数据）。
 */
public record PreviewVO(List<ColumnVO> columns,
                        int totalRows,
                        List<List<String>> sampleRows) implements Serializable {
}

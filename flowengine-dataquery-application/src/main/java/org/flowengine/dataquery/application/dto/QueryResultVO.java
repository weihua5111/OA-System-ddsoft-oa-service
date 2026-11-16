package org.flowengine.dataquery.application.dto;

import java.io.Serializable;
import java.util.List;

/**
 * 公开查询结果出参。
 *
 * <p>rows 是「已按结果列顺序排好的字符串数组」，前端直接按表头渲染即可；
 * 不返回 [{列名:值}] 的对象数组，是因为重名列做键会互相覆盖。
 */
public record QueryResultVO(List<ColumnVO> resultColumns,
                            List<List<String>> rows,
                            int resultCount,
                            boolean truncated,
                            Integer remaining) implements Serializable {
}

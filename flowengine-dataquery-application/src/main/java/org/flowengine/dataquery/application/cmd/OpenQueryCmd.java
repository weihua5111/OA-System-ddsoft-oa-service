package org.flowengine.dataquery.application.cmd;

import org.flowengine.dataquery.domain.value.QueryCondition;

import java.io.Serializable;
import java.util.List;

/**
 * 公开端查询提交体：{@code {"conditions":[{"idx":0,"value":"张三"}]}}。
 */
public record OpenQueryCmd(List<QueryCondition> conditions) implements Serializable {
}

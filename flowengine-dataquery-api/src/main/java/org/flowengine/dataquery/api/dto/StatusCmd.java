package org.flowengine.dataquery.api.dto;

import java.io.Serializable;

/** 启停用提交体 */
public record StatusCmd(String id, String status) implements Serializable {
}

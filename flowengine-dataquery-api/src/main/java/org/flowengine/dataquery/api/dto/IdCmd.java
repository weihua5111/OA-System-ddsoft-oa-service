package org.flowengine.dataquery.api.dto;

import java.io.Serializable;

/** 单 id 提交体（雪花 id 按字符串传） */
public record IdCmd(String id) implements Serializable {
}

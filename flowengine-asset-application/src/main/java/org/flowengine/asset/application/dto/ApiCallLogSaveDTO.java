package org.flowengine.asset.application.dto;

/** 开放 API 调用日志 Append-only；无 revision，应用层不提供 UPDATE/DELETE；record 只做入参，不带业务行为。 */
public record ApiCallLogSaveDTO() {
}

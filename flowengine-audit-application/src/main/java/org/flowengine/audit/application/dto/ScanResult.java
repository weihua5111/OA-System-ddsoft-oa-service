package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.SodScanLog;

/** 扫描结果：冲突数、新增冲突数与扫描日志。 */
public record ScanResult(int conflictCount, int newConflictCount, SodScanLog log) {
}

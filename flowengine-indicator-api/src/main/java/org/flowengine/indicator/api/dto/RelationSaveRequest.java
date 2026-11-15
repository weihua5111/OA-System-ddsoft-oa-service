package org.flowengine.indicator.api.dto;

import org.flowengine.indicator.domain.model.IndRelation;

/**
 * 20261115-chenweihua
 * 保存/删除指标关系请求体（契约 relationSave：{id, relation, remove?}）。remove=true 表示删除。
 */
public record RelationSaveRequest(String id, IndRelation relation, Boolean remove) {
}
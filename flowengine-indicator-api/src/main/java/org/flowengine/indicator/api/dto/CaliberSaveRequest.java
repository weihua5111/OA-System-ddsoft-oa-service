package org.flowengine.indicator.api.dto;

import org.flowengine.indicator.domain.model.IndCaliberPayload;

/**
 * 保存口径请求体（契约 caliberSave：{id, caliber:{name,...}}）。
 * caliber 用全装箱补丁 IndCaliberPayload：布尔 null＝不改，区分「未传」与 false。
 */
public record CaliberSaveRequest(String id, IndCaliberPayload caliber) {
}
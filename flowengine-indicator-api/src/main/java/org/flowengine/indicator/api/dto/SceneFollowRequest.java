package org.flowengine.indicator.api.dto;

/**
 * 20261115-chenweihua
 * 关注场景请求体（契约 sceneFollow：{id, followed}）。显式设置，非取反。
 */
public record SceneFollowRequest(String id, Boolean followed) {
}
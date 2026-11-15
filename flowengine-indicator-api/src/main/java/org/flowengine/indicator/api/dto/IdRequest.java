package org.flowengine.indicator.api.dto;

/**
 * 20261115-chenweihua
 * 仅携带 id 的写请求体（删除/启停/收藏/订阅启停等）。
 * 路径已带 id 时请求体可缺省，以路径 id 为准。
 */
public record IdRequest(String id) {
}
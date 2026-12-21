package org.flowengine.asset.domain.model.query;

/** DCIM 通用列表条件；record 只做入参，避免查询对象被写操作复用。 */
public record DcimQuery(String keyword, String status, String refId) {
}

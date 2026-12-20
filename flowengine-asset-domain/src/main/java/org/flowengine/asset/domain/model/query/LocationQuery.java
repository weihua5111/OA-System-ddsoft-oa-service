package org.flowengine.asset.domain.model.query;

public record LocationQuery(String keyword, String status, String type, Long parentId) {
}

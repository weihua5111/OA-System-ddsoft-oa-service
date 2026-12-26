package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.AuthorityItem;
import org.flowengine.audit.domain.model.entity.AuthorityMatrix;

import java.util.List;

/** 授权矩阵详情：主档 + 事项明细。 */
public record AuthorityMatrixDetail(AuthorityMatrix matrix, List<AuthorityItem> items) {
}

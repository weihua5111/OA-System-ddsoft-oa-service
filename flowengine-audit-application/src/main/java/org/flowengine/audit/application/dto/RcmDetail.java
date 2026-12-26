package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.Rcm;
import org.flowengine.audit.domain.model.entity.RcmItem;
import org.flowengine.audit.domain.model.stat.RcmCoverage;

import java.util.List;

/**
 * RCM 详情：主档 + 明细 + 覆盖分析。
 */
public record RcmDetail(Rcm rcm, List<RcmItem> items, RcmCoverage coverage) {
}
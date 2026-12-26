package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.CsaQuestion;
import org.flowengine.audit.domain.model.entity.CsaScheme;
import org.flowengine.audit.domain.model.entity.CsaTask;

import java.util.List;

/**
 * CSA 方案详情：主档 + 题目 + 任务。
 */
public record CsaSchemeDetail(CsaScheme scheme, List<CsaQuestion> questions, List<CsaTask> tasks) {
}

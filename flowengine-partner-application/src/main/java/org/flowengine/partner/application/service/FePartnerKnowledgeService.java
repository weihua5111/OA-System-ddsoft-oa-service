package org.flowengine.partner.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerKnowledge;

/**
 * 知识库条目应用服务（契约 05 卷 §5.4 专项族 service，只读投影仅 list 端点）。
 * 20261116-chenweihua：usageCount/hot 派生字段由工单 kb_ids 实时聚合填充
 * （demo kbUsage / KB_HOT_USAGE 同口径），不是人工计数。
 */
public interface FePartnerKnowledgeService {

    /** 知识库分页（无筛选参数；派生引用次数/高频标记随出参填充） */
    PageResult<FePartnerKnowledge> page(int pageNum, int pageSize);
}
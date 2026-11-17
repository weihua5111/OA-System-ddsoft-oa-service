package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerKnowledge;

import java.util.Collection;

/**
 * 知识库条目仓储端口（契约 05 卷 §5.4 专项族 service）。
 * 20261116-chenweihua：契约只读投影（仅 list 端点 + selectById 供 link-knowledge 校验）；
 * insert/update/deleteByIds 为端口完整性保留（后续期次补创建入口时用），本期服务层不调用。
 */
public interface FePartnerKnowledgeRepository {

    PageResult<FePartnerKnowledge> selectPage(int pageNum, int pageSize);

    FePartnerKnowledge selectById(Long id);

    Long insert(FePartnerKnowledge entity);

    int update(FePartnerKnowledge entity);

    int deleteByIds(Collection<Long> ids);
}
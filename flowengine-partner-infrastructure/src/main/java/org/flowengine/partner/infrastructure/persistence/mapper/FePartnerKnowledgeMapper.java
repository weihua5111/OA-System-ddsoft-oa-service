package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerKnowledgePO;

/**
 * 20261116-chenweihua
 * 知识库条目 Mapper（fe_partner_knowledge，迁移 40）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerKnowledgeMapper extends BaseMapper<FePartnerKnowledgePO> {
}
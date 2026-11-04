package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractTaskComment;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 合同任务评论Mapper
 *
 * <p>20261104-chenweihua 评论数用 selectMaps + GROUP BY 一次算完全任务的条数，
 * 不建计数列、也不逐任务 count(*)。</p>
 */
@Mapper
public interface SysContractTaskCommentMapper extends BaseMapperPlus<SysContractTaskComment, SysContractTaskComment> {
}

package org.flowengine.crm.infrastructure.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskCommentLikePO;

/**
 * CRM 任务评论点赞 Mapper。
 * 20261123-chenweihua：纯 CRUD，零 XML、零裸 SQL（规范 §1.4）。
 */
@Mapper
public interface FeCrmTaskCommentLikeMapper extends BaseMapperPlus<FeCrmTaskCommentLikePO, FeCrmTaskCommentLikePO> {
}
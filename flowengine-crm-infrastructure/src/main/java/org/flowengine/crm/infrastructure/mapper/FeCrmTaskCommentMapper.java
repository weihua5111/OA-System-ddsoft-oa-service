package org.flowengine.crm.infrastructure.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskCommentPO;

/**
 * CRM 任务评论 Mapper。
 * 20261123-chenweihua：纯 CRUD，零 XML、零裸 SQL（规范 §1.4）。
 */
@Mapper
public interface FeCrmTaskCommentMapper extends BaseMapperPlus<FeCrmTaskCommentPO, FeCrmTaskCommentPO> {
}
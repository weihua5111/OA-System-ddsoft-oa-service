package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAuditPO;

/**
 * 任务提交审计 Mapper（B-P1-02）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskAuditMapper extends BaseMapper<CollabTaskAuditPO> {
}
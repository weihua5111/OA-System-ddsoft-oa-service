package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskRelationPO;

/**
 * 关联单据 Mapper（B-P4-03）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskRelationMapper extends BaseMapper<CollabTaskRelationPO> {
}
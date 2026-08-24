package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskClaimPO;

/**
 * 抢单池 Mapper（B-P3-03）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskClaimMapper extends BaseMapper<CollabTaskClaimPO> {
}
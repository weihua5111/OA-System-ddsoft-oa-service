package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskShareLogPO;

/**
 * 分享访问日志 Mapper（B-P3-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskShareLogMapper extends BaseMapper<CollabTaskShareLogPO> {
}
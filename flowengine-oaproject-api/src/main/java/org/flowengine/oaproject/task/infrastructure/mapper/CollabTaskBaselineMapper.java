package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskBaselinePO;

/**
 * 多版本基线 Mapper（B-P2-05）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskBaselineMapper extends BaseMapper<CollabTaskBaselinePO> {
}
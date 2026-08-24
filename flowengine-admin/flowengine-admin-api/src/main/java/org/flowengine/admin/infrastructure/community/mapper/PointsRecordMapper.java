package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.community.entity.PointsRecordEntity;

/**
 * 积分流水 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface PointsRecordMapper extends BaseMapper<PointsRecordEntity> {
}
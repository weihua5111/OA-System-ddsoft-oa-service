package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.PointsRecordPO;

import java.util.List;
import java.util.Map;

@Mapper
public interface PointsRecordMapper extends BaseMapper<PointsRecordPO> {

    List<Map<String, Object>> selectByUserId(@Param("userId") Long userId,
                                              @Param("offset") int offset,
                                              @Param("limit") int limit);

    int countByUserId(@Param("userId") Long userId);
}

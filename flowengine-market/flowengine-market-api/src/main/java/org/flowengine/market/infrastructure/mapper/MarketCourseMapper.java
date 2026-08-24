package org.flowengine.market.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.market.infrastructure.persistence.MarketCoursePO;

/**
 * 课程信息Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketCourseMapper extends BaseMapper<MarketCoursePO> {
}

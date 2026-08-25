package org.flowengine.market.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.market.admin.domain.entity.MarketCourse;

/**
 * 课程 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketCourseMapper extends BaseMapper<MarketCourse> {

    /**
     * 递增学员数
     */
    @Update("UPDATE market_course SET total_students = total_students + 1 WHERE id = #{id}")
    void incrementStudents(@Param("id") String id);
}

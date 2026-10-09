package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.reservation.infrastructure.persistence.FeRsvKbPO;

/**
 * 知识库 Mapper。
 * 20261007-chenweihua：浏览与有用计数走单条累加，不做「先查后写再回填」。
 */
@Mapper
public interface FeRsvKbMapper extends BaseMapper<FeRsvKbPO> {

    /**
     * 累加浏览次数。
     *
     * <p>浏览是高频无并发语义的写入：丢几个计数不影响任何业务判断，
     * 却要为「先查出来 +1 再写回」付出一次读、一次写与并发冲突的代价。
     *
     * @param id 条目主键
     * @return 影响行数
     */
    @Update("UPDATE fe_rsv_kb SET view_count = view_count + 1, update_time = NOW() "
            + "WHERE id = #{id} AND del_flag = '0'")
    int increaseViewCount(@Param("id") Long id);

    /**
     * 累加「有用」次数。
     *
     * @param id 条目主键
     * @return 影响行数
     */
    @Update("UPDATE fe_rsv_kb SET helpful_count = helpful_count + 1, update_time = NOW() "
            + "WHERE id = #{id} AND del_flag = '0'")
    int increaseHelpfulCount(@Param("id") Long id);
}
package org.flowengine.workflow.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.portal.persistence.HomeCarouselPO;

import java.util.List;

/**
 * 首页轮播图Mapper接口
 */
@Mapper
public interface HomeCarouselMapper extends BaseMapper<HomeCarouselPO> {

    /**
     * 查询已启用的轮播图列表（按排序值升序）
     */
    @Select("SELECT * FROM fe_home_carousel WHERE del_flag = 0 AND status = 1 ORDER BY sort_order ASC")
    List<HomeCarouselPO> selectActiveList();

    /**
     * 根据ID查询轮播图
     */
    @Select("SELECT * FROM fe_home_carousel WHERE id = #{id} AND del_flag = 0")
    HomeCarouselPO selectById(@Param("id") Long id);

    /**
     * 查询所有轮播图列表（包含已禁用的，按排序值升序）
     */
    @Select("SELECT * FROM fe_home_carousel WHERE del_flag = 0 ORDER BY sort_order ASC")
    List<HomeCarouselPO> selectAllList();
}

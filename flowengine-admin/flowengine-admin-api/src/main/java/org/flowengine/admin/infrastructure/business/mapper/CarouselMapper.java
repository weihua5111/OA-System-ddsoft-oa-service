package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.entity.CarouselEntity;

import java.util.List;

/**
 * 轮播图 Mapper 接口
 *
 * @author 陈伟华
 */
@Mapper
public interface CarouselMapper extends BaseMapper<CarouselEntity> {

    /**
     * 查询已启用的轮播图列表
     */
    List<CarouselEntity> selectEnabledList();

    /**
     * 根据类型查询轮播图列表
     */
    List<CarouselEntity> selectByType(@Param("type") String type);

    /**
     * 根据类型查询已启用的轮播图列表
     */
    List<CarouselEntity> selectEnabledByType(@Param("type") String type);

    /**
     * 查询所有轮播图(按排序)
     */
    List<CarouselEntity> selectAllOrderBySort();

    /**
     * 分页查询轮播图列表
     */
    List<CarouselEntity> selectPageList(
            @Param("offset") Long offset,
            @Param("limit") Long limit,
            @Param("keyword") String keyword,
            @Param("type") String type,
            @Param("status") Integer status
    );

    /**
     * 统计轮播图数量
     */
    Integer countPageList(
            @Param("keyword") String keyword,
            @Param("type") String type,
            @Param("status") Integer status
    );

    /**
     * 根据ID列表查询
     */
    List<CarouselEntity> selectByIds(@Param("ids") List<Long> ids);

    /**
     * 查询最大排序值
     */
    Integer selectMaxSort(@Param("type") String type);
}

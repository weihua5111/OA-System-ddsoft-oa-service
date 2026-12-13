package org.flowengine.infrastructure.carousel.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.domain.model.carousel.entity.CarouselImage;
import org.flowengine.infrastructure.carousel.persistence.CarouselImagePO;

import java.util.List;

/**
 * 轮播图图片 Mapper 接口
 */
@Mapper
public interface CarouselImageMapper extends BaseMapper<CarouselImagePO> {

    /**
     * 根据轮播图ID查询所有图片
     */
    List<CarouselImage> findByCarouselId(@Param("carouselId") Long carouselId);

    /**
     * 统计图片数量
     */
    int countByCarouselId(@Param("carouselId") Long carouselId);
}

package org.flowengine.infrastructure.carousel.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.domain.model.carousel.entity.Carousel;
import org.flowengine.infrastructure.carousel.persistence.CarouselPO;

import java.util.List;

/**
 * 轮播图 Mapper 接口
 */
@Mapper
public interface CarouselMapper extends BaseMapper<CarouselPO> {

    /**
     * 查询轮播图列表（带图片数量统计）
     */
    List<Carousel> findListWithImageCount(@Param("carousel") Carousel carousel);
}

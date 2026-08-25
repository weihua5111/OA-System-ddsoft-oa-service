package org.flowengine.domain.model.carousel.repository;

import org.flowengine.domain.model.carousel.entity.Carousel;
import org.flowengine.domain.model.carousel.entity.CarouselImage;

import java.util.List;
import java.util.Optional;

/**
 * 20260328-陈伟华-轮播图仓储接口
 */
public interface CarouselRepository {

    // ==================== Carousel 操作 ====================

    /**
     * 保存轮播图
     */
    Carousel save(Carousel carousel);

    /**
     * 根据ID查询轮播图
     */
    Optional<Carousel> findById(Long id);

    /**
     * 查询所有轮播图
     */
    List<Carousel> findAll(Carousel query);

    /**
     * 查询轮播图列表（带图片数量统计）
     */
    List<Carousel> findListWithImageCount(Carousel query);

    /**
     * 更新轮播图
     */
    Carousel update(Carousel carousel);

    /**
     * 根据ID删除轮播图
     */
    boolean deleteById(Long id);

    /**
     * 批量删除轮播图
     */
    boolean deleteByIds(Long[] ids);

    /**
     * 更新轮播图状态
     */
    int updateStatus(Long id, Integer status);

    /**
     * 根据名称查询轮播图
     */
    Optional<Carousel> findByName(String name);

    // ==================== CarouselImage 操作 ====================

    /**
     * 保存轮播图图片
     */
    CarouselImage saveImage(CarouselImage image);

    /**
     * 根据ID查询图片
     */
    Optional<CarouselImage> findImageById(Long id);

    /**
     * 查询轮播图的所有图片
     */
    List<CarouselImage> findImagesByCarouselId(Long carouselId);

    /**
     * 更新轮播图图片
     */
    CarouselImage updateImage(CarouselImage image);

    /**
     * 根据ID删除图片
     */
    boolean deleteImageById(Long id);

    /**
     * 统计轮播图的图片数量
     */
    int countImagesByCarouselId(Long carouselId);
}

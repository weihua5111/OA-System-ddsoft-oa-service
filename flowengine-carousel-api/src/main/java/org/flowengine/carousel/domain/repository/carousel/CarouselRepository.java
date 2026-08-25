package org.flowengine.carousel.domain.repository.carousel;

import org.flowengine.carousel.domain.model.carousel.aggregate.Carousel;
import org.flowengine.carousel.domain.model.carousel.aggregate.CarouselItem;

import java.util.List;
import java.util.Optional;

/**
 * 轮播图仓储接口
 * 定义轮播图的持久化操作
 *
 * @author 陈伟华 Team
 */
public interface CarouselRepository {

    // ==================== Carousel 操作 ====================

    /**
     * 根据ID查询轮播图
     */
    Optional<Carousel> findById(String carouselId);

    /**
     * 根据编码查询轮播图
     */
    Optional<Carousel> findByCode(String carouselCode);

    /**
     * 根据分类查询轮播图列表
     */
    List<Carousel> findByCategory(String categoryCode);

    /**
     * 查询所有启用的轮播图
     */
    List<Carousel> findAllEnabled();

    /**
     * 查询已发布的轮播图
     */
    List<Carousel> findPublished();

    /**
     * 保存轮播图
     */
    Carousel save(Carousel carousel);

    /**
     * 更新轮播图
     */
    Carousel update(Carousel carousel);

    /**
     * 删除轮播图（软删除）
     */
    void deleteById(String carouselId);

    /**
     * 校验编码是否存在
     */
    boolean existsByCode(String carouselCode);

    // ==================== CarouselItem 操作 ====================

    /**
     * 根据ID查询轮播项
     */
    Optional<CarouselItem> findItemById(String itemId);

    /**
     * 根据轮播图ID查询轮播项列表
     */
    List<CarouselItem> findItemsByCarouselId(String carouselId);

    /**
     * 查询启用的轮播项
     */
    List<CarouselItem> findEnabledItemsByCarouselId(String carouselId);

    /**
     * 保存轮播项
     */
    CarouselItem saveItem(CarouselItem item);

    /**
     * 更新轮播项
     */
    CarouselItem updateItem(CarouselItem item);

    /**
     * 删除轮播项
     */
    void deleteItemById(String itemId);

    /**
     * 批量保存轮播项
     */
    List<CarouselItem> saveItems(List<CarouselItem> items);

    /**
     * 增加点击次数
     */
    void incrementClickCount(String itemId);
}

package org.flowengine.carousel.application.carousel.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.carousel.domain.model.carousel.aggregate.Carousel;
import org.flowengine.carousel.domain.model.carousel.aggregate.CarouselItem;
import org.flowengine.carousel.domain.service.carousel.CarouselDomainService;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 轮播图应用服务
 * <p>
 * 封装轮播图相关的业务用例，负责事务管理和用例编排。
 * Domain Service处理业务逻辑，Application Service处理事务边界。
 * </p>
 *
 * @author 陈伟华 Team
 */
@Slf4j
@RequiredArgsConstructor
public class CarouselDomainApplicationService {

    private final CarouselDomainService domainService;

    // ==================== 轮播图操作（需要事务） ====================

    /**
     * 创建轮播图
     */
    @Transactional(rollbackFor = Exception.class)
    public Carousel createCarousel(String carouselName, String carouselCode, String description,
                                   String categoryCode, Integer displayType, Long createBy,
                                   String createByName, String tenantId) {
        log.info("[CarouselDomainApplicationService] 创建轮播图, carouselCode={}", carouselCode);
        return domainService.createCarousel(carouselName, carouselCode, description,
            categoryCode, displayType, createBy, createByName, tenantId);
    }

    /**
     * 更新轮播图
     */
    @Transactional(rollbackFor = Exception.class)
    public Carousel updateCarousel(String carouselId, String carouselName, String description,
                                    Integer displayType, Integer autoPlay, Integer autoPlayInterval,
                                    Integer height, Integer indicatorType, Integer animationType,
                                    Long updateBy) {
        log.info("[CarouselDomainApplicationService] 更新轮播图, carouselId={}", carouselId);
        return domainService.updateCarousel(carouselId, carouselName, description,
            displayType, autoPlay, autoPlayInterval, height, indicatorType, animationType, updateBy);
    }

    /**
     * 发布轮播图
     */
    @Transactional(rollbackFor = Exception.class)
    public Carousel publishCarousel(String carouselId, Long operatorId) {
        log.info("[CarouselDomainApplicationService] 发布轮播图, carouselId={}", carouselId);
        return domainService.publishCarousel(carouselId, operatorId);
    }

    /**
     * 下线轮播图
     */
    @Transactional(rollbackFor = Exception.class)
    public void offlineCarousel(String carouselId, Long operatorId) {
        log.info("[CarouselDomainApplicationService] 下线轮播图, carouselId={}", carouselId);
        domainService.offlineCarousel(carouselId, operatorId);
    }

    /**
     * 删除轮播图
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteCarousel(String carouselId, Long operatorId) {
        log.info("[CarouselDomainApplicationService] 删除轮播图, carouselId={}", carouselId);
        domainService.deleteCarousel(carouselId, operatorId);
    }

    // ==================== 轮播项操作（需要事务） ====================

    /**
     * 添加轮播项
     */
    @Transactional(rollbackFor = Exception.class)
    public CarouselItem addItem(String carouselId, String title, String imageUrl,
                                 String videoUrl, String linkUrl, String linkType,
                                 String description, LocalDateTime startTime,
                                 LocalDateTime endTime, Long createBy) {
        log.info("[CarouselDomainApplicationService] 添加轮播项, carouselId={}", carouselId);
        return domainService.addItem(carouselId, title, imageUrl, videoUrl,
            linkUrl, linkType, description, startTime, endTime, createBy);
    }

    /**
     * 更新轮播项
     */
    @Transactional(rollbackFor = Exception.class)
    public CarouselItem updateItem(String itemId, String title, String imageUrl,
                                     String linkUrl, String linkType, String description,
                                     Boolean isEnabled, LocalDateTime startTime,
                                     LocalDateTime endTime, Long updateBy) {
        log.info("[CarouselDomainApplicationService] 更新轮播项, itemId={}", itemId);
        return domainService.updateItem(itemId, title, imageUrl, linkUrl, linkType,
            description, isEnabled, startTime, endTime, updateBy);
    }

    /**
     * 删除轮播项
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteItem(String itemId, Long operatorId) {
        log.info("[CarouselDomainApplicationService] 删除轮播项, itemId={}", itemId);
        domainService.deleteItem(itemId, operatorId);
    }

    /**
     * 批量更新轮播项排序
     */
    @Transactional(rollbackFor = Exception.class)
    public void reorderItems(String carouselId, List<String> itemIds) {
        log.info("[CarouselDomainApplicationService] 更新轮播项排序, carouselId={}, count={}",
            carouselId, itemIds.size());
        domainService.reorderItems(carouselId, itemIds);
    }

    /**
     * 记录点击
     */
    @Transactional(rollbackFor = Exception.class)
    public void recordClick(String itemId) {
        log.debug("[CarouselDomainApplicationService] 记录点击, itemId={}", itemId);
        domainService.recordClick(itemId);
    }

    // ==================== 查询方法（无需事务） ====================

    /**
     * 获取轮播图详情
     */
    public Carousel getCarouselDetail(String carouselId) {
        return domainService.getCarouselDetail(carouselId);
    }

    /**
     * 获取已发布的轮播图
     */
    public List<Carousel> getPublishedCarousels() {
        return domainService.getPublishedCarousels();
    }

    /**
     * 根据编码获取轮播图
     */
    public Carousel getCarouselByCode(String carouselCode) {
        return domainService.getCarouselByCode(carouselCode);
    }

    /**
     * 获取所有启用的轮播图
     */
    public List<Carousel> getAllEnabledCarousels() {
        return domainService.getAllEnabledCarousels();
    }
}

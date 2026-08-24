package org.flowengine.carousel.domain.service.carousel;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.carousel.domain.model.carousel.aggregate.Carousel;
import org.flowengine.carousel.domain.model.carousel.aggregate.CarouselItem;
import org.flowengine.carousel.domain.repository.carousel.CarouselRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 轮播图领域服务
 * 负责轮播图的业务逻辑处理
 *
 * @author 陈伟华 Team
 */
@Slf4j
public class CarouselDomainService {

    private final CarouselRepository carouselRepository;

    public CarouselDomainService(CarouselRepository carouselRepository) {
        this.carouselRepository = carouselRepository;
    }

    // ==================== 轮播图操作 ====================

    /**
     * 创建轮播图
     */
    public Carousel createCarousel(String carouselName, String carouselCode, String description,
                                   String categoryCode, Integer displayType, Long createBy,
                                   String createByName, String tenantId) {
        if (carouselRepository.existsByCode(carouselCode)) {
            throw new IllegalStateException("轮播图编码已存在: " + carouselCode);
        }

        Carousel carousel = Carousel.create(carouselName, carouselCode, description,
            categoryCode, displayType, createBy, tenantId);
        carousel.setCreateByName(createByName);

        Carousel saved = carouselRepository.save(carousel);
        log.info("轮播图创建成功: carouselId={}, carouselCode={}", saved.getCarouselId(), carouselCode);

        return saved;
    }

    /**
     * 更新轮播图
     */
    public Carousel updateCarousel(String carouselId, String carouselName, String description,
                                    Integer displayType, Integer autoPlay, Integer autoPlayInterval,
                                    Integer height, Integer indicatorType, Integer animationType,
                                    Long updateBy) {
        Optional<Carousel> carouselOpt = carouselRepository.findById(carouselId);
        if (carouselOpt.isEmpty()) {
            throw new IllegalArgumentException("轮播图不存在: " + carouselId);
        }

        Carousel carousel = carouselOpt.get();

        if (carouselName != null && !carouselName.trim().isEmpty()) {
            carousel.setCarouselName(carouselName);
        }
        if (description != null) {
            carousel.setDescription(description);
        }
        if (displayType != null) {
            carousel.setDisplayType(displayType);
        }
        if (autoPlay != null) {
            carousel.setAutoPlay(autoPlay == 1, autoPlayInterval);
        }
        if (height != null || indicatorType != null || animationType != null) {
            carousel.setStyle(height, indicatorType, animationType);
        }
        carousel.setUpdateBy(updateBy);
        carousel.setUpdateTime(LocalDateTime.now());

        Carousel updated = carouselRepository.update(carousel);
        log.info("轮播图更新成功: carouselId={}", carouselId);

        return updated;
    }

    /**
     * 发布轮播图
     */
    public Carousel publishCarousel(String carouselId, Long operatorId) {
        Optional<Carousel> carouselOpt = carouselRepository.findById(carouselId);
        if (carouselOpt.isEmpty()) {
            throw new IllegalArgumentException("轮播图不存在: " + carouselId);
        }

        Carousel carousel = carouselOpt.get();

        // 加载轮播项
        List<CarouselItem> items = carouselRepository.findItemsByCarouselId(carouselId);
        carousel.setItems(items);

        carousel.publish();

        Carousel published = carouselRepository.update(carousel);
        log.info("轮播图发布成功: carouselId={}", carouselId);

        return published;
    }

    /**
     * 下线轮播图
     */
    public void offlineCarousel(String carouselId, Long operatorId) {
        Optional<Carousel> carouselOpt = carouselRepository.findById(carouselId);
        if (carouselOpt.isEmpty()) {
            throw new IllegalArgumentException("轮播图不存在: " + carouselId);
        }

        Carousel carousel = carouselOpt.get();
        carousel.offline();
        carousel.setUpdateBy(operatorId);

        carouselRepository.update(carousel);
        log.info("轮播图下线成功: carouselId={}", carouselId);
    }

    /**
     * 删除轮播图
     */
    public void deleteCarousel(String carouselId, Long operatorId) {
        Optional<Carousel> carouselOpt = carouselRepository.findById(carouselId);
        if (carouselOpt.isEmpty()) {
            throw new IllegalArgumentException("轮播图不存在: " + carouselId);
        }

        Carousel carousel = carouselOpt.get();
        if (carousel.isPublished()) {
            throw new IllegalStateException("已发布的轮播图不允许删除，请先下线");
        }

        carousel.markDeleted();
        carouselRepository.deleteById(carouselId);
        log.info("轮播图删除成功: carouselId={}", carouselId);
    }

    // ==================== 轮播项操作 ====================

    /**
     * 添加轮播项
     */
    public CarouselItem addItem(String carouselId, String title, String imageUrl,
                                 String videoUrl, String linkUrl, String linkType,
                                 String description, LocalDateTime startTime,
                                 LocalDateTime endTime, Long createBy) {
        Optional<Carousel> carouselOpt = carouselRepository.findById(carouselId);
        if (carouselOpt.isEmpty()) {
            throw new IllegalArgumentException("轮播图不存在: " + carouselId);
        }

        CarouselItem item;
        if (videoUrl != null && !videoUrl.trim().isEmpty()) {
            item = CarouselItem.createVideo(carouselId, title, videoUrl, imageUrl, linkUrl, createBy);
        } else {
            item = CarouselItem.create(carouselId, title, imageUrl, linkUrl, linkType, createBy);
        }
        item.setDescription(description);
        item.setTimeRange(startTime, endTime);

        CarouselItem saved = carouselRepository.saveItem(item);
        log.info("轮播项添加成功: carouselId={}, itemId={}", carouselId, saved.getItemId());

        return saved;
    }

    /**
     * 更新轮播项
     */
    public CarouselItem updateItem(String itemId, String title, String imageUrl,
                                     String linkUrl, String linkType, String description,
                                     Boolean isEnabled, LocalDateTime startTime,
                                     LocalDateTime endTime, Long updateBy) {
        Optional<CarouselItem> itemOpt = carouselRepository.findItemById(itemId);
        if (itemOpt.isEmpty()) {
            throw new IllegalArgumentException("轮播项不存在: " + itemId);
        }

        CarouselItem item = itemOpt.get();

        if (title != null) {
            item.setTitle(title);
        }
        if (imageUrl != null) {
            item.setImageUrl(imageUrl);
        }
        if (linkUrl != null) {
            item.setLinkUrl(linkUrl);
        }
        if (linkType != null) {
            item.setLinkType(linkType);
        }
        if (description != null) {
            item.setDescription(description);
        }
        if (isEnabled != null) {
            item.setEnabled(isEnabled);
        }
        if (startTime != null || endTime != null) {
            item.setTimeRange(startTime, endTime);
        }
        item.setUpdateBy(updateBy);

        CarouselItem updated = carouselRepository.updateItem(item);
        log.info("轮播项更新成功: itemId={}", itemId);

        return updated;
    }

    /**
     * 删除轮播项
     */
    public void deleteItem(String itemId, Long operatorId) {
        Optional<CarouselItem> itemOpt = carouselRepository.findItemById(itemId);
        if (itemOpt.isEmpty()) {
            throw new IllegalArgumentException("轮播项不存在: " + itemId);
        }

        CarouselItem item = itemOpt.get();
        item.markDeleted();

        carouselRepository.deleteItemById(itemId);
        log.info("轮播项删除成功: itemId={}", itemId);
    }

    /**
     * 批量更新轮播项排序
     */
    public void reorderItems(String carouselId, List<String> itemIds) {
        for (int i = 0; i < itemIds.size(); i++) {
            Optional<CarouselItem> itemOpt = carouselRepository.findItemById(itemIds.get(i));
            if (itemOpt.isPresent()) {
                CarouselItem item = itemOpt.get();
                item.reorder(i + 1);
                carouselRepository.updateItem(item);
            }
        }
        log.info("轮播项排序更新成功: carouselId={}, count={}", carouselId, itemIds.size());
    }

    // ==================== 查询操作 ====================

    /**
     * 获取轮播图详情
     */
    public Carousel getCarouselDetail(String carouselId) {
        Optional<Carousel> carouselOpt = carouselRepository.findById(carouselId);
        if (carouselOpt.isEmpty()) {
            throw new IllegalArgumentException("轮播图不存在: " + carouselId);
        }

        Carousel carousel = carouselOpt.get();
        List<CarouselItem> items = carouselRepository.findEnabledItemsByCarouselId(carouselId);
        carousel.setItems(items);

        return carousel;
    }

    /**
     * 获取已发布的轮播图
     */
    public List<Carousel> getPublishedCarousels() {
        List<Carousel> carousels = carouselRepository.findPublished();
        for (Carousel carousel : carousels) {
            List<CarouselItem> items = carouselRepository.findEnabledItemsByCarouselId(carousel.getCarouselId());
            carousel.setItems(items);
        }
        return carousels;
    }

    /**
     * 根据编码获取轮播图
     */
    public Carousel getCarouselByCode(String carouselCode) {
        Optional<Carousel> carouselOpt = carouselRepository.findByCode(carouselCode);
        if (carouselOpt.isEmpty()) {
            throw new IllegalArgumentException("轮播图不存在: " + carouselCode);
        }

        Carousel carousel = carouselOpt.get();
        List<CarouselItem> items = carouselRepository.findEnabledItemsByCarouselId(carousel.getCarouselId());
        carousel.setItems(items);

        return carousel;
    }

    /**
     * 获取所有启用的轮播图
     */
    public List<Carousel> getAllEnabledCarousels() {
        return carouselRepository.findAllEnabled();
    }

    /**
     * 记录点击
     */
    public void recordClick(String itemId) {
        carouselRepository.incrementClickCount(itemId);
        log.debug("轮播项点击记录: itemId={}", itemId);
    }
}

package org.flowengine.carousel.domain.model.carousel.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * 轮播图聚合根
 * 负责管理轮播图的完整生命周期
 *
 * @author 陈伟华 Team
 */
@Getter
@Setter
public class Carousel {

    private String carouselId;
    private String carouselName;
    private String carouselCode;
    private String description;
    private String categoryCode;
    private Integer displayType;
    private Integer autoPlay;
    private Integer autoPlayInterval;
    private Integer indicatorType;
    private Integer animationType;
    private Integer height;
    private String customStyle;
    private Integer status;
    private Integer sortOrder;
    private Long createBy;
    private String createByName;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private String tenantId;
    private List<CarouselItem> items;

    public Carousel() {
        this.items = new ArrayList<>();
        this.displayType = 1;
        this.autoPlay = 1;
        this.autoPlayInterval = 5000;
        this.indicatorType = 1;
        this.animationType = 1;
        this.height = 400;
        this.status = 1;
        this.sortOrder = 0;
        this.delFlag = 0;
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 创建轮播图
     */
    public static Carousel create(String carouselName, String carouselCode, String description,
                                  String categoryCode, Integer displayType, Long createBy, String tenantId) {
        validateCarouselName(carouselName);
        validateCarouselCode(carouselCode);

        Carousel carousel = new Carousel();
        carousel.carouselId = UUID.randomUUID().toString().replace("-", "");
        carousel.carouselName = carouselName;
        carousel.carouselCode = carouselCode;
        carousel.description = description;
        carousel.categoryCode = categoryCode;
        carousel.displayType = displayType != null ? displayType : 1;
        carousel.createBy = createBy;
        carousel.tenantId = tenantId;
        carousel.createTime = LocalDateTime.now();
        carousel.updateTime = LocalDateTime.now();

        return carousel;
    }

    /**
     * 添加轮播项
     */
    public void addItem(CarouselItem item) {
        if (item == null) {
            throw new IllegalArgumentException("轮播项不能为空");
        }
        if (this.items == null) {
            this.items = new ArrayList<>();
        }
        item.setSortOrder(this.items.size() + 1);
        this.items.add(item);
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 移除轮播项
     */
    public void removeItem(String itemId) {
        if (this.items != null) {
            this.items.removeIf(i -> i.getItemId().equals(itemId));
            reindexItems();
            this.updateTime = LocalDateTime.now();
        }
    }

    /**
     * 重新排序
     */
    private void reindexItems() {
        if (this.items != null) {
            for (int i = 0; i < this.items.size(); i++) {
                this.items.get(i).setSortOrder(i + 1);
            }
        }
    }

    /**
     * 发布轮播图
     */
    public void publish() {
        if (this.items == null || this.items.isEmpty()) {
            throw new IllegalStateException("轮播图至少需要一张图片才能发布");
        }
        // 检查是否有启用的轮播项
        boolean hasEnabledItem = this.items.stream().anyMatch(CarouselItem::isEnabled);
        if (!hasEnabledItem) {
            throw new IllegalStateException("轮播图至少需要一张启用的轮播项");
        }
        this.status = 2;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 下线轮播图
     */
    public void offline() {
        this.status = 3;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置自动播放
     */
    public void setAutoPlay(boolean autoPlay, Integer interval) {
        this.autoPlay = autoPlay ? 1 : 0;
        if (interval != null && interval > 0) {
            this.autoPlayInterval = interval;
        }
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置轮播样式
     */
    public void setStyle(Integer height, Integer indicatorType, Integer animationType) {
        if (height != null) {
            this.height = height;
        }
        if (indicatorType != null) {
            this.indicatorType = indicatorType;
        }
        if (animationType != null) {
            this.animationType = animationType;
        }
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置自定义样式
     */
    public void setCustomStyle(String customStyle) {
        this.customStyle = customStyle;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 排序
     */
    public void reorder(Integer sortOrder) {
        this.sortOrder = sortOrder != null ? sortOrder : 0;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 是否已发布
     */
    public boolean isPublished() {
        return this.status == 2;
    }

    /**
     * 是否已下线
     */
    public boolean isOffline() {
        return this.status == 3;
    }

    /**
     * 是否已删除
     */
    public boolean isDeleted() {
        return this.delFlag == 1;
    }

    /**
     * 标记删除
     */
    public void markDeleted() {
        this.delFlag = 1;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 获取启用的轮播项数量
     */
    public int getEnabledItemCount() {
        if (this.items == null) {
            return 0;
        }
        return (int) this.items.stream().filter(CarouselItem::isEnabled).count();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Carousel carousel = (Carousel) o;
        return Objects.equals(carouselId, carousel.carouselId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(carouselId);
    }

    /**
     * 校验轮播图名称
     */
    private static void validateCarouselName(String carouselName) {
        if (carouselName == null || carouselName.trim().isEmpty()) {
            throw new IllegalArgumentException("轮播图名称不能为空");
        }
        if (carouselName.length() > 100) {
            throw new IllegalArgumentException("轮播图名称不能超过100个字符");
        }
    }

    /**
     * 校验轮播图编码
     */
    private static void validateCarouselCode(String carouselCode) {
        if (carouselCode == null || carouselCode.trim().isEmpty()) {
            throw new IllegalArgumentException("轮播图编码不能为空");
        }
        if (carouselCode.length() > 50) {
            throw new IllegalArgumentException("轮播图编码不能超过50个字符");
        }
        if (!carouselCode.matches("^[a-zA-Z][a-zA-Z0-9_]*$")) {
            throw new IllegalArgumentException("轮播图编码必须以字母开头，只能包含字母、数字和下划线");
        }
    }
}

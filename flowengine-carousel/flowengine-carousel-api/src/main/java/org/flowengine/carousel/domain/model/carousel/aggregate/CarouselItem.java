package org.flowengine.carousel.domain.model.carousel.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * 轮播项聚合根
 * 负责管理轮播图的单个图片/视频项
 *
 * @author 陈伟华 Team
 */
@Getter
@Setter
public class CarouselItem {

    private String itemId;
    private String carouselId;
    private String title;
    private String imageUrl;
    private String videoUrl;
    private String linkUrl;
    private String linkType;
    private String description;
    private String targetUser;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer sortOrder;
    private Integer isEnabled;
    private Integer clickCount;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;

    public CarouselItem() {
        this.sortOrder = 0;
        this.isEnabled = 1;
        this.clickCount = 0;
        this.delFlag = 0;
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 创建轮播项
     */
    public static CarouselItem create(String carouselId, String title, String imageUrl,
                                      String linkUrl, String linkType, Long createBy) {
        validateImageUrl(imageUrl);

        CarouselItem item = new CarouselItem();
        item.itemId = UUID.randomUUID().toString().replace("-", "");
        item.carouselId = carouselId;
        item.title = title;
        item.imageUrl = imageUrl;
        item.linkUrl = linkUrl;
        item.linkType = linkType;
        item.createBy = createBy;
        item.createTime = LocalDateTime.now();
        item.updateTime = LocalDateTime.now();

        return item;
    }

    /**
     * 创建视频轮播项
     */
    public static CarouselItem createVideo(String carouselId, String title, String videoUrl,
                                           String imageUrl, String linkUrl, Long createBy) {
        if (videoUrl == null || videoUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("视频URL不能为空");
        }

        CarouselItem item = create(carouselId, title, imageUrl, linkUrl, "video", createBy);
        item.videoUrl = videoUrl;
        return item;
    }

    /**
     * 设置时间范围
     */
    public void setTimeRange(LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime != null && endTime != null && startTime.isAfter(endTime)) {
            throw new IllegalArgumentException("开始时间不能晚于结束时间");
        }
        this.startTime = startTime;
        this.endTime = endTime;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 启用/禁用
     */
    public void setEnabled(boolean enabled) {
        this.isEnabled = enabled ? 1 : 0;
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
     * 增加点击次数
     */
    public void incrementClickCount() {
        this.clickCount++;
    }

    /**
     * 是否启用
     */
    public boolean isEnabled() {
        return this.isEnabled == 1;
    }

    /**
     * 是否在有效期内
     */
    public boolean isInValidPeriod() {
        LocalDateTime now = LocalDateTime.now();
        if (startTime != null && now.isBefore(startTime)) {
            return false;
        }
        if (endTime != null && now.isAfter(endTime)) {
            return false;
        }
        return true;
    }

    /**
     * 是否已过期
     */
    public boolean isExpired() {
        if (endTime == null) {
            return false;
        }
        return LocalDateTime.now().isAfter(endTime);
    }

    /**
     * 是否为视频类型
     */
    public boolean isVideo() {
        return videoUrl != null && !videoUrl.trim().isEmpty();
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CarouselItem that = (CarouselItem) o;
        return Objects.equals(itemId, that.itemId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(itemId);
    }

    /**
     * 校验图片URL
     */
    private static void validateImageUrl(String imageUrl) {
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("图片URL不能为空");
        }
        if (imageUrl.length() > 500) {
            throw new IllegalArgumentException("图片URL不能超过500个字符");
        }
    }
}

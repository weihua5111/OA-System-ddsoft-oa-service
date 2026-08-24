package org.flowengine.application.carousel.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20260328-陈伟华-新增轮播图图片DTO
 *
 * @author 陈伟华
 */
@Schema(description = "新增轮播图图片")
public class CarouselImageAddDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "轮播图ID不能为空")
    @Schema(description = "轮播图ID")
    private Long carouselId;

    @NotBlank(message = "图片URL不能为空")
    @Schema(description = "图片URL")
    private String imageUrl;

    @Schema(description = "图片描述")
    private String description;

    @Schema(description = "是否显示描述")
    private Boolean showDescription = false;

    @Schema(description = "跳转链接")
    private String linkUrl;

    @Schema(description = "打开方式：current-当前窗口，new-新窗口")
    private String openMode = "current";

    @Schema(description = "排序号")
    private Integer sortOrder;

    public CarouselImageAddDTO() {
    }

    public Long getCarouselId() { return carouselId; }
    public void setCarouselId(Long carouselId) { this.carouselId = carouselId; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Boolean getShowDescription() { return showDescription; }
    public void setShowDescription(Boolean showDescription) { this.showDescription = showDescription; }
    public String getLinkUrl() { return linkUrl; }
    public void setLinkUrl(String linkUrl) { this.linkUrl = linkUrl; }
    public String getOpenMode() { return openMode; }
    public void setOpenMode(String openMode) { this.openMode = openMode; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}

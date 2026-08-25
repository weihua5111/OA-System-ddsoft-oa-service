package org.flowengine.application.carousel.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20260328-陈伟华-轮播图列表项VO
 *
 * @author 陈伟华
 */
@Schema(description = "轮播图列表项")
public class CarouselListVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "轮播图ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "轮播图名称")
    private String name;

    @Schema(description = "样式ID")
    private Integer styleId;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "排序号")
    private Integer sortOrder;

    @Schema(description = "图片数量")
    private Integer imageCount;

    public CarouselListVO() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getStyleId() { return styleId; }
    public void setStyleId(Integer styleId) { this.styleId = styleId; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public Integer getImageCount() { return imageCount; }
    public void setImageCount(Integer imageCount) { this.imageCount = imageCount; }
}

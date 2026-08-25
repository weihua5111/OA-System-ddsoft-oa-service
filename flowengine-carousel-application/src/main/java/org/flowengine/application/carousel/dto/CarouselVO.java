package org.flowengine.application.carousel.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260328-陈伟华-轮播图详情VO
 *
 * @author 陈伟华
 */
@Schema(description = "轮播图详情")
public class CarouselVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "轮播图ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "轮播图名称")
    private String name;

    @Schema(description = "样式ID")
    private Integer styleId;

    @Schema(description = "网格列数")
    private Integer gridColumns;

    @Schema(description = "是否自动播放")
    private Boolean autoPlay;

    @Schema(description = "显示时间")
    private Integer displayTime;

    @Schema(description = "切换速度")
    private BigDecimal transitionSpeed;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "排序号")
    private Integer sortOrder;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "图片数量")
    private Integer imageCount;

    @Schema(description = "图片列表")
    private List<CarouselImageVO> images;

    public CarouselVO() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getStyleId() { return styleId; }
    public void setStyleId(Integer styleId) { this.styleId = styleId; }
    public Integer getGridColumns() { return gridColumns; }
    public void setGridColumns(Integer gridColumns) { this.gridColumns = gridColumns; }
    public Boolean getAutoPlay() { return autoPlay; }
    public void setAutoPlay(Boolean autoPlay) { this.autoPlay = autoPlay; }
    public Integer getDisplayTime() { return displayTime; }
    public void setDisplayTime(Integer displayTime) { this.displayTime = displayTime; }
    public BigDecimal getTransitionSpeed() { return transitionSpeed; }
    public void setTransitionSpeed(BigDecimal transitionSpeed) { this.transitionSpeed = transitionSpeed; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public Integer getImageCount() { return imageCount; }
    public void setImageCount(Integer imageCount) { this.imageCount = imageCount; }
    public List<CarouselImageVO> getImages() { return images; }
    public void setImages(List<CarouselImageVO> images) { this.images = images; }
}

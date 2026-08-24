package org.flowengine.application.carousel.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 20260328-陈伟华-新增轮播图DTO
 *
 * @author 陈伟华
 */
@Schema(description = "新增轮播图")
public class CarouselAddDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "轮播图名称不能为空")
    @Schema(description = "轮播图名称")
    private String name;

    @NotNull(message = "样式ID不能为空")
    @Schema(description = "样式ID：1-通栏轮播，2-多图网格，3-普通轮播，4-图文网格")
    private Integer styleId;

    @Schema(description = "网格列数（样式2和4使用）")
    private Integer gridColumns;

    @Schema(description = "是否自动播放")
    private Boolean autoPlay = true;

    @Schema(description = "显示时间（毫秒）")
    private Integer displayTime = 3000;

    @Schema(description = "切换速度（秒）")
    private BigDecimal transitionSpeed;

    @Schema(description = "备注")
    private String remark;

    public CarouselAddDTO() {
    }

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
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}

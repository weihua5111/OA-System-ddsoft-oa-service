package org.flowengine.application.carousel.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 20260328-陈伟华-更新轮播图DTO
 *
 * @author 陈伟华
 */
@Schema(description = "更新轮播图")
public class CarouselUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "轮播图ID不能为空")
    @Schema(description = "轮播图ID")
    private Long id;

    @Schema(description = "轮播图名称")
    private String name;

    @Schema(description = "样式ID：1-通栏轮播，2-多图网格，3-普通轮播，4-图文网格")
    private Integer styleId;

    @Schema(description = "网格列数（样式2和4使用）")
    private Integer gridColumns;

    @Schema(description = "是否自动播放")
    private Boolean autoPlay;

    @Schema(description = "显示时间（毫秒）")
    private Integer displayTime;

    @Schema(description = "切换速度（秒）")
    private BigDecimal transitionSpeed;

    @Schema(description = "状态：0-禁用，1-启用")
    private Integer status;

    @Schema(description = "备注")
    private String remark;

    public CarouselUpdateDTO() {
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
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}

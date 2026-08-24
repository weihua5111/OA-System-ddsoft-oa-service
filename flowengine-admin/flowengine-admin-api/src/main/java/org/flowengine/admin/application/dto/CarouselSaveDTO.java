package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.admin.domain.model.business.entity.CarouselEntity;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 轮播图保存 DTO（与 PostgreSQL sys_carousel 表结构对齐）
 *
 * <p>2026-08-08 修复：原 DTO 含 title/image/url/type 字段，这些列在 DB 中不存在，
 * 保存时会触发 INSERT 失败。本类已按真实表结构重写，仅暴露 DB 列对应的字段。</p>
 */
@Data
@Schema(description = "轮播图保存 DTO")
public class CarouselSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID（更新时必填）")
    private Long id;

    @Schema(description = "轮播图名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Schema(description = "样式：1-通栏 2-多图网格 3-普通 4-图文网格")
    private Integer styleId;

    @Schema(description = "网格列数（样式2和4使用）")
    private Integer gridColumns;

    @Schema(description = "是否自动播放")
    private Boolean autoPlay;

    @Schema(description = "显示时间（毫秒，默认3000）")
    private Integer displayTime;

    @Schema(description = "切换速度（秒，默认0.50）")
    private BigDecimal transitionSpeed;

    @Schema(description = "状态：0-禁用，1-启用")
    private Integer status = CarouselEntity.STATUS_ENABLED;

    @Schema(description = "排序值（升序，数值小者靠前）")
    private Integer sortOrder = CarouselEntity.DEFAULT_SORT;

    @Schema(description = "备注")
    private String remark;

    /**
     * DTO → Entity 转换。仅复制 DB 实际存在的字段，过期字段已被移除。
     */
    public CarouselEntity toEntity() {
        CarouselEntity entity = new CarouselEntity();
        entity.setId(this.id);
        entity.setName(this.name);
        entity.setStyleId(this.styleId);
        entity.setGridColumns(this.gridColumns);
        entity.setAutoPlay(this.autoPlay);
        entity.setDisplayTime(this.displayTime);
        entity.setTransitionSpeed(this.transitionSpeed);
        entity.setStatus(this.status);
        entity.setSortOrder(this.sortOrder);
        entity.setRemark(this.remark);
        return entity;
    }
}
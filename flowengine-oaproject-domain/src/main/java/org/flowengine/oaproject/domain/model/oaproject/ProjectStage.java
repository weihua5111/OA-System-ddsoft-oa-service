package org.flowengine.oaproject.domain.model.oaproject;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.flowengine.domain.Entity;

import java.time.LocalDateTime;

/**
 * 项目阶段（子实体）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ProjectStage extends Entity<ProjectStage> {

    private Long id;

    /** 所属项目ID */
    @NotNull(message = "项目ID不能为空")
    private Long projectId;

    /** 阶段名称 */
    @NotBlank(message = "阶段名称不能为空")
    private String stageName;

    /** 阶段序号（决定顺序） */
    private Integer stageOrder;

    /** 阶段状态：0-未开始 1-进行中 2-已完成 */
    private Integer status;

    /** 开始日期 */
    private LocalDateTime startDate;

    /** 结束日期 */
    private LocalDateTime endDate;

    /** 阶段负责人 */
    private Long stageOwnerId;

    /** 阶段描述 */
    private String description;

    private Long createBy;
    private LocalDateTime createTime;

    /**
     * 标记阶段完成
     */
    public void complete() {
        this.status = 2;
        this.endDate = LocalDateTime.now();
    }

    /**
     * 启动阶段
     */
    public void start() {
        if (this.status == null || this.status == 0) {
            this.status = 1;
            this.startDate = LocalDateTime.now();
        }
    }

    @Override
    protected Class<ProjectStage> getType() {
        return ProjectStage.class;
    }
}

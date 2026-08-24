package org.flowengine.oaproject.domain.model.oaproject;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * OA项目聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class Project extends AggregateRoot<Project> {

    /** 项目名称 */
    @NotBlank(message = "项目名称不能为空")
    private String projectName;

    /** 项目编码（唯一） */
    @NotBlank(message = "项目编码不能为空")
    private String projectCode;

    /** 项目类型：1-敏捷开发 2-瀑布流 3-看板 */
    @NotNull(message = "项目类型不能为空")
    private Integer projectType;

    /** 所属部门ID */
    @Positive
    private Long deptId;

    /** 负责人用户ID */
    private Long leaderUserId;

    /** 项目状态：0-未开始 1-进行中 2-已暂停 3-已结束 */
    private Integer status;

    /** 开始日期 */
    private LocalDateTime startDate;

    /** 结束日期 */
    private LocalDateTime endDate;

    /** 进度百分比（0-100） */
    private Integer progress;

    /** 项目描述 */
    private String description;

    /** 可见性：1-私有 2-团队 3-公开 */
    private Integer visibility;

    private Long createByUserId;
    private Long updateByUserId;

    public void start() {
        if (this.status == null || this.status == 0) {
            this.status = 1;
            this.startDate = LocalDateTime.now();
        } else if (this.status == 3) {
            throw new IllegalStateException("已结束的项目不能重新启动，请创建新项目");
        }
    }

    public void pause() {
        if (this.status != null && this.status == 1) {
            this.status = 2;
        }
    }

    public void resume() {
        if (this.status != null && this.status == 2) {
            this.status = 1;
        }
    }

    public void finish() {
        if (this.status != null && (this.status == 1 || this.status == 2)) {
            this.status = 3;
            this.endDate = LocalDateTime.now();
        }
    }

    public void updateProgress(Integer newProgress) {
        if (newProgress == null || newProgress < 0 || newProgress > 100) {
            throw new IllegalArgumentException("进度必须在0-100之间");
        }
        this.progress = newProgress;
    }

    @Override
    protected Class<Project> getType() {
        return Project.class;
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // 当前领域模型未启用事件回放，留空即可
    }
}

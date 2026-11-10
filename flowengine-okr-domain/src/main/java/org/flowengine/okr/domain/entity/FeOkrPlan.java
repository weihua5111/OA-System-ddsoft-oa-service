package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OKR 计划（KR 与任务之间的一层）。
 *
 * <p>开发时间：2026-11-10 作者：chenweihua
 *
 * <p>产品规则「每个 KR 都要有具体计划、每个计划都要有具体的支撑任务」，
 * 落地前 KR 直接对任务，中间没有承载「怎么做、谁来做、排期到哪天」的实体。
 *
 * <p>三条刻意的取舍：
 * <ol>
 *   <li><b>没有 status 列</b>：计划状态一律由该计划下任务的完成情况派生
 *       （{@code PlanApplicationService#deriveStatus}）。落库就得再加一个同步器，
 *       迟早出现「任务全完成了、计划还是未开始」的双写不一致。</li>
 *   <li><b>冗余 objectiveId / cycleId</b>：与 {@link FeOkrTaskLink} 同理，
 *       整棵 OKR 树和按周期/目标汇总都要用到，靠 join 取会让读路径退化。</li>
 *   <li><b>可见性不建列</b>：KR 表本身就没有 visibility，计划的可见性完全继承所属目标，
 *       在这里再存一份必然与目标上的档位漂移。</li>
 * </ol>
 */
@Data
@Accessors(chain = true)
public class FeOkrPlan implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 所属关键结果 */
    private Long krId;

    /** 冗余：所属目标，来自 KR */
    private Long objectiveId;

    /** 冗余：所属周期，来自 KR */
    private Long cycleId;

    private String title;

    private String description;

    /**
     * 附件 JSON 数组：[{"ossId":"..","name":"文件名","url":"访问路径"}]，列名 attach_json。
     * 20261110-chenweihua：四级（目标/KR/计划/任务）都要能挂附件并在线预览，与目标/KR 同构。
     */
    private String attachJson;

    /** 计划开始日 */
    private LocalDate startDate;

    /** 计划结束日 */
    private LocalDate endDate;

    private Long ownerId;

    private Long deptId;

    private Integer sortOrder;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

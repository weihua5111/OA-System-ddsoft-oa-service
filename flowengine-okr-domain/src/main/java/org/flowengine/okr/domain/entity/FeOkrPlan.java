package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.core.exception.ServiceException;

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
     * 四级（目标/KR/计划/任务）都要能挂附件并在线预览，与目标/KR 同构。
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

    // ==================== 领域规则 ====================

    /** 标题长度上限 */
    public static final int TITLE_MAX = 200;

    /**
     * 标题归一化 + 校验：trim 后非空、不超 200 字，返回 trim 后的标题。
     * 创建与编辑共用，避免两处各写一遍导致口径漂移。
     */
    public static String requireValidTitle(String raw) {
        String title = raw == null ? null : raw.trim();
        if (title == null || title.isEmpty()) {
            throw new ServiceException("计划标题不能为空");
        }
        if (title.length() > TITLE_MAX) {
            throw new ServiceException("计划标题长度不能超过 " + TITLE_MAX + " 字");
        }
        return title;
    }

    /** 起止都给了才校验顺序；只给一侧视为不改（与既有更新口径一致）。 */
    public static void validateDateRange(LocalDate start, LocalDate end) {
        if (start != null && end != null && start.isAfter(end)) {
            throw new ServiceException("计划开始时间不能晚于结束时间");
        }
    }

    /** 负责人必填（调用方已先按 KR 做过缺省回退）。 */
    public void requireOwner() {
        if (ownerId == null) {
            throw new ServiceException("请选择计划负责人");
        }
    }

    /** 归属继承自 KR：整棵 OKR 树与按周期/目标汇总都靠这三列，不接受调用方传入。 */
    public void inheritFrom(FeOkrKeyResult kr) {
        this.krId = kr.getId();
        this.objectiveId = kr.getObjectiveId();
        this.cycleId = kr.getCycleId();
        this.deptId = deptId == null ? kr.getDeptId() : deptId;
    }

    /** 创建缺省：排序 0、未删除。只补空不覆盖显式值。 */
    public void initForCreate() {
        if (sortOrder == null) {
            this.sortOrder = 0;
        }
        this.delFlag = "0";
    }
}

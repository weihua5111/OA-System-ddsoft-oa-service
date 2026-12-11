package org.flowengine.pm.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;

/**
 * 项目任务实体（20261206-chenweihua：存储统一到 collab_task）
 *
 * <p>项目任务与任务中心现在共用 collab_task 的同一行（id 相同），不再有 pm_task 与同步副本：
 * <ul>
 *   <li>语义一致、类型兼容的字段直接落总表列：title / description / parent_id / level /
 *       progress / tags / actual_start / actual_end / creator_id / story_points / version /
 *       create_time / update_time / tenant_id；负责人 assigneeId → owner_id；</li>
 *   <li>PM 专有或与总表类型冲突的字段落 pm_ 扩展列（状态、优先级、计划日期、工时、迭代、
 *       依赖、基线等），由 {@code PmTaskRepositoryImpl} 写入时投影到总表列，保证任务中心的
 *       列表、看板、详情与项目页看到的是同一份数据；</li>
 *   <li>投影列（collabXxx）只给仓储层写库用，{@link JsonIgnore} 保证接口 JSON 契约不变。</li>
 * </ul>
 */
@Data
@Accessors(chain = true)
@TableName("collab_task")
public class PmTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花ID，序列化为字符串避免前端精度丢失（与总表 id 同一值） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private Long projectId;

    /** 项目内任务序号（总表无此列） */
    @TableField("pm_task_no")
    private Integer taskNo;

    /** 项目任务编号文本，如 PRJ-12（同步投影到总表 task_no） */
    @TableField("pm_task_code")
    private String taskCode;

    private String title;

    /** 工作项类型 task/story/bug...（同步投影到总表 type） */
    @TableField("pm_item_type")
    private String itemType;

    private Long parentId;

    @TableField("pm_path")
    private String path;

    private Integer level;

    @TableField("pm_sort_no")
    private Integer sortNo;

    /** LexoRank 树形排序值 */
    @TableField("pm_rank")
    private String rank;

    /** 项目工作流状态 key（总表 status 为九态整型投影） */
    @TableField("pm_status")
    private String status;

    @TableField("pm_status_category")
    private String statusCategory;

    /** P0-P3（总表 priority 为 1-4 整型投影） */
    @TableField("pm_priority")
    private String priority;

    /** 负责人：直接使用总表 owner_id，项目页与任务中心同一个人 */
    @TableField("owner_id")
    private Long assigneeId;

    @TableField("pm_assignee_name")
    private String assigneeName;

    private Long creatorId;

    @TableField("pm_creator_name")
    private String creatorName;

    /** 计划开始（date）：总表 plan_start 为时间戳，故 PM 原值单独存 */
    @TableField("pm_planned_start")
    private LocalDate plannedStart;

    @TableField("pm_planned_end")
    private LocalDate plannedEnd;

    @TableField("pm_baseline_start")
    private LocalDate baselineStart;

    @TableField("pm_baseline_end")
    private LocalDate baselineEnd;

    private LocalDateTime actualStart;

    private LocalDateTime actualEnd;

    /** 预估工时（numeric）：总表 est_hours 为整型投影 */
    @TableField("pm_estimated_hours")
    private BigDecimal estimatedHours;

    @TableField("pm_remaining_hours")
    private BigDecimal remainingHours;

    /** 已用工时（总表 actual_hours 为整型投影） */
    @TableField("pm_consumed_hours")
    private BigDecimal consumedHours;

    /** 故事点：总表已有 story_points 列，直接复用 */
    private BigDecimal storyPoints;

    @TableField("pm_duration_days")
    private Integer durationDays;

    private Integer progress;

    @TableField("pm_is_milestone")
    private String isMilestone;

    @TableField("pm_iteration_id")
    private Long iterationId;

    @TableField("pm_constraint_type")
    private String constraintType;

    @TableField("pm_constraint_date")
    private LocalDate constraintDate;

    @TableField("pm_total_float")
    private Integer totalFloat;

    @TableField("pm_security_role")
    private String securityRole;

    @TableField("pm_extra_json")
    private String extraJson;

    private String tags;

    @TableField("pm_change_freeze")
    private String changeFreeze;

    @TableField("pm_external_id")
    private String externalId;

    private String description;

    private Integer version;

    /** 租户ID（TenantLineInnerInterceptor 自动注入条件，缺列即查不出） */
    private String tenantId;

    @TableField("pm_create_by")
    private String createBy;

    private LocalDateTime createTime;

    @TableField("pm_update_by")
    private String updateBy;

    private LocalDateTime updateTime;

    /** 项目任务逻辑删除（0存在 1删除）：总表 del_flag 同步投影，任务中心据此不再展示 */
    @TableField("pm_del_flag")
    private String delFlag;

    // ===================== 总表投影列（仅仓储层写库用） =====================

    /** 总表九态状态码（由 statusCategory 派生） */
    @JsonIgnore
    @TableField("status")
    private Integer collabStatus;

    /** 总表优先级 1低/2中/3高/4紧急（由 PM P0-P3 派生） */
    @JsonIgnore
    @TableField("priority")
    private Integer collabPriority;

    /** 总表任务编号（= taskCode） */
    @JsonIgnore
    @TableField("task_no")
    private String collabTaskNo;

    /** 总表任务类型（= itemType） */
    @JsonIgnore
    @TableField("type")
    private String collabType;

    /** 总表分类，项目任务固定 PM */
    @JsonIgnore
    @TableField("category")
    private String collabCategory;

    @JsonIgnore
    @TableField("plan_start")
    private LocalDateTime collabPlanStart;

    @JsonIgnore
    @TableField("plan_end")
    private LocalDateTime collabPlanEnd;

    @JsonIgnore
    @TableField("due_date")
    private LocalDateTime collabDueDate;

    @JsonIgnore
    @TableField("est_hours")
    private Integer collabEstHours;

    @JsonIgnore
    @TableField("actual_hours")
    private Integer collabActualHours;

    /** 总表逻辑删除（0存在 1删除） */
    @JsonIgnore
    @TableField("del_flag")
    private Integer collabDelFlag;

    /**
     * 来源标记（20261206-chenweihua：对外暴露，项目任务页据此区分任务归属）：
     * PM = 项目任务本体；CRM = 通过「关联项目」绑定到本项目的 CRM 任务；
     * 空 = 任务中心原生任务。
     */
    @TableField("source")
    private String source;

    /** 来源原系统详情地址（CRM 任务回跳用；PM/原生任务为空） */
    @TableField("source_url")
    private String sourceUrl;

    @JsonIgnore
    @TableField("source_id")
    private Long collabSourceId;

    /** 关联业务类型（CRM 客户/合同等；项目任务固定 project） */
    @TableField("biz_type")
    private String bizType;

    /** 关联业务 ID */
    @TableField("biz_id")
    private Long bizId;

    /** 关联业务名称（项目任务列表展示「相关业务」用） */
    @TableField("biz_name")
    private String bizName;

    /** 来源原始状态（任务中心展示用） */
    @JsonIgnore
    @TableField("source_status")
    private String collabSourceStatus;

    // 20261212-chenweihua：纯规则自 PmTaskApplicationService 收进实体，文案与校验顺序逐字不变

    public static void requireValidTitle(String title) {
        if (StringUtils.isBlank(title)) {
            throw new ServiceException("任务标题不能为空");
        }
        if (title.length() > 300) {
            throw new ServiceException("任务标题最多 300 字");
        }
    }

    public static void requireDateOrder(LocalDate start, LocalDate end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new ServiceException("计划结束日期不能早于开始日期");
        }
    }

    /** 工期含首尾两天；未填日期按 1 天，倒挂兜底 1（先经 requireDateOrder 拦截） */
    public static int durationDays(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            return 1;
        }
        return (int) Math.max(ChronoUnit.DAYS.between(start, end) + 1, 1);
    }

    /** 创建缺省；编号/层级/rank/初始状态依赖仓储与项目配置，留应用层 */
    public void applyCreateDefaults() {
        if (priority == null) {
            priority = "P2";
        }
        if (estimatedHours == null) {
            estimatedHours = BigDecimal.ZERO;
        }
        if (remainingHours == null) {
            remainingHours = estimatedHours;
        }
        consumedHours = BigDecimal.ZERO;
        if (progress == null) {
            progress = 0;
        }
        if (isMilestone == null) {
            isMilestone = "0";
        }
        if (constraintType == null) {
            constraintType = "asap";
        }
        changeFreeze = "0";
        version = 0;
    }

    public void requireNotClosed() {
        if ("closed".equals(statusCategory)) {
            throw new ServiceException("已关闭任务禁编辑，请先 reopen");
        }
    }

    /** 冻结只拦改期，不拦其他字段编辑 */
    public void requireNotFrozenForDates(boolean datesTouched) {
        if ("1".equals(changeFreeze) && datesTouched) {
            throw new ServiceException("任务处于变更冻结中，不可改期");
        }
    }

    /** 移动守卫：不能移到自身或自己的子树（path 含自身 id 即后代）下 */
    public void requireMoveTarget(PmTask parent) {
        if (parent.getId().equals(id)) {
            throw new ServiceException("不能将任务移动到自身下");
        }
        if (parent.getPath() != null && parent.getPath().contains("/" + id + "/")) {
            throw new ServiceException("不能将任务移动到其子任务下");
        }
    }

    /**
     * 总表九态 → PM status key + statusCategory；跨类别才改 PM 状态：
     * 项目工作流状态 key 由项目类型配置驱动（可能是 in_progress 等），
     * 同类覆盖会让 key 不在配置里，导致 PM 页面的流转校验直接失效。
     * 未知码 / 同类别返回 null 表示不改。
     */
    public String[] centerStatusProjection(Integer centerStatus) {
        if (centerStatus == null) {
            return null;
        }
        String[] mapped = switch (centerStatus) {
            case 1, 2, 7 -> new String[]{"todo", "todo"};
            case 3, 4, 5 -> new String[]{"doing", "doing"};
            case 6 -> new String[]{"done", "done"};
            case 8, 9 -> new String[]{"closed", "closed"};
            default -> null;
        };
        if (mapped == null || mapped[1].equals(statusCategory)) {
            return null;
        }
        return mapped;
    }

    /** 总表 1低/2中/3高/4紧急 → PM P0-P3；未知兜底 P2，null 不改 */
    public static String fromCenterPriority(Integer priority) {
        if (priority == null) {
            return null;
        }
        return switch (priority) {
            case 1 -> "P3";
            case 3 -> "P1";
            case 4 -> "P0";
            default -> "P2";
        };
    }
}

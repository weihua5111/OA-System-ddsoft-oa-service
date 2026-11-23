package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;
import org.flowengine.oaproject.task.domain.ct.event.TaskAssignedEvent;
import org.flowengine.oaproject.task.domain.ct.event.TaskStatusChangedEvent;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261116-chenweihua：任务聚合根（ct 重构 T0-03，取代旧死代码 OaTask 四态模型）
 *
 * <p>不变式：标题非空；进度 0-100；层级 ≤5；状态只能经状态机校验后由
 * {@link #applyStatus} 写入（旁路封堵）；审计操作人一律服务端传入。
 * 乐观锁版本号由基础设施层 @Version 承载，聚合内不做并发控制。
 */
@Getter
@Setter
public class Task extends AggregateRoot<Task> {

    private static final long serialVersionUID = 1L;

    public static final int MAX_LEVEL = 5;
    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_DONE = "DONE";

    private String taskNo;
    private String typeCode;
    private String title;
    private String description;
    private String statusCode;
    private Integer priority;
    private Long ownerId;
    private Long creatorId;
    private Long parentId;
    private Long rootId;
    private Integer level;
    private Long setId;
    private Long projectId;
    private Long deptId;
    private LocalDateTime planStart;
    private LocalDateTime planEnd;
    private LocalDateTime actualStart;
    private LocalDateTime actualEnd;
    private LocalDateTime dueDate;
    private LocalDateTime completeTime;
    private BigDecimal estHours;
    private BigDecimal actualHours;
    private Integer progress;
    private ProgressMode progressMode;
    private Integer weight;
    private Integer riskLevel;
    private String blockReason;
    /** 自定义字段 JSON 原文（jsonb 整块读写，不做 JSON 查询） */
    private String customFields;
    private Integer sortOrder;
    private String tenantId;
    private Long deleteBy;
    private LocalDateTime deleteTime;

    /**
     * 工厂：新建任务（草稿态）。标题非空是唯一创建期硬校验，其余走应用层。
     */
    public static Task create(String title, String typeCode, Long creatorId, String tenantId) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("任务标题不能为空");
        }
        if (creatorId == null) {
            throw new IllegalArgumentException("创建人不能为空");
        }
        Task t = new Task();
        t.title = title.trim();
        t.typeCode = typeCode == null ? "TASK" : typeCode;
        t.statusCode = STATUS_DRAFT;
        t.priority = 2;
        t.creatorId = creatorId;
        t.ownerId = creatorId;
        t.level = 1;
        t.progress = 0;
        t.progressMode = ProgressMode.MANUAL;
        t.weight = 1;
        t.riskLevel = 0;
        t.estHours = BigDecimal.ZERO;
        t.actualHours = BigDecimal.ZERO;
        t.sortOrder = 0;
        t.tenantId = tenantId;
        t.initAggregate(String.valueOf(creatorId));
        return t;
    }

    /**
     * 状态应用：仅允许状态机守卫通过后调用（唯一写入口的应用层契约）。
     * doneCategory 由状态方案的类别判定传入，聚合不持有方案配置。
     */
    public void applyStatus(String toCode, boolean doneCategory, Long operatorId) {
        if (toCode == null || toCode.isBlank()) {
            throw new IllegalArgumentException("目标状态不能为空");
        }
        String from = this.statusCode;
        this.statusCode = toCode;
        LocalDateTime now = LocalDateTime.now();
        if (doneCategory) {
            this.completeTime = now;
            this.actualEnd = now;
            this.progress = 100;
        } else if (STATUS_DONE.equals(from)) {
            // 重开：清除完成痕迹，进度保留由应用层决定重置值
            this.completeTime = null;
            this.actualEnd = null;
        }
        if ("DOING".equals(toCode) && this.actualStart == null) {
            this.actualStart = now;
        }
        touch(operatorId);
        registerEvent(new TaskStatusChangedEvent(getId(), from, toCode, operatorId, getVersion()));
    }

    /**
     * 转派：操作人服务端登录态，事件不携带客户端姓名（根治旧 D7 伪造审计）。
     */
    public void assign(Long newOwnerId, Long operatorId) {
        if (newOwnerId == null) {
            throw new IllegalArgumentException("新负责人不能为空");
        }
        Long previous = this.ownerId;
        this.ownerId = newOwnerId;
        touch(operatorId);
        registerEvent(new TaskAssignedEvent(getId(), previous, newOwnerId, operatorId, getVersion()));
    }

    /**
     * 手工进度：仅 MANUAL 模式允许直接填报。
     */
    public void updateProgress(int value, Long operatorId) {
        if (progressMode != ProgressMode.MANUAL) {
            throw new IllegalArgumentException("当前进度模式为 " + progressMode + "，不允许手工填报");
        }
        setProgressChecked(value);
        touch(operatorId);
    }

    /**
     * 子任务加权卷积（ROLLUP 模式）：sum(子进度*权重)/sum(权重)，无子任务保持原值。
     */
    public void rollupFromChildren(List<Task> children) {
        if (progressMode != ProgressMode.ROLLUP) {
            return;
        }
        if (children == null || children.isEmpty()) {
            return;
        }
        long weightSum = 0;
        long weighted = 0;
        for (Task c : children) {
            int w = c.getWeight() == null || c.getWeight() <= 0 ? 1 : c.getWeight();
            int p = c.getProgress() == null ? 0 : c.getProgress();
            weightSum += w;
            weighted += (long) p * w;
        }
        this.progress = (int) (weighted / weightSum);
    }

    /**
     * 工时驱动进度（WORKLOG 模式，TAPD 公式）：已花费/(已花费+剩余)。
     */
    public void applyWorklogProgress(BigDecimal spent, BigDecimal remaining) {
        if (progressMode != ProgressMode.WORKLOG) {
            return;
        }
        BigDecimal s = spent == null ? BigDecimal.ZERO : spent;
        BigDecimal r = remaining == null ? BigDecimal.ZERO : remaining;
        BigDecimal total = s.add(r);
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            this.progress = 0;
            return;
        }
        this.progress = s.multiply(BigDecimal.valueOf(100))
                .divide(total, 0, RoundingMode.HALF_UP).intValue();
    }

    public void markBlocked(String reason) {
        this.blockReason = reason;
        this.riskLevel = Math.max(this.riskLevel == null ? 0 : this.riskLevel, 3);
    }

    public void clearBlocked() {
        this.blockReason = null;
    }

    public boolean isBlocked() {
        return blockReason != null && !blockReason.isBlank();
    }

    /**
     * 层级调整不变式：深度 ≤5，防环由应用层结合祖先链校验。
     */
    public void relocate(Long parentId, Long rootId, int level) {
        if (level < 1 || level > MAX_LEVEL) {
            throw new IllegalArgumentException("任务层级必须在 1-" + MAX_LEVEL + " 之间");
        }
        this.parentId = parentId;
        this.rootId = rootId;
        this.level = level;
    }

    public void softDelete(Long operatorId) {
        markDeleted(String.valueOf(operatorId));
        this.deleteBy = operatorId;
        this.deleteTime = LocalDateTime.now();
    }

    /**
     * 20261116-chenweihua：只更新审计时间/人，不动 version。
     * 基类 updateAggregate 会 version++，与 MyBatis-Plus @Version 拦截器的自增叠加，
     * 导致 WHERE version 用已+1 的值匹配库中旧值，更新恒 0 行（运行时实测踩到）。
     * 版本号统一由基础设施层 @Version 承载。
     */
    private void touch(Long operatorId) {
        setUpdateTime(java.time.LocalDateTime.now());
        setUpdateBy(String.valueOf(operatorId));
    }

    private void setProgressChecked(int value) {
        if (value < 0 || value > 100) {
            throw new IllegalArgumentException("进度必须在 0-100 之间");
        }
        this.progress = value;
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // 事件重放暂不启用（聚合状态以数据库为准），保留扩展位
    }

    @Override
    protected Class<Task> getType() {
        return Task.class;
    }
}
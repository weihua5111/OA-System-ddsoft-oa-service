package org.flowengine.avue.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 自由流任务实体（表 fe_avue_freeflow_task）
 * 一个收件人一个棒次一条任务；action=pending 且被实例
 * currentTaskId 指向时才对处理人可见可办（待办查询与 handle 双重校验）。
 * handlerName 为展示快照，权限判定一律以 handlerId 为准，不信任前端名字。
 */
@Data
@Accessors(chain = true)
@TableName("fe_avue_freeflow_task")
public class FreeFlowTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long instId;

    /** 棒次号，从 1 递增 */
    private Integer seq;

    private String handlerId;

    private String handlerName;

    /** pending|approved|transferred|rejected|returned|cancelled（cancelled=实例撤回时剩余待办被终止） */
    private String action;

    private String opinion;

    private String attachJson;

    private Integer readFlag;

    /**  G5：催办次数（发起人/参与人每催一次 +1，原子自增落库） */
    private Integer urgeCount;

    /** 最近一次催办时间，null=从未被催办 */
    private LocalDateTime urgeTime;

    /**  G5：任务超时小时数，0=不设守卫；创建任务时未显式赋值则由
     *  DB 默认 72 兜底（3 天），扫描按 create_time + timeout_hours 判超时 */
    private Integer timeoutHours;

    /** 超时标定 0/1：1 表示扫描已标定超时（只标记不阻塞，action 仍 pending 可正常处理） */
    private Integer timeoutFlag;

    /** 超时标定时间，null=未被标定 */
    private LocalDateTime timeoutTime;

    private LocalDateTime createTime;

    private LocalDateTime finishTime;

    // ==================== 纯规则（20261212 自应用层收进，文案与顺序逐字保持） ====================

    /** G5 超时默认守卫：任务创建后 72 小时（3 天）未处理即标定超时。
     *  与迁移脚本 fe_avue_freeflow_task.timeout_hours 默认值保持一致，常量单点，不散落两处 */
    public static final int DEFAULT_TIMEOUT_HOURS = 72;

    /** 创建缺省：apply 首棒队列与转交/退回注入棒次共用同一份 pending/readFlag=0 */
    public static FreeFlowTask initForCreate(Long instId, int seq, String handlerId) {
        return new FreeFlowTask()
            .setInstId(instId).setSeq(seq)
            .setHandlerId(handlerId).setAction("pending").setReadFlag(0);
    }

    public boolean isPending() {
        return "pending".equals(action);
    }

    /** 权限判定一律以 handlerId 为准；与原式同向，handlerId 为 null 时抛 NPE */
    public void requireHandler(String userId) {
        if (!handlerId.equals(userId)) {
            throw new ServiceException("只有当前处理人可以办理该任务");
        }
    }

    /** 办理动作白名单；switch(null) 的既有 NPE 语义原样保留 */
    public static String resolveHandleAction(String action) {
        return switch (action) {
            case "approved", "transferred", "rejected", "returned" -> action;
            default -> throw new ServiceException("不支持的处理动作: " + action);
        };
    }

    /**
     * G5 超时判定：create_time + timeout_hours 严格早于 now 才算超时
     * （整点边界不算——"3 天未处理"语义是超过 3 天）；hours<=0=不设守卫；
     * hours 为 null 按 DEFAULT_TIMEOUT_HOURS=72 兜底（与建表默认值单点对齐）；
     * create_time 缺失绝不算超时（宁缓勿错，扫描可重入）。
     */
    public boolean isOverdue(LocalDateTime now) {
        if (createTime == null || now == null) {
            return false;
        }
        int hours = timeoutHours == null ? DEFAULT_TIMEOUT_HOURS : timeoutHours;
        if (hours <= 0) {
            return false;
        }
        return createTime.plusHours(hours).isBefore(now);
    }

    /** 催办次数回显缺省：从未被催办（null）落 0 */
    public int urgeCountOrZero() {
        return urgeCount == null ? 0 : urgeCount;
    }
}

package org.flowengine.avue.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 自由流任务实体（表 fe_avue_freeflow_task）
 * 20261003-chenweihua：一个收件人一个棒次一条任务；action=pending 且被实例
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

    /** 20261003-chenweihua G5：催办次数（发起人/参与人每催一次 +1，原子自增落库） */
    private Integer urgeCount;

    /** 最近一次催办时间，null=从未被催办 */
    private LocalDateTime urgeTime;

    /** 20261003-chenweihua G5：任务超时小时数，0=不设守卫；创建任务时未显式赋值则由
     *  DB 默认 72 兜底（3 天），扫描按 create_time + timeout_hours 判超时 */
    private Integer timeoutHours;

    /** 超时标定 0/1：1 表示扫描已标定超时（只标记不阻塞，action 仍 pending 可正常处理） */
    private Integer timeoutFlag;

    /** 超时标定时间，null=未被标定 */
    private LocalDateTime timeoutTime;

    private LocalDateTime createTime;

    private LocalDateTime finishTime;
}

package org.flowengine.infrastructure.avue.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** fe_avue_freeflow_task 持久化对象（M4 avue 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("fe_avue_freeflow_task")
public class FreeFlowTaskPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long instId;

    /** 棒次号，从 1 递增 */
    private Integer seq;

    private String handlerId;

    private String handlerName;

    /** pending|approved|transferred|rejected|returned|cancelled */
    private String action;

    private String opinion;

    private String attachJson;

    private Integer readFlag;

    /** G5：催办次数（每催一次 +1，原子自增落库） */
    private Integer urgeCount;

    /** 最近一次催办时间，null=从未被催办 */
    private LocalDateTime urgeTime;

    /** G5：任务超时小时数，0=不设守卫；未显式赋值由 DB 默认 72 兜底 */
    private Integer timeoutHours;

    /** 超时标定 0/1：1 表示扫描已标定超时（只标记不阻塞） */
    private Integer timeoutFlag;

    /** 超时标定时间，null=未被标定 */
    private LocalDateTime timeoutTime;

    private LocalDateTime createTime;

    private LocalDateTime finishTime;
}

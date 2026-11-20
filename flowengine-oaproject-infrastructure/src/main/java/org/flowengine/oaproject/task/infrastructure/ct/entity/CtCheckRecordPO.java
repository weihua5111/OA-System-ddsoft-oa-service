package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * ct_check_record 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_check_record")
public class CtCheckRecordPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 检查项ID */
    private Long checkItemId;

    /** 任务ID */
    private Long taskId;

    /** 检查日期 */
    private LocalDate checkDate;

    /** 结果 */
    private String result;

    /** 是否完成 */
    private Integer finished;

    /** 检查人ID */
    private Long checkBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 租户ID */
    private String tenantId;
}

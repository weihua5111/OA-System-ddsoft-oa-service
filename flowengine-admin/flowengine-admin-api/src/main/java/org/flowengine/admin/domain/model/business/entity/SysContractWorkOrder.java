package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 合同工单实体（前端 {@code WorkOrderItem}）
 *
 * <p>20261104-chenweihua 三个 {@code *Name} 与 {@code slaOverdue} 都是 {@code exist = false}
 * 的派生字段，理由同 SysContractTask#commentCount：名称是码值的纯函数、超时是
 * expectTime + status 的纯函数，入库会造出第二个真相，且改码值时无人回填旧行。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_work_order")
public class SysContractWorkOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final String STATUS_CREATED = "created";
    public static final String STATUS_ASSIGNED = "assigned";
    public static final String STATUS_PROCESSING = "processing";
    public static final String STATUS_COMPLETED = "completed";
    public static final String STATUS_CLOSED = "closed";
    public static final String STATUS_CANCELLED = "cancelled";

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long contractId;
    private String title;

    /** consult/issue/change/complaint/other */
    private String type;

    private String description;

    /** created/assigned/processing/completed/closed/cancelled */
    private String status;

    /** low/medium/high/urgent */
    private String priority;

    private Long requesterId;
    private String requesterName;
    private Long handlerId;
    private String handlerName;
    private String handlerAvatar;

    /** 期望完成时间 */
    private LocalDateTime expectTime;

    private LocalDateTime completeTime;

    /** 满意度评分 1-5，由评价接口写入 */
    private Integer satisfactionScore;

    private String satisfactionComment;

    @TableField(exist = false)
    private String typeName;

    @TableField(exist = false)
    private String statusName;

    @TableField(exist = false)
    private String priorityName;

    /** 是否超 SLA：过了期望完成时间且尚未 completed/closed/cancelled */
    @TableField(exist = false)
    private Boolean slaOverdue;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;
}

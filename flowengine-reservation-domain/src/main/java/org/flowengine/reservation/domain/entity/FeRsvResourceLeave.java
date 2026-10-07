package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 资源请假/不可用时段。
 * 20261007-chenweihua：对应 fe_rsv_resource_leave，与时段例外的区别是
 * <b>资源是"人"，且需要审批</b>——例外是管理员直接改排班，请假是员工自己申请、管理者批。
 *
 * <p><b>为什么要独立于 slot_exception</b>：请假有申请-审批-驳回的完整流程和状态机，
 * 塞进 slot_exception 会让「谁提的、谁批的、什么时候批的」无处安放。
 * 时段生成时两者都要读：例外针对"服务在某天的安排"，请假针对"某个人不在岗"。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_resource_leave")
public class FeRsvResourceLeave implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 请假资源 ID，对应 fe_rsv_resource.id */
    private Long resourceId;

    /** 请假类型：annual 年假 / sick 病假 / personal 事假 / training 培训 / other 其他 */
    private String leaveType;

    /** 请假开始时间（含） */
    private LocalDateTime startTime;

    /** 请假结束时间（不含） */
    private LocalDateTime endTime;

    /** 请假事由 */
    private String reason;

    /** 审批状态：pending 待审批 / approved 已通过 / rejected 已驳回 / cancelled 已撤销 */
    private String status;

    /** 审批人 ID */
    private Long approveBy;

    /** 审批时间 */
    private LocalDateTime approveTime;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}

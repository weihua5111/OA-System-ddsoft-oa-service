package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 工单流转步骤持久化对象（ind_ticket_flow）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_ticket_flow")
public class IndTicketFlowPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String ticketId;

    private String step;

    private String actor;

    private String flowTime;

    private String done;

    private Integer sortNo;

    private String tenantId;
}

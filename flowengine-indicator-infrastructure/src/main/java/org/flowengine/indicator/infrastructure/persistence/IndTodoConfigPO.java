package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 待办配置持久化对象（ind_todo_config）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_todo_config")
public class IndTodoConfigPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String type;

    /** 基础计数（工单类待办按 ticket_type 现算，不取此值） */
    private Integer baseCount;

    private String route;

    /** 关联工单类型；非空时 count 按未完成工单现算 */
    private String ticketType;

    private Integer sortNo;

    private String tenantId;
}

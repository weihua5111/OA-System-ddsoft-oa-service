package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 工单持久化对象（ind_ticket）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_ticket")
public class IndTicketPO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String type;

    private String indicatorId;

    private String indicatorName;

    private String unitId;

    private String unitName;

    private String title;

    private String initiator;

    /** 契约时间串 'YYYY-MM-DD HH:mm'，按原样存 varchar */
    private String createdAt;

    private String status;

    private String level;

    private String feedback;

    private String awaitConfirm;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

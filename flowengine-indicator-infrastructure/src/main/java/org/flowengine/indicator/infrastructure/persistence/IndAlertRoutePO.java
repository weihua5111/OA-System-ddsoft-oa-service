package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 通知路由持久化对象（ind_alert_route）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_alert_route")
public class IndAlertRoutePO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String level;

    private String scope;

    /** 接收人数组 JSON */
    private String receiversJson;

    private String channel;

    private String escalateAfter;

    private String escalation;

    private String enabled;

    private String delFlag;

    private String tenantId;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

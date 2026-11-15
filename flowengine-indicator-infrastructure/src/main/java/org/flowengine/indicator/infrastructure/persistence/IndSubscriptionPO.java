package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 订阅持久化对象（ind_subscription）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_subscription")
public class IndSubscriptionPO {

    @TableId(type = IdType.INPUT)
    private String id;

    private Long userId;

    private String name;

    private String targetType;

    private String targetId;

    private String targetName;

    private String condition;

    private String frequency;

    /** 渠道 key 数组 JSON */
    private String channelsJson;

    /** 接收人数组 JSON */
    private String receiversJson;

    private String enabled;

    private String lastSentAt;

    private String nextAt;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

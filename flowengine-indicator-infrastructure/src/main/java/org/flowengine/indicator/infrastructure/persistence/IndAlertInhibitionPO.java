package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 抑制配置持久化对象（ind_alert_inhibition）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_alert_inhibition")
public class IndAlertInhibitionPO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String name;

    private String source;

    private String target;

    private String scope;

    private String reason;

    private String enabled;

    private String delFlag;

    private String tenantId;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

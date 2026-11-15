package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 静默窗口持久化对象（ind_alert_silence）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_alert_silence")
public class IndAlertSilencePO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String name;

    private String scope;

    private String reason;

    /** from 是 SQL 敏感词，已换名为 from_time */
    private String fromTime;

    /** to 是 SQL 敏感词，已换名为 to_time */
    private String toTime;

    private String enabled;

    private String delFlag;

    private String tenantId;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

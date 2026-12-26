package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 指标订阅映射，供订阅草稿预览对齐真实表结构。 */
@Data
@TableName("ind_subscription")
public class IndSubscription implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    private Long userId;
    private String name;
    private String targetType;
    private String targetId;
    private String targetName;
    private String condition;
    private String frequency;
    private String channelsJson;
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

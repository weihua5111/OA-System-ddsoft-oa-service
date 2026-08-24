package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * OA服务使用记录PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_service_usage")
@KeySequence("fe_oa_service_usage_seq")
public class OaServiceUsagePO extends OaBasePO {

    @TableField("service_id")
    private String serviceId;

    @TableField("user_id")
    private String userId;

    @TableField("user_name")
    private String userName;

    @TableField("usage_time")
    private LocalDateTime usageTime;

    @TableField("usage_type")
    private String usageType;
}

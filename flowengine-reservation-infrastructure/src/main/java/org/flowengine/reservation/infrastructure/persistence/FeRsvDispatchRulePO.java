package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

/**
 * 20261009-chenweihua
 * FeRsvDispatchRule 持久化对象（fe_rsv_dispatch_rule）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_dispatch_rule")
public class FeRsvDispatchRulePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long serviceId;

    private String name;

    private String mode;

    private String strategy;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String matchTags;

    private Long fixedResourceId;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String ruleChain;

    private Integer maxDailyPerResource;

    private Integer timeoutMin;

    private Integer deferTimes;

    private String claimPoolEnabled;

    private String claimQualifyRule;

    private Integer claimMinutes;

    private Integer claimMaxPerPerson;

    private String claimReleaseMode;

    private String fallbackMode;

    private Long cursorValue;

    private String enabled;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}

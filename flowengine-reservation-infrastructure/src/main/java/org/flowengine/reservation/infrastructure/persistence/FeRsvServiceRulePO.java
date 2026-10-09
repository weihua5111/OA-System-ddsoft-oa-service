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
 * FeRsvServiceRule 持久化对象（fe_rsv_service_rule）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_service_rule")
public class FeRsvServiceRulePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long serviceId;

    private Long resourceId;

    private Integer leadTimeMin;

    private Integer bookWindowDays;

    private Integer cancelBeforeMinutes;

    private String allowCancelAfterStart;

    private String allowReschedule;

    private String rescheduleFields;

    private Integer rescheduleDeadlineMin;

    private Integer rescheduleLimit;

    private String repeatLimitType;

    private Integer maxPerUserDay;

    private Integer maxPerUserWeek;

    private Integer maxPendingPerUser;

    private Integer quantityMax;

    private String waitlistEnabled;

    private Integer waitlistConfirmMin;

    private Integer overbookCount;

    private Integer holdMinutes;

    private String checkinEnabled;

    private String checkinMode;

    private Integer checkinBeforeMin;

    private Integer checkinAfterMin;

    private Integer noshowLimit;

    private Integer noshowPeriodDays;

    private Integer blacklistDays;

    private String isBlacklistEnabled;

    private String passedPolicy;

    private Integer genAheadDays;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String reminderConfig;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}

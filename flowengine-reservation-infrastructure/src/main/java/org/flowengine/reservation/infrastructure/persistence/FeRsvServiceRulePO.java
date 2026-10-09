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
 *
 * <p>规范 §5.7：本表的 jsonb 列一律由字段上的
 * {@code @TableField(typeHandler = JsonbTypeHandler.class)} 承接，不写手写 XML、不做裸 SQL。
 * 该 handler 以 {@code setObject(i, v, Types.OTHER)} 绑定参数，PG 收到 unknown 才会隐式转 jsonb；
 * 若漏标注解，MyBatis 会走 setString，写库直接报
 * 「列的类型为 jsonb，但表达式的类型为 character varying」。<b>新增 jsonb 列时必须同步补注解。</b>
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

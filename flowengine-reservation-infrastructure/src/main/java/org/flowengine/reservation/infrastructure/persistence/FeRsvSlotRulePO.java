package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 20261009-chenweihua
 * FeRsvSlotRule 持久化对象（fe_rsv_slot_rule）。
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
@TableName("fe_rsv_slot_rule")
public class FeRsvSlotRulePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long serviceId;

    private Long resourceId;

    private String ruleName;

    private Integer weekDay;

    private String weekdays;

    private LocalDate dateFrom;

    private LocalDate dateTo;

    private LocalTime timeFrom;

    private LocalTime timeTo;

    private Integer slotMinutes;

    private Integer slotLengthMin;

    private Integer intervalMin;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String sessions;

    private Integer capacity;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String repeatWhen;

    private Integer priority;

    private String status;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}

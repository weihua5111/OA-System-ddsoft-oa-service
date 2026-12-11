package org.flowengine.pm.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_rate 实体（：PM 通用项目管理） */
@Data
@Accessors(chain = true)
@TableName("pm_rate")
public class PmRate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花ID，序列化为字符串避免前端精度丢失 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private Long userId;
    private String userName;
    private String roleCode;
    private BigDecimal rate;
    private LocalDate effectiveFrom;

    /** 租户ID（TenantLineInnerInterceptor 自动注入条件，缺列即查不出） */
    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 逻辑删除（0存在 1删除）：显式过滤，不用 @TableLogic（手动 SqlSessionFactory 下行为不确定） */
    private String delFlag;

    /**
     * 20261212-chenweihua：费率择优自工时服务收进实体——人费率优先，其次角色费率，再无默认 0；
     * 同级取生效日最新（不晚于工作日），生效日为空视为最早。
     */
    public static BigDecimal pickRate(List<PmRate> rates, Long userId, String roleCode, LocalDate workDate) {
        BigDecimal rate = rates.stream()
                .filter(r -> Objects.equals(r.getUserId(), userId))
                .filter(r -> r.getEffectiveFrom() == null || !r.getEffectiveFrom().isAfter(workDate))
                .max(Comparator.comparing(PmRate::getEffectiveFrom,
                        Comparator.nullsFirst(Comparator.naturalOrder())))
                .map(PmRate::getRate)
                .orElse(null);
        if (rate == null && roleCode != null) {
            rate = rates.stream()
                    .filter(r -> r.getUserId() == null && roleCode.equals(r.getRoleCode()))
                    .filter(r -> r.getEffectiveFrom() == null || !r.getEffectiveFrom().isAfter(workDate))
                    .max(Comparator.comparing(PmRate::getEffectiveFrom,
                            Comparator.nullsFirst(Comparator.naturalOrder())))
                    .map(PmRate::getRate)
                    .orElse(null);
        }
        return rate == null ? BigDecimal.ZERO : rate;
    }
}

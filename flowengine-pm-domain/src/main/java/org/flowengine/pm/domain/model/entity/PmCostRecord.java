package org.flowengine.pm.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_cost_record 实体（：PM 通用项目管理） */
@Data
@Accessors(chain = true)
@TableName("pm_cost_record")
public class PmCostRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花ID，序列化为字符串避免前端精度丢失 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private Long projectId;
    private LocalDate costDate;
    private String subject;
    private BigDecimal amount;
    private Long voucherOssId;
    private String remark;
    private String source;
    private Long sourceId;

    /** 租户ID（TenantLineInnerInterceptor 自动注入条件，缺列即查不出） */
    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 逻辑删除（0存在 1删除）：显式过滤，不用 @TableLogic（手动 SqlSessionFactory 下行为不确定） */
    private String delFlag;

    /** 20261212-chenweihua：工时归集口径自工时服务收进实体；红冲单 hours 为负 → 负数成本回退 AC。登录态字段由应用层补齐 */
    public static PmCostRecord forWorklog(PmWorklog w, BigDecimal rate) {
        PmCostRecord cost = new PmCostRecord();
        cost.setProjectId(w.getProjectId());
        cost.setCostDate(w.getWorkDate());
        cost.setSubject("labor");
        cost.setAmount(w.getHours().multiply(rate).setScale(2, RoundingMode.HALF_UP));
        cost.setSource("worklog");
        cost.setSourceId(w.getId());
        cost.setRemark((w.getRedFlushOf() != null ? "红冲回退 " : "工时归集 ") + w.getUserName()
                + " " + w.getHours().stripTrailingZeros().toPlainString() + "h × " + rate.toPlainString());
        return cost;
    }
}

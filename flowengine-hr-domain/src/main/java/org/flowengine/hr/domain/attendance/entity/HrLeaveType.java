package org.flowengine.hr.domain.attendance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 假期类型（表 hr_leave_type，V20261117_04）。
 * 年假/事假/病假/婚假/产假/陪产假/丧假/调休；
 * pay_ratio 计薪比例 0~1（病假 0.6 为演示制度值）；annual_quota 仅年假 true（调休额度由加班折算写入）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_leave_type")
public class HrLeaveType implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 假期名称 */
    private String name;

    /** 是否带薪（事假 false） */
    private Boolean paid;

    /** 计薪比例 0~1（numeric(5,2)） */
    private BigDecimal payRatio;

    /** 最小请假单位：halfDay 半天 / hour 小时 */
    private String minUnit;

    /** 是否需证明材料（病假/婚假/产假/陪产假 true） */
    private Boolean needAttachment;

    /** 是否走年度额度账本（仅年假 true；调休额度由加班折算写入） */
    private Boolean annualQuota;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    @JsonIgnore
    private String delFlag;

    /** 租户 id */
    @JsonIgnore
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;

    // ==================== 领域规则 ====================

    /** 最小请假单位二值白名单（与前端 attendance.ts minUnit union 同口径） */
    private static final List<String> MIN_UNITS = List.of("halfDay", "hour");

    /** 名称是人工识别入口，空白不可用；返回 trim 后名称（创建与编辑共用） */
    public static String requireName(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new ServiceException("请填写假期名称");
        }
        return raw.trim();
    }

    /** 最小请假单位缺省 halfDay（schema DEFAULT 口径） */
    public static String defaultMinUnit(String raw) {
        return StringUtils.isBlank(raw) ? "halfDay" : raw;
    }

    /** 非白名单值拒绝落库（照 B0 validateContractStatus 口径） */
    public static void requireMinUnit(String minUnit) {
        if (!MIN_UNITS.contains(minUnit)) {
            throw new ServiceException("最小请假单位非法，应为 halfDay/hour");
        }
    }

    /** 计薪比例 0~1（schema numeric(5,2) COMMENT 口径，边界 0 与 1 合法） */
    public static void requirePayRatio(BigDecimal payRatio) {
        if (payRatio.compareTo(BigDecimal.ZERO) < 0 || payRatio.compareTo(BigDecimal.ONE) > 0) {
            throw new ServiceException("计薪比例须在 0~1 之间");
        }
    }

    /**
     * 创建缺省（照 schema DEFAULT）：paid true、needAttachment/annualQuota false、
     * 未删除、乐观锁基数 0、审计四列（操作人/时间由应用层注入，实体不取登录态）。
     * payRatio/minUnit 的缺省与校验在应用层经静态规则先行（校验顺序先于布尔缺省）。
     */
    public void initForCreate(String operator, LocalDateTime now) {
        this.paid = this.paid == null || this.paid;
        this.needAttachment = this.needAttachment != null && this.needAttachment;
        this.annualQuota = this.annualQuota != null && this.annualQuota;
        this.delFlag = "0";
        this.revision = 0;
        this.createBy = operator;
        this.createTime = now;
        this.updateBy = operator;
        this.updateTime = now;
    }

    /**
     * 应用编辑入参（先读后改补丁语义）：名称/minUnit 非空白才覆盖（覆盖即重校），
     * 布尔与 payRatio 非 null 才覆盖（payRatio 覆盖即重校 0~1）；revision null 回退先读值。
     */
    public void applyUpdateFrom(HrLeaveType patch) {
        if (StringUtils.isNotBlank(patch.getName())) {
            this.name = requireName(patch.getName());
        }
        if (patch.getPaid() != null) {
            this.paid = patch.getPaid();
        }
        if (patch.getPayRatio() != null) {
            requirePayRatio(patch.getPayRatio());
            this.payRatio = patch.getPayRatio();
        }
        if (StringUtils.isNotBlank(patch.getMinUnit())) {
            requireMinUnit(patch.getMinUnit());
            this.minUnit = patch.getMinUnit();
        }
        if (patch.getNeedAttachment() != null) {
            this.needAttachment = patch.getNeedAttachment();
        }
        if (patch.getAnnualQuota() != null) {
            this.annualQuota = patch.getAnnualQuota();
        }
        if (patch.getRemark() != null) {
            this.remark = patch.getRemark();
        }
        fallbackRevision(patch.getRevision());
    }

    /** 冻结 DTO 无 revision 字段：null 回退先读值，显式携带覆盖（乐观锁基数，冲突仍由仓储 WHERE revision 裁定） */
    public void fallbackRevision(Integer revision) {
        this.revision = revision != null ? revision : this.revision;
    }

    /** 编辑审计：操作人/时间由应用层注入 */
    public void markUpdated(String operator, LocalDateTime now) {
        this.updateBy = operator;
        this.updateTime = now;
    }
}

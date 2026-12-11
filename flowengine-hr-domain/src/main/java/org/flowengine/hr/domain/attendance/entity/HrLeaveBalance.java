package org.flowengine.hr.domain.attendance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * 假期余额（表 hr_leave_balance，V20261117_04）。
 * 员工×假期类型×年度唯一（部分唯一索引 WHERE del_flag='0'）；
 * 单位统一「天」（调休 8 小时折算 1 天，半天 0.5）；余额=quota-used-frozen；frozen 审批中冻结，驳回/取消解冻，生效转 used。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_leave_balance")
public class HrLeaveBalance implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工 sys_user.user_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 假期类型 hr_leave_type.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long leaveTypeId;

    /** 额度年度 */
    private Integer year;

    /** 年度额度（天；年假法定阶梯 0/5/10/15，调休半天粒度 0.5） */
    private BigDecimal quota;

    /** 已使用（天） */
    private BigDecimal used;

    /** 审批中冻结（天；单据驳回/取消解冻，生效转 used） */
    private BigDecimal frozen;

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

    /**
     * 发放三元组必填 + 年度有效范围（前端 leave-balance.vue saveGrant 1970~2100 同口径）。
     * 顺序：员工 → 假期类型 → 年度必填 → 年度范围；重复发放查重需仓储，留在应用层。
     */
    public static void requireGrantTarget(Long userId, Long leaveTypeId, Integer year) {
        if (userId == null) {
            throw new ServiceException("请选择员工");
        }
        if (leaveTypeId == null) {
            throw new ServiceException("请选择假期类型");
        }
        if (year == null) {
            throw new ServiceException("请填写额度年度");
        }
        if (year < 1970 || year > 2100) {
            throw new ServiceException("年度须为有效年份");
        }
    }

    /** 天数字段缺省 0（DB DEFAULT 0），负数拒绝（余额/已用/冻结无负值语义）；统一 scale2 HALF_UP */
    public static BigDecimal nonNegativeDays(BigDecimal value, String label) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException(label + "不能为负数");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    /** 创建缺省：未删除、乐观锁基数 0、审计四列（操作人/时间由应用层注入，实体不取登录态） */
    public void initForCreate(String operator, LocalDateTime now) {
        this.delFlag = "0";
        this.revision = 0;
        this.createBy = operator;
        this.createTime = now;
        this.updateBy = operator;
        this.updateTime = now;
    }

    /**
     * 应用编辑入参（先读后改补丁语义）：天数非 null 才覆盖（覆盖即重校非负并 scale2）；
     * 不碰 userId/leaveTypeId/year（账本归属三元组不可迁移）；revision null 回退先读值。
     */
    public void applyUpdateFrom(HrLeaveBalance patch) {
        if (patch.getQuota() != null) {
            this.quota = nonNegativeDays(patch.getQuota(), "年度额度");
        }
        if (patch.getUsed() != null) {
            this.used = nonNegativeDays(patch.getUsed(), "已使用");
        }
        if (patch.getFrozen() != null) {
            this.frozen = nonNegativeDays(patch.getFrozen(), "冻结");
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

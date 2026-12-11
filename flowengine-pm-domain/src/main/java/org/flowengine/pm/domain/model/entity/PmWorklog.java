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
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;

/** pm_worklog 实体（：PM 通用项目管理） */
@Data
@Accessors(chain = true)
@TableName("pm_worklog")
public class PmWorklog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花ID，序列化为字符串避免前端精度丢失 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private Long projectId;
    private Long taskId;
    private Long userId;
    private String userName;
    private LocalDate workDate;
    private BigDecimal hours;
    private String workType;
    private String remark;
    private String status;
    private Long approverId;
    private String approverName;
    private LocalDateTime approvedAt;
    private String rejectReason;
    private Long redFlushOf;
    private Integer version;

    /** 租户ID（TenantLineInnerInterceptor 自动注入条件，缺列即查不出） */
    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 逻辑删除（0存在 1删除）：显式过滤，不用 @TableLogic（手动 SqlSessionFactory 下行为不确定） */
    private String delFlag;

    // 20261212-chenweihua：纯规则自 PmWorklogApplicationService 收进实体，文案与校验顺序逐字不变
    /** 单条上限 24h：一天物理上限 */
    private static final BigDecimal HOURS_MAX = new BigDecimal("24");
    /** 契约 05 §11：同人同日合计 12h 硬限拒绝、8h 软提示不拒绝 */
    private static final BigDecimal DAY_HARD_LIMIT = new BigDecimal("12");
    private static final BigDecimal DAY_SOFT_LIMIT = new BigDecimal("8");

    /** 红冲单 hours 为负、正常单为正；校验顺序：空→绝对值上限→符号 */
    public static void validateHours(BigDecimal hours, boolean redFlush) {
        if (hours == null) {
            throw new ServiceException("工时不能为空");
        }
        if (hours.abs().compareTo(HOURS_MAX) > 0) {
            throw new ServiceException("单条工时不能超过 24 小时");
        }
        if (redFlush && hours.signum() >= 0) {
            throw new ServiceException("红冲单工时必须为负数");
        }
        if (!redFlush && hours.signum() <= 0) {
            throw new ServiceException("工时必须大于 0");
        }
    }

    public static void requireNotFutureDate(LocalDate workDate) {
        if (workDate.isAfter(LocalDate.now())) {
            throw new ServiceException("工作日期不能是未来日期");
        }
    }

    public void requireSubmittable() {
        if (!"draft".equals(status) && !"rejected".equals(status)) {
            throw new ServiceException("只有草稿或已驳回工时可提交（#" + id + "）");
        }
    }

    public void requireApprovable() {
        if (!"submitted".equals(status)) {
            throw new ServiceException("只有已提交工时可审批（#" + id + "）");
        }
    }

    public void requireRedFlushable() {
        if (!"approved".equals(status)) {
            throw new ServiceException("只有已通过的工时可红冲");
        }
    }

    /** 仅状态判定；归属（本人）判定需登录态，留应用层且先于本判定 */
    public void requireEditableStatus() {
        if (!"draft".equals(status) && !"rejected".equals(status)) {
            throw new ServiceException("已提交或已通过的工时不可修改/删除");
        }
    }

    /** action 由入口给出（create「记录」/ update「保存」），实体只统一判定与文案模板 */
    public static void requireWithinDayHardLimit(BigDecimal dayTotal, String action) {
        if (dayTotal.compareTo(DAY_HARD_LIMIT) > 0) {
            throw new ServiceException("当日工时合计 " + dayTotal.stripTrailingZeros().toPlainString()
                    + "h，超过 12 小时硬限，无法" + action);
        }
    }

    /** 超 8h 软限返回提示文案，否则 null（不拒绝，由前端提示） */
    public static String daySoftLimitMessage(BigDecimal dayTotal) {
        if (dayTotal.compareTo(DAY_SOFT_LIMIT) <= 0) {
            return null;
        }
        return "记录成功，但当日工时合计已达 " + dayTotal.stripTrailingZeros().toPlainString()
                + " 小时（超过 8 小时），请注意工作负荷";
    }

    /** 创建缺省与归属继承；租户/创建人等登录态字段由应用层补齐 */
    public static PmWorklog forCreate(PmWorklog cmd, Long userId, String userName) {
        PmWorklog entity = new PmWorklog();
        entity.setProjectId(cmd.getProjectId());
        entity.setTaskId(cmd.getTaskId());
        entity.setUserId(userId);
        entity.setUserName(userName);
        entity.setWorkDate(cmd.getWorkDate());
        entity.setHours(cmd.getHours());
        entity.setWorkType(StringUtils.isBlank(cmd.getWorkType()) ? "dev" : cmd.getWorkType());
        entity.setRemark(cmd.getRemark());
        entity.setStatus("draft");
        entity.setVersion(0);
        return entity;
    }

    /** 红冲单：负数草稿走正常 submit/approve，原记录不动；登录态字段由应用层补齐 */
    public PmWorklog redFlushCopy() {
        PmWorklog flush = new PmWorklog();
        flush.setProjectId(projectId);
        flush.setTaskId(taskId);
        flush.setUserId(userId);
        flush.setUserName(userName);
        flush.setWorkDate(workDate);
        flush.setHours(hours.negate());
        flush.setWorkType(workType);
        flush.setRemark("红冲 #" + id);
        flush.setStatus("draft");
        flush.setRedFlushOf(id);
        flush.setVersion(0);
        return flush;
    }
}

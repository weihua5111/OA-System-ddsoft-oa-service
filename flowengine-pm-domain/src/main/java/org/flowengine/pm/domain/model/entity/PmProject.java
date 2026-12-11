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
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;

/** pm_project 实体（：PM 通用项目管理） */
@Data
@Accessors(chain = true)
@TableName("pm_project")
public class PmProject implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花ID，序列化为字符串避免前端精度丢失 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String projectCode;
    private String projectKey;
    private String name;
    private Long programId;
    private Long typeId;
    private String typeCode;
    private Integer templateVersion;
    private String configJson;
    private String status;
    private Long sponsorId;
    private String sponsorName;
    private Long managerId;
    private String managerName;
    private Long deptId;
    private String visibility;
    private String priority;
    private String health;
    private String healthManual;
    private String healthReason;
    private String description;
    private String objectives;
    private String scope;
    private String businessCase;
    private LocalDate plannedStart;
    private LocalDate plannedEnd;
    private LocalDate actualStart;
    private LocalDate actualEnd;
    private LocalDate forecastEnd;
    private Integer progress;
    private BigDecimal budgetTotal;
    private Long currentStageId;
    private Integer taskSeq;
    private Integer riskSeq;
    private Integer issueSeq;
    private Integer changeSeq;
    private String reviewNote;
    private Integer version;

    /** 租户ID（TenantLineInnerInterceptor 自动注入条件，缺列即查不出） */
    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 逻辑删除（0存在 1删除）：显式过滤，不用 @TableLogic（手动 SqlSessionFactory 下行为不确定） */
    private String delFlag;

    // 20261212-chenweihua：立项四态门禁纯规则自 PmProjectApplicationService 收进实体，文案与顺序逐字不变

    public void requireSubmittable() {
        if (!"draft".equals(status) && !"rejected".equals(status)) {
            throw new ServiceException("只有草稿或已驳回状态可提交评审");
        }
    }

    /** 必填门禁前移：缺项按固定顺序聚合提示，全齐后再查日期顺序 */
    public void requireReviewReady() {
        List<String> missing = new ArrayList<>();
        if (StringUtils.isBlank(name)) {
            missing.add("项目名称");
        }
        if (typeId == null) {
            missing.add("项目类型");
        }
        if (sponsorId == null) {
            missing.add("发起人");
        }
        if (managerId == null) {
            missing.add("拟任负责人");
        }
        if (StringUtils.isBlank(objectives)) {
            missing.add("目标与成功标准");
        }
        if (plannedStart == null || plannedEnd == null) {
            missing.add("计划起止日期");
        }
        if (budgetTotal == null || budgetTotal.signum() <= 0) {
            missing.add("概算预算");
        }
        if (!missing.isEmpty()) {
            throw new ServiceException("提交评审前必须填写：" + String.join("、", missing));
        }
        if (plannedEnd.isBefore(plannedStart)) {
            throw new ServiceException("计划结束日期不能早于开始日期");
        }
    }

    public void requireReviewable() {
        if (!"pending_review".equals(status) && !"reviewing".equals(status)) {
            throw new ServiceException("当前状态不可评审");
        }
    }

    /** approved 通过 / rejected 驳回 / hold 搁置（评审中） */
    public static String reviewNextStatus(String result) {
        return switch (result == null ? "" : result) {
            case "approved" -> "approved";
            case "rejected" -> "rejected";
            case "hold" -> "reviewing";
            default -> throw new ServiceException("评审结论只能是 approved/rejected/hold");
        };
    }

    public static void requireReviewNote(String next, String note) {
        if ("rejected".equals(next) && StringUtils.isBlank(note)) {
            throw new ServiceException("驳回必须填写意见");
        }
    }

    public void requireStartable() {
        if (!"approved".equals(status)) {
            throw new ServiceException("只有已立项项目可启动");
        }
    }

    public void requireCancellable() {
        if (!"draft".equals(status) && !"pending_review".equals(status)) {
            throw new ServiceException("只有草稿或待评审项目可取消");
        }
    }

    public void requireArchivable(boolean unarchive) {
        String expect = unarchive ? "archived" : "active";
        if (!expect.equals(status)) {
            throw new ServiceException(unarchive ? "只有已归档项目可取消归档" : "只有进行中项目可归档");
        }
    }

    /** 创建缺省；负责人/发起人缺省到登录人需登录态，留应用层 */
    public void applyCreateDefaults() {
        status = "draft";
        if (visibility == null) {
            visibility = "private";
        }
        if (priority == null) {
            priority = "P2";
        }
        health = "green";
        healthManual = "0";
        progress = 0;
        taskSeq = 0;
        version = 0;
    }

    /** 编号尾部数字；非数字后缀按 0 处理，避免历史脏数据阻断分配 */
    public static long numericSuffix(String code, String prefix) {
        if (code == null || !code.startsWith(prefix)) {
            return 0;
        }
        String tail = code.substring(prefix.length());
        if (tail.isEmpty() || !tail.chars().allMatch(Character::isDigit)) {
            return 0;
        }
        try {
            return Long.parseLong(tail);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}

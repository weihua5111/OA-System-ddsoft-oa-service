package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.okr.domain.enums.CycleStatusEnum;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * OKR 周期。
 * 一个周期是 OKR 的时间容器，周期外不允许挂目标。
 *
 * <p>week_count 落库而非每次按起止日现算：周次推算口径一旦调整（比如是否含首周不满一周），
 * 现算会让历史打卡的「第几周」集体漂移，而打卡记录一旦漂移，漏填统计与打卡日历全线错位。
 * 落库后口径与写入当时一致，历史不可变。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>（规范 §5.3 只管增量：新实体禁止挂
 * @TableName/@TableId）。表映射在 infrastructure 侧的 FeOkrCyclePO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeOkrCycle implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String cycleName;

    private String cycleCode;

    /** quarter 季度 / half_year 半年 / year 年度 */
    private String cycleType;

    private LocalDate startDate;

    private LocalDate endDate;

    /** 周期总周数，创建时推算落库 */
    private Integer weekCount;

    /** draft / active / scoring / archived，见 CycleStatusEnum */
    private String status;

    /** 1 当前周期，全局唯一由服务层保证 */
    private String isCurrent;

    private Long deptId;

    private String remark;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;

    // ==================== 领域规则 ====================
    // 这些不变量原先写在 CycleApplicationService 里，归档判断还在另外五个服务各写一遍。
    // 规则跟着数据走：任何入口改这个实体都过同一套校验。

    /** 一周天数，周次推算的分母 */
    private static final int DAYS_PER_WEEK = 7;

    /**
     * 周次推算。向上取整，且最短算 1 周。
     * 「13 周 + 2 天」的季度必须报 14 周——报 13 周会让最后一周的打卡落在周期之外，
     * 漏填提醒与打卡日历都会少一周。单日周期同理必须算 1 周而不是 0 周，
     * 0 周会让「第几周」的正整数约束直接失效。
     */
    public static int calcWeekCount(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            throw new ServiceException("周期起止日期不能为空");
        }
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days <= 0) {
            throw new ServiceException("结束日期不能早于开始日期");
        }
        long weeks = (days + DAYS_PER_WEEK - 1) / DAYS_PER_WEEK;
        return (int) Math.max(1L, weeks);
    }

    /**
     * 是否已归档。归档是周期级决定，全 okr 的写准入都问这一个谓词，
     * 不再各自写 {@code ofCode(status) == ARCHIVED} 或 {@code "archived".equals(status)}。
     * 两种旧写法等价（ofCode 对未知码回落 DRAFT，不会误判归档），本谓词沿用 ofCode 口径。
     */
    public boolean isArchived() {
        return CycleStatusEnum.ofCode(status) == CycleStatusEnum.ARCHIVED;
    }

    /** 归档只读守卫：周期自身的修改与删除前置调用。 */
    public void requireMutable() {
        if (isArchived()) {
            throw new ServiceException("周期已归档，归档后不可修改");
        }
    }

    /** 名称是人工识别入口，空白不可用。创建与更新共用。 */
    public void requireName() {
        if (StringUtils.isBlank(cycleName)) {
            throw new ServiceException("周期名称不能为空");
        }
    }

    /**
     * 创建时的缺省值：推算并落库周次、草稿态、非当前、未删除。
     * 只补空值，不覆盖显式传入的状态与当前标记。
     *
     * <p>周次创建时即落库而非每次现算：口径一旦调整，现算会让历史打卡的
     * 「第几周」集体漂移（见类注释）。
     */
    public void initForCreate() {
        this.weekCount = calcWeekCount(startDate, endDate);
        if (StringUtils.isBlank(status)) {
            this.status = CycleStatusEnum.DRAFT.getCode();
        }
        if (StringUtils.isBlank(isCurrent)) {
            this.isCurrent = "0";
        }
        this.delFlag = "0";
    }

    /**
     * 应用日期区间变更：起止都给了才生效，倒挂拒绝，生效即重算周次。
     * 只给一侧不动日期——与既有更新口径一致（前端整表回传，缺侧视为不改）。
     */
    public void applyDateRange(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            return;
        }
        if (end.isBefore(start)) {
            throw new ServiceException("结束日期不能早于开始日期");
        }
        this.startDate = start;
        this.endDate = end;
        this.weekCount = calcWeekCount(start, end);
    }

    /**
     * 应用编辑入参：名称必填，日期区间按 {@link #applyDateRange} 规则变更，
     * 其余展示与归属字段直接覆盖。状态与当前标记不在此列——
     * 它们走状态机与「设为当前」专用入口，不允许经编辑接口绕过。
     */
    public void applyUpdateFrom(FeOkrCycle patch) {
        // 校验的是入参名称而非自身旧值：编辑接口允许改名，空白的新名称必须被拦下
        patch.requireName();
        applyDateRange(patch.getStartDate(), patch.getEndDate());
        this.cycleName = patch.getCycleName();
        this.cycleCode = patch.getCycleCode();
        this.cycleType = patch.getCycleType();
        this.remark = patch.getRemark();
        this.deptId = patch.getDeptId();
    }

    /**
     * 状态流转：合法性由 {@link CycleStatusEnum#canTransitionTo} 单一裁定，
     * 落目标状态并返回流转前的状态（调用方留痕要用旧值）。
     *
     * @param target 目标状态，null 拒绝
     * @return 流转前的状态
     */
    public CycleStatusEnum transitionTo(CycleStatusEnum target) {
        CycleStatusEnum current = CycleStatusEnum.ofCode(status);
        if (target == null) {
            throw new ServiceException("目标状态不能为空");
        }
        if (!current.canTransitionTo(target)) {
            throw new ServiceException("周期状态不允许从「" + current.getLabel()
                    + "」变更为「" + target.getLabel() + "」");
        }
        this.status = target.getCode();
        return current;
    }
}

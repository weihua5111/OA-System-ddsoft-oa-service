package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.enums.KrMetricTypeEnum;
import org.flowengine.okr.domain.enums.KrTypeEnum;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.service.ProgressCalculator;
import org.flowengine.okr.domain.service.ScoringEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 关键结果应用服务（方案 §4 M3，9 项：4 种指标类型、Committed/Aspirational、
 * 先进+滞后指标、方向、进度推算）。
 *
 * <p>20261010-chenweihua：<b>本类是「任务完成 ≠ KR 达成」红线的守卫点</b>。
 * progress 只由 {@link #calcAndFillProgress} 按三值推算，且该方法<b>只允许 CheckIn 调用</b>。
 * 任务/项目进度一律经 OkrTaskGateway/OkrProjectGateway 只读展示，绝不写入本服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KeyResultApplicationService {

    private final FeOkrKeyResultRepository keyResultRepository;
    private final FeOkrObjectiveRepository objectiveRepository;
    private final FeOkrCycleRepository cycleRepository;

    /**
     * 创建 KR。
     *
     * <p>20261010-chenweihua：基线（startValue）必填是方案 §4 M4 的硬要求——
     * 不填基线则 (current-0)/(target-0) 会给出一个看似合理的百分比，
     * 任何进步都被算成达成，评分彻底失去区分度。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(FeOkrKeyResult kr) {
        if (kr == null) {
            throw new ServiceException("关键结果信息不能为空");
        }
        if (StringUtils.isBlank(kr.getTitle())) {
            throw new ServiceException("关键结果标题不能为空");
        }
        if (kr.getOwnerId() == null) {
            throw new ServiceException("关键结果负责人不能为空");
        }
        if (kr.getObjectiveId() == null) {
            throw new ServiceException("关键结果必须挂在一个目标下");
        }
        FeOkrObjective objective = objectiveRepository.selectById(kr.getObjectiveId());
        if (objective == null) {
            throw new ServiceException("目标不存在或已删除");
        }
        // 归档只读：KR 挂在目标上，目标挂在周期上，写之前必须一路问到周期状态
        assertCycleWritable(requireCycle(objective.getCycleId()));
        // 周期继承自目标，避免 KR 与 O 分属不同周期造成统计口径分裂
        kr.setCycleId(objective.getCycleId());
        kr.setDeptId(kr.getDeptId() == null ? objective.getDeptId() : kr.getDeptId());

        validateMetricAndValues(kr);
        if (StringUtils.isBlank(kr.getKrType())) {
            kr.setKrType(KrTypeEnum.COMMITTED.getCode());
        }
        if (StringUtils.isBlank(kr.getDirection())) {
            kr.setDirection(KrDirectionEnum.INCREASE.getCode());
        }
        if (StringUtils.isBlank(kr.getStatus())) {
            kr.setStatus("active");
        }
        kr.setDelFlag("0");
        // 进度由三值推算，忽略调用方传入值（外部赋值会让红线失守）
        kr.setProgress(computeProgress(kr));
        return keyResultRepository.insert(kr);
    }

    /**
     * 更新 KR。
     * 20261010-chenweihua：currentValue 与 progress 不允许经本方法改——
     * 它们只能由打卡链路（CheckInApplicationService）写入，
     * 否则「进度 = 打卡产出」这条链路会被绕过。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FeOkrKeyResult kr) {
        if (kr == null || kr.getId() == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        FeOkrKeyResult exist = requireExists(kr.getId());
        assertCycleWritable(requireCycle(exist.getCycleId()));
        if (StringUtils.isBlank(kr.getTitle())) {
            throw new ServiceException("关键结果标题不能为空");
        }
        if (kr.getOwnerId() == null) {
            throw new ServiceException("关键结果负责人不能为空");
        }
        validateMetricAndValues(kr);
        exist.setTitle(kr.getTitle());
        exist.setDescription(kr.getDescription());
        exist.setMetricType(kr.getMetricType());
        exist.setKrType(kr.getKrType());
        exist.setDirection(kr.getDirection());
        exist.setUnit(kr.getUnit());
        exist.setStartValue(kr.getStartValue());
        exist.setTargetValue(kr.getTargetValue());
        exist.setOwnerId(kr.getOwnerId());
        exist.setWeight(kr.getWeight());
        exist.setSortOrder(kr.getSortOrder());
        // 基线/目标变了，进度随之重算（但不改 currentValue，它是打卡的事实记录）
        exist.setProgress(computeProgress(exist));
        keyResultRepository.update(exist);
    }

    /**
     * 推算并回填进度（<b>仅供打卡链路调用</b>）。
     *
     * <p>20261010-chenweihua：方法名带 calc 前缀是刻意的，便于在评审时一眼看出
     * 「谁在改进度」。任务联动提示走的是只读网关，永远调不到这里。
     *
     * @param keyResultId  KR 主键
     * @param currentValue 本次打卡的当前值
     */
    @Transactional(rollbackFor = Exception.class)
    public void calcAndFillProgress(Long keyResultId, BigDecimal currentValue) {
        FeOkrKeyResult exist = requireExists(keyResultId);
        // 归档只读：这是本类最危险的一条写路径 —— 归档后补一次打卡就能把已成定论的
        // 进度与建议分一起改掉，而分数已经上报，改完没有任何痕迹对得上
        assertCycleWritable(requireCycle(exist.getCycleId()));
        exist.setCurrentValue(currentValue);
        exist.setProgress(computeProgress(exist));
        // 同步建议分：分数派生自三值，三值一变分数就过期，留在库里会是错的
        exist.setScore(ScoringEngine.calcScore(exist.getStartValue(), exist.getTargetValue(),
                exist.getCurrentValue(), KrDirectionEnum.ofCode(exist.getDirection())));
        keyResultRepository.update(exist);
    }

    /** 查详情 */
    public FeOkrKeyResult detail(Long id) {
        return requireExists(id);
    }

    /** 查某目标下全部 KR */
    public List<FeOkrKeyResult> listByObjective(Long objectiveId) {
        if (objectiveId == null) {
            throw new ServiceException("目标 id 不能为空");
        }
        return keyResultRepository.selectByObjectiveId(objectiveId);
    }

    /** 分页查 KR */
    public PageResult<FeOkrKeyResult> page(int pageNum, int pageSize, Long cycleId, Long objectiveId,
                                            Long ownerId, String status, String keyword) {
        return keyResultRepository.selectPage(pageNum, pageSize, cycleId, objectiveId, ownerId, status, keyword);
    }

    /** 逻辑删除 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeOkrKeyResult exist = requireExists(id);
        assertCycleWritable(requireCycle(exist.getCycleId()));
        keyResultRepository.deleteById(id);
    }

    /**
     * 指标类型与三值的联合校验。
     * 20261010-chenweihua：数值型必须有基线+目标且二者不等（否则分母为 0 永不评分），
     * 且方向与数值大小必须自洽（decrease 型不能 target > start，那是方向填反的信号）。
     * 里程碑型跳过数值校验——它本来就没有数值。
     */
    private void validateMetricAndValues(FeOkrKeyResult kr) {
        KrMetricTypeEnum metricType = KrMetricTypeEnum.ofCode(kr.getMetricType());
        if (StringUtils.isNotBlank(kr.getMetricType())) {
            boolean known = false;
            for (KrMetricTypeEnum item : KrMetricTypeEnum.values()) {
                if (item.getCode().equals(kr.getMetricType())) {
                    known = true;
                    break;
                }
            }
            if (!known) {
                throw new ServiceException("非法指标类型：" + kr.getMetricType());
            }
        }
        if (metricType == KrMetricTypeEnum.MILESTONE || metricType == KrMetricTypeEnum.BOOLEAN) {
            return;
        }
        if (kr.getStartValue() == null) {
            throw new ServiceException("关键结果必须填写基线值");
        }
        if (kr.getTargetValue() == null) {
            throw new ServiceException("关键结果必须填写目标值");
        }
        if (kr.getStartValue().compareTo(kr.getTargetValue()) == 0) {
            throw new ServiceException("基线值与目标值不能相同，否则无法计算评分");
        }
        KrDirectionEnum direction = KrDirectionEnum.ofCode(kr.getDirection());
        if (direction == KrDirectionEnum.DECREASE
                && kr.getTargetValue().compareTo(kr.getStartValue()) > 0) {
            // 降本类 KR：目标值应当小于基线。反了说明方向字段与实际数据打架
            throw new ServiceException("逆向指标的目标值应小于基线值，请检查方向或数值");
        }
        if (direction == KrDirectionEnum.INCREASE
                && kr.getTargetValue().compareTo(kr.getStartValue()) < 0) {
            throw new ServiceException("正向指标的目标值应大于基线值，请检查方向或数值");
        }
    }

    /** 按三值推算进度（内部调用，永不用外部传入的 progress） */
    private int computeProgress(FeOkrKeyResult kr) {
        return ProgressCalculator.calcPercent(kr.getStartValue(), kr.getTargetValue(),
                kr.getCurrentValue(), KrDirectionEnum.ofCode(kr.getDirection()));
    }

    /** 取 KR 所属周期，取不到就是数据不一致，不能默认放行（放行等于归档守卫失效） */
    private FeOkrCycle requireCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("关键结果所属周期不能为空");
        }
        FeOkrCycle cycle = cycleRepository.selectById(cycleId);
        if (cycle == null) {
            throw new ServiceException("关键结果所属周期不存在或已删除");
        }
        return cycle;
    }

    /**
     * 归档周期只读（方案 §4 M1）。
     * 20261010-chenweihua：判据挂在周期状态上而不是 KR 自身的 status ——
     * 归档是周期级决定，KR 的 active/closed 是执行态，两者混用会让「这个 KR 为什么不能改」
     * 变成要先看两个字段才能回答的问题。
     */
    private void assertCycleWritable(FeOkrCycle cycle) {
        if (CycleStatusEnum.ofCode(cycle.getStatus()) == CycleStatusEnum.ARCHIVED) {
            throw new ServiceException("周期已归档，归档后不可修改关键结果");
        }
    }

    private FeOkrKeyResult requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        FeOkrKeyResult exist = keyResultRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("关键结果不存在或已删除");
        }
        return exist;
    }
}

package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.enums.ChangeActionEnum;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.application.support.OkrChangeRecorder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 周期应用服务（方案 §4 M1，6 项：状态机、当前周期识别、周次推算、归档只读）。
 *
 * <p>20261010-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 §5.4：出现任何 *Mapper 字段即违规）。
 *
 * <p><b>只读周期是否已归档的判断放在本层而非领域层</b>：归档只读是一条「写操作的准入规则」，
 * 与具体写操作绑定（新建目标时要拦、改名称时要拦），放领域实体上会让每个实体都得知道自己的周期状态。
 *
 * <p><b>20261010-chenweihua（M10 数据权限：刻意不接入）</b>：本服务不注入
 * {@code OkrDataScopeResolver}，这是<b>决定</b>而非遗漏。周期是<b>全公司共享的
 * 时间轴配置</b>，不是某个部门的数据——「2026 Q4」对所有部门是同一个周期。
 * 若按部门过滤周期列表，结果是<b>所有人都看不到任何周期</b>（周期本身没有 dept_id），
 * OKR 整体不可用。数据权限的正确边界是「谁的目标/KR/打卡」，而不是「有哪些周期」。
 *
 * <p><b>20261106-chenweihua（M7 自动留痕）</b>：周期的每次改动都进变更表。理由是周期的
 * 影响面比单个目标更大——改起止日期会让<b>已打卡记录的「第几周」整体重排</b>（打卡日历、
 * 漏填统计同时错位），状态流转决定<b>全员</b>能不能填卡。事后有人问「这季度的周次怎么和
 * 日历对不上」，唯一的凭据就是这条留痕：谁在什么时候把开始日从几号改成了几号。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CycleApplicationService {

    private final FeOkrCycleRepository cycleRepository;
    private final OkrChangeRecorder changeRecorder;

    /** 一周天数，周次推算的分母 */
    private static final int DAYS_PER_WEEK = 7;

    /**
     * 创建周期。
     *
     * <p>20261010-chenweihua：创建时即推算并落库 week_count —— 理由见实体注释
     * （现算会让历史打卡的「第几周」随口径调整而漂移）。
     *
     * @param cycle 周期实体
     * @return 新周期主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(FeOkrCycle cycle) {
        validateForCreate(cycle);
        cycle.setWeekCount(calcWeekCount(cycle.getStartDate(), cycle.getEndDate()));
        if (StringUtils.isBlank(cycle.getStatus())) {
            cycle.setStatus(CycleStatusEnum.DRAFT.getCode());
        }
        if (StringUtils.isBlank(cycle.getIsCurrent())) {
            cycle.setIsCurrent("0");
        }
        cycle.setDelFlag("0");
        Long id = cycleRepository.insert(cycle);
        changeRecorder.recordCreate(OkrChangeRecorder.TYPE_CYCLE, id, id, cycle, null);
        return id;
    }

    /**
     * 更新周期。
     * 20261010-chenweihua：归档只读的拦截点之一。日期区间若变更则同步重算周次，
     * 否则会出现「日期改了但周次数还是旧的」——打卡日历会立即错位。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FeOkrCycle cycle) {
        if (cycle == null || cycle.getId() == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        FeOkrCycle exist = requireExists(cycle.getId());
        assertNotArchived(exist);
        Map<String, Object> before = changeRecorder.trace(exist);
        if (StringUtils.isBlank(cycle.getCycleName())) {
            throw new ServiceException("周期名称不能为空");
        }
        if (cycle.getStartDate() != null && cycle.getEndDate() != null) {
            if (cycle.getEndDate().isBefore(cycle.getStartDate())) {
                throw new ServiceException("结束日期不能早于开始日期");
            }
            exist.setStartDate(cycle.getStartDate());
            exist.setEndDate(cycle.getEndDate());
            exist.setWeekCount(calcWeekCount(cycle.getStartDate(), cycle.getEndDate()));
        }
        exist.setCycleName(cycle.getCycleName());
        exist.setCycleCode(cycle.getCycleCode());
        exist.setCycleType(cycle.getCycleType());
        exist.setRemark(cycle.getRemark());
        exist.setDeptId(cycle.getDeptId());
        cycleRepository.update(exist);
        changeRecorder.recordFieldChanges(OkrChangeRecorder.TYPE_CYCLE, exist.getId(), exist.getId(),
                before, exist, null);
    }

    /**
     * 状态流转。
     * 20261010-chenweihua：合法性判定委托 CycleStatusEnum.canTransitionTo，
     * 保证状态机只有一处定义（服务层各写 if 必然出现口径分叉）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, CycleStatusEnum target) {
        FeOkrCycle exist = requireExists(id);
        CycleStatusEnum current = CycleStatusEnum.ofCode(exist.getStatus());
        if (target == null) {
            throw new ServiceException("目标状态不能为空");
        }
        if (!current.canTransitionTo(target)) {
            throw new ServiceException("周期状态不允许从「" + current.getLabel()
                    + "」变更为「" + target.getLabel() + "」");
        }
        exist.setStatus(target.getCode());
        cycleRepository.update(exist);
        // 状态流转是「事件」而不是「字段编辑」，单独用 STATUS_CHANGE 归类：
        // 复盘要筛「什么时候进入评分期」，混在 update 里筛不出来
        changeRecorder.record(OkrChangeRecorder.TYPE_CYCLE, exist.getId(), exist.getId(),
                ChangeActionEnum.STATUS_CHANGE, "status",
                changeRecorder.json(current.getCode()), changeRecorder.json(target.getCode()),
                "周期状态：" + current.getLabel() + " → " + target.getLabel());
    }

    /**
     * 设为当前周期。
     * 20261010-chenweihua：先清空其他周期的当前标记再置位，两条语句同一事务——
     * 「当前周期全局唯一」是业务约束，靠先查全表再逐条更新会并发写重，
     * 交给库层一条 UPDATE 完成。
     */
    @Transactional(rollbackFor = Exception.class)
    public void setCurrent(Long id) {
        FeOkrCycle exist = requireExists(id);
        if (CycleStatusEnum.ofCode(exist.getStatus()) == CycleStatusEnum.ARCHIVED) {
            throw new ServiceException("已归档的周期不能设为当前周期");
        }
        Map<String, Object> before = changeRecorder.trace(exist);
        cycleRepository.clearCurrentExcept(id);
        exist.setIsCurrent("1");
        cycleRepository.update(exist);
        changeRecorder.recordFieldChanges(OkrChangeRecorder.TYPE_CYCLE, exist.getId(), exist.getId(),
                before, exist, "设为当前周期");
    }

    /** 查当前周期（「当前周期识别」）；无当前周期返回 null，不抛异常 */
    public FeOkrCycle currentCycle() {
        return cycleRepository.selectCurrent();
    }

    /** 当前周期 id，供其他服务做默认周期回填 */
    public Long currentCycleId() {
        FeOkrCycle current = cycleRepository.selectCurrent();
        return current == null ? null : current.getId();
    }

    /** 按主键查，不存在抛业务异常 */
    public FeOkrCycle detail(Long id) {
        return requireExists(id);
    }

    /** 分页查周期 */
    public PageResult<FeOkrCycle> page(int pageNum, int pageSize, String status, String keyword) {
        return cycleRepository.selectPage(pageNum, pageSize, status, keyword);
    }

    /** 全部周期 */
    public List<FeOkrCycle> listAll() {
        return cycleRepository.selectAll();
    }

    /** 逻辑删除 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeOkrCycle exist = requireExists(id);
        assertNotArchived(exist);
        cycleRepository.deleteById(id);
        changeRecorder.recordDelete(OkrChangeRecorder.TYPE_CYCLE, id, id, exist, null);
    }

    /**
     * 周次推算。
     * 20261010-chenweihua：向上取整，且最短算 1 周。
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

    /** 创建前校验：名称非空、日期区间合法、名称不重复 */
    private void validateForCreate(FeOkrCycle cycle) {
        if (cycle == null) {
            throw new ServiceException("周期信息不能为空");
        }
        if (StringUtils.isBlank(cycle.getCycleName())) {
            throw new ServiceException("周期名称不能为空");
        }
        calcWeekCount(cycle.getStartDate(), cycle.getEndDate());
        boolean duplicated = cycleRepository.selectAll().stream()
                .anyMatch(c -> Objects.equals(c.getCycleName(), cycle.getCycleName()));
        if (duplicated) {
            throw new ServiceException("周期名称「" + cycle.getCycleName() + "」已存在，请换一个名称");
        }
    }

    private FeOkrCycle requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        FeOkrCycle exist = cycleRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("周期不存在或已删除");
        }
        return exist;
    }

    /** 归档只读守卫：所有写操作前置调用 */
    private void assertNotArchived(FeOkrCycle cycle) {
        if (CycleStatusEnum.ofCode(cycle.getStatus()) == CycleStatusEnum.ARCHIVED) {
            throw new ServiceException("周期已归档，归档后不可修改");
        }
    }
}

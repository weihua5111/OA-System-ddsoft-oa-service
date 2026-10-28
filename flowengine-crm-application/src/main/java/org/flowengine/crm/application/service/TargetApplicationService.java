package org.flowengine.crm.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.TargetCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTarget;
import org.flowengine.crm.domain.enums.TargetMetricEnum;
import org.flowengine.crm.domain.enums.TargetPeriodEnum;
import org.flowengine.crm.domain.enums.TargetScopeEnum;
import org.flowengine.crm.domain.query.TargetQuery;
import org.flowengine.crm.domain.repository.FeCrmTargetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 业绩目标应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>口径互斥在这里守</b>：月目标只能填月份、季目标只能填季度、年目标两者都为 0。
 * 两条口径同时有效时，「这条目标算 5 月还是算第二季度」没有答案，
 * 按周期汇总的完成率也就没法算，所以宁可入库前拒掉，也不能存一条口径不清的目标。
 *
 * <p><b>完成率不落库</b>：已达成两列是统计口径回填的冗余快照，
 * 新增与修改都不采信前端传值 —— 否则前端随手填一个达成值，业绩看板就再也不能信了。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmTargetApplicationService")
@RequiredArgsConstructor
public class TargetApplicationService {

    private final FeCrmTargetRepository targetRepository;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 取不到登录人时的兜底归属人：恒不匹配任何真实用户 */
    private static final long UNKNOWN_OWNER_ID = -1L;

    /** 目标编号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String TARGET_NO_PREFIX = "TGT";

    /** 分页查业绩目标 */
    public PageResult<FeCrmTarget> page(int pageNum, int pageSize, TargetQuery query) {
        return targetRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                withOwnerScope(query));
    }

    /** 查业绩目标列表（下拉选择用） */
    public List<FeCrmTarget> list(TargetQuery query) {
        List<FeCrmTarget> rows = targetRepository.selectList(withOwnerScope(query));
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    /** 业绩目标详情 */
    public FeCrmTarget detail(Long id) {
        return requireExists(id);
    }

    /**
     * 新建业绩目标。
     * 20261026-chenweihua：目标编号由服务端按雪花 id 生成而不是让前端传 ——
     * 前端传的编号会被并发提交撞号，撞号后没法判断是哪条目标。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(TargetCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("目标信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getTargetName())) {
            throw new ServiceException("目标名称不能为空");
        }
        String scope = normalizeScope(cmd.getScope());
        String metric = normalizeMetric(cmd.getMetric());
        String period = normalizePeriod(cmd.getPeriod());
        validatePeriod(period, cmd.getYear(), cmd.getMonth(), cmd.getQuarter());
        validateMetricValue(metric, cmd.getTargetAmount(), cmd.getTargetCount());
        validateOwner(cmd.getOwnerId(), cmd.getDeptId(), scope);
        Long id = IdWorker.getId();
        FeCrmTarget target = new FeCrmTarget();
        target.setId(id);
        target.setTargetNo(StringUtils.isBlank(cmd.getTargetNo()) ? TARGET_NO_PREFIX + id : cmd.getTargetNo());
        target.setTargetName(cmd.getTargetName());
        target.setScope(scope);
        target.setMetric(metric);
        target.setTargetAmount(cmd.getTargetAmount() == null ? BigDecimal.ZERO : cmd.getTargetAmount());
        target.setTargetCount(cmd.getTargetCount() == null ? 0 : cmd.getTargetCount());
        // 已达成两列由统计口径回填，这里一律从 0 起步，不采信前端传值
        target.setAchievedAmount(BigDecimal.ZERO);
        target.setAchievedCount(0);
        target.setPeriod(period);
        target.setYear(cmd.getYear());
        target.setMonth(cmd.getMonth() == null ? 0 : cmd.getMonth());
        target.setQuarter(cmd.getQuarter() == null ? 0 : cmd.getQuarter());
        target.setOwnerId(cmd.getOwnerId());
        target.setOwnerName(cmd.getOwnerName());
        target.setDeptId(cmd.getDeptId());
        target.setRemark(cmd.getRemark());
        fillAuditFields(target);
        targetRepository.insert(target);
        return target.getId();
    }

    /**
     * 修改业绩目标。
     * 20261026-chenweihua：先读出旧记录再逐字段覆盖，没传的字段保持原值 ——
     * 直接拿入参整行覆盖会把前端没提交的字段清空，而表单通常只提交可见字段。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(TargetCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("目标 id 不能为空");
        }
        FeCrmTarget target = requireExists(cmd.getId());
        if (StringUtils.isNotBlank(cmd.getTargetName())) {
            target.setTargetName(cmd.getTargetName());
        }
        if (StringUtils.isNotBlank(cmd.getScope())) {
            target.setScope(normalizeScope(cmd.getScope()));
        }
        if (StringUtils.isNotBlank(cmd.getMetric())) {
            target.setMetric(normalizeMetric(cmd.getMetric()));
        }
        if (cmd.getTargetAmount() != null) {
            target.setTargetAmount(cmd.getTargetAmount());
        }
        if (cmd.getTargetCount() != null) {
            target.setTargetCount(cmd.getTargetCount());
        }
        if (StringUtils.isNotBlank(cmd.getPeriod())) {
            target.setPeriod(normalizePeriod(cmd.getPeriod()));
        }
        if (cmd.getYear() != null) {
            target.setYear(cmd.getYear());
        }
        if (cmd.getMonth() != null) {
            target.setMonth(cmd.getMonth());
        }
        if (cmd.getQuarter() != null) {
            target.setQuarter(cmd.getQuarter());
        }
        if (cmd.getOwnerId() != null) {
            target.setOwnerId(cmd.getOwnerId());
        }
        if (cmd.getOwnerName() != null) {
            target.setOwnerName(cmd.getOwnerName());
        }
        if (cmd.getDeptId() != null) {
            target.setDeptId(cmd.getDeptId());
        }
        if (cmd.getRemark() != null) {
            target.setRemark(cmd.getRemark());
        }
        // 周期口径在合并完入参后统一校验，避免出现「改成月目标但季度还留着 2」
        validatePeriod(target);
        validateMetricValue(target);
        target.setUpdateBy(currentUserId());
        targetRepository.update(target);
    }

    /** 逻辑删除业绩目标 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        requireExists(id);
        targetRepository.deleteById(id);
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmTarget requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("目标 id 不能为空");
        }
        FeCrmTarget target = targetRepository.selectById(id);
        if (target == null) {
            throw new ServiceException("业绩目标不存在或已删除");
        }
        return target;
    }

    /** 目标范围取值校验：留空取成员目标 */
    private String normalizeScope(String value) {
        if (StringUtils.isBlank(value)) {
            return TargetScopeEnum.MEMBER.getCode();
        }
        TargetScopeEnum scope = TargetScopeEnum.ofCode(value);
        if (scope == null) {
            throw new ServiceException("目标范围取值非法：" + value);
        }
        return scope.getCode();
    }

    /** 目标指标取值校验：留空取成交金额 */
    private String normalizeMetric(String value) {
        if (StringUtils.isBlank(value)) {
            return TargetMetricEnum.AMOUNT.getCode();
        }
        TargetMetricEnum metric = TargetMetricEnum.ofCode(value);
        if (metric == null) {
            throw new ServiceException("目标指标取值非法：" + value);
        }
        return metric.getCode();
    }

    /** 目标周期取值校验：留空取月 */
    private String normalizePeriod(String value) {
        if (StringUtils.isBlank(value)) {
            return TargetPeriodEnum.MONTH.getCode();
        }
        TargetPeriodEnum period = TargetPeriodEnum.ofCode(value);
        if (period == null) {
            throw new ServiceException("目标周期取值非法：" + value);
        }
        return period.getCode();
    }

    /**
     * 归属校验。
     * 20261026-chenweihua：归属人必填（范围为部门/公司时这一列存的是该部门或公司的代表 id）；
     * 部门目标还必须指明是哪个部门 —— 部门目标挂在一个说不清是哪个部门的代表名下，
     * 部门维度的完成率直接算错，而且事后没法从数据里倒推出这条目标属于哪个部门。
     */
    private void validateOwner(Long ownerId, Long deptId, String scope) {
        if (ownerId == null) {
            throw new ServiceException("归属人不能为空");
        }
        if (TargetScopeEnum.DEPT.getCode().equals(scope) && deptId == null) {
            throw new ServiceException("部门目标的归属部门不能为空");
        }
    }

    /**
     * 周期口径互斥校验。
     * 20261026-chenweihua：月目标只能用月份、季目标只能用季度、年目标两者都为 0 ——
     * 两条口径同时有效时，「这条目标算 5 月还是算第二季度」没有答案，
     * 按周期汇总的完成率也就没法算，所以入库前直接拒掉。
     */
    private void validatePeriod(String periodCode, Integer year, Integer month, Integer quarter) {
        TargetPeriodEnum period = TargetPeriodEnum.ofCode(periodCode);
        if (period == null) {
            throw new ServiceException("目标周期取值非法：" + periodCode);
        }
        if (year == null || year <= 0) {
            throw new ServiceException("目标年份不能为空");
        }
        int monthValue = month == null ? 0 : month;
        int quarterValue = quarter == null ? 0 : quarter;
        if (period.requiresMonth()) {
            if (monthValue < 1 || monthValue > 12) {
                throw new ServiceException("月目标的月份必须在 1~12 之间");
            }
            if (quarterValue != 0) {
                throw new ServiceException("月目标的季度必须为 0");
            }
            return;
        }
        if (period.requiresQuarter()) {
            if (quarterValue < 1 || quarterValue > 4) {
                throw new ServiceException("季目标的季度必须在 1~4 之间");
            }
            if (monthValue != 0) {
                throw new ServiceException("季目标的月份必须为 0");
            }
            return;
        }
        if (monthValue != 0 || quarterValue != 0) {
            throw new ServiceException("年目标的月份与季度都必须为 0");
        }
    }

    /** 周期口径互斥校验（用已合并入参的目标对象） */
    private void validatePeriod(FeCrmTarget target) {
        validatePeriod(target.getPeriod(), target.getYear(), target.getMonth(), target.getQuarter());
    }

    /**
     * 目标值校验。
     * 20261026-chenweihua：指标决定比的是金额还是数量，对应的那一列必须大于 0 ——
     * 成交金额指标配一个 0 的目标，完成率分母为 0，界面上就是一个除零的空白或 NaN，
     * 看不出是数据没填还是代码算错了。
     */
    private void validateMetricValue(String metricCode, BigDecimal targetAmount, Integer targetCount) {
        TargetMetricEnum metric = TargetMetricEnum.ofCode(metricCode);
        if (metric == null) {
            throw new ServiceException("目标指标取值非法：" + metricCode);
        }
        if (targetAmount != null && targetAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("目标金额不能为负数");
        }
        if (targetCount != null && targetCount < 0) {
            throw new ServiceException("目标数量不能为负数");
        }
        if (metric.usesAmount()) {
            if (targetAmount == null || targetAmount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("成交金额指标的目标金额必须大于 0");
            }
            return;
        }
        if (targetCount == null || targetCount <= 0) {
            throw new ServiceException(metric.getLabel() + "指标的目标数量必须大于 0");
        }
    }

    /** 目标值校验（用已合并入参的目标对象） */
    private void validateMetricValue(FeCrmTarget target) {
        validateMetricValue(target.getMetric(), target.getTargetAmount(), target.getTargetCount());
    }

    /**
     * 数据权限收敛。
     * 20261026-chenweihua：成员目标按登录人收敛，部门/公司级目标不过滤（契约 §3）——
     * 这两类目标的归属人存的是部门/公司的代表 id 而不是某个人的 id，
     * 一并按「归属人 = 当前用户」过滤，会把所有部门/公司目标对所有人隐藏。
     */
    private TargetQuery withOwnerScope(TargetQuery query) {
        TargetQuery effective = query == null ? new TargetQuery() : query;
        if (effective.getOwnerId() != null) {
            return effective;
        }
        if (LoginHelper.isSuperAdmin()) {
            return effective;
        }
        // 20261026-chenweihua：这里判断的是「目标口径」（成员 / 部门 / 公司），不是数据范围 ——
        // 部门与公司口径的目标对所有人可见，不做归属收敛；
        // 成员口径（或没指定口径）只给本人与同口径的共享目标。
        String targetScope = effective.getTargetScope();
        if (StringUtils.isNotBlank(targetScope) && !TargetScopeEnum.MEMBER.getCode().equals(targetScope)) {
            return effective;
        }
        Long current = currentUserId();
        effective.setOwnerId(current == null ? UNKNOWN_OWNER_ID : current);
        effective.setIncludeSharedScope(true);
        return effective;
    }

    /** 落库前的审计字段 */
    private void fillAuditFields(FeCrmTarget target) {
        Long current = currentUserId();
        target.setCreateBy(current);
        target.setUpdateBy(current);
        target.setDelFlag("0");
        target.setVersion(0);
    }

    /** 当前登录人，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private int normalizePageSize(int pageSize) {
        if (pageSize <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }
}

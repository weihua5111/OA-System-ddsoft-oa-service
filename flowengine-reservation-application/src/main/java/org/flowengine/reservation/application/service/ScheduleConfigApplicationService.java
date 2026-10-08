package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.entity.FeRsvDispatchRule;
import org.flowengine.reservation.domain.entity.FeRsvResourceLeave;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.entity.FeRsvSlotException;
import org.flowengine.reservation.domain.entity.FeRsvSlotRule;
import org.flowengine.reservation.domain.repository.FeRsvDispatchRuleRepository;
import org.flowengine.reservation.domain.repository.FeRsvResourceLeaveRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceRepository;
import org.flowengine.reservation.domain.repository.FeRsvSlotExceptionRepository;
import org.flowengine.reservation.domain.repository.FeRsvSlotRuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 调度配置应用服务（派单规则 / 时段规则 / 时段例外 / 资源请假）。
 * 20261007-chenweihua：把这四张表放一处，因为它们共同回答一个问题——
 * 「某个资源在某段时间能不能被约」，排期时需要同时看这四者，
 * 拆成四个服务会让排期逻辑自己去拼四个依赖。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduleConfigApplicationService {

    private final FeRsvDispatchRuleRepository dispatchRuleRepository;
    private final FeRsvSlotRuleRepository slotRuleRepository;
    private final FeRsvSlotExceptionRepository slotExceptionRepository;
    private final FeRsvResourceLeaveRepository leaveRepository;
    private final FeRsvServiceRepository serviceRepository;

    private static final String NOT_DELETED = "0";
    /** 请假审批状态：已通过。只有已通过的才真正占用资源时间 */
    private static final String LEAVE_APPROVED = "approved";
    private static final String LEAVE_PENDING = "pending";

    // ===== 派单规则 =====

    /**
     * 查某服务已启用的派单规则，按配置顺序返回。
     *
     * @param serviceId 服务主键
     * @return 规则列表
     */
    public List<FeRsvDispatchRule> listDispatchRules(Long serviceId) {
        return dispatchRuleRepository.listEnabledByServiceId(serviceId);
    }

    /**
     * 查某服务全部派单规则（含未启用），供后台管理页展示。
     *
     * @param serviceId 服务主键
     * @return 规则列表
     */
    public List<FeRsvDispatchRule> listAllDispatchRules(Long serviceId) {
        return dispatchRuleRepository.listByServiceId(serviceId);
    }

    /**
     * 保存派单规则。
     *
     * @param rule 规则实体
     * @return 规则主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveDispatchRule(FeRsvDispatchRule rule) {
        requireService(rule.getServiceId());
        if (StringUtils.isBlank(rule.getName())) {
            throw new IllegalArgumentException("规则名称不能为空");
        }
        // 指定资源式派单必须给出资源 ID：strategy=fixed 却没有固定资源，
        // 派单时无处可派，会退化成"派不出去"且不报错
        if ("fixed".equals(rule.getStrategy()) && rule.getFixedResourceId() == null) {
            throw new IllegalArgumentException("指定资源派单必须选择资源");
        }
        rule.setCreateTime(LocalDateTime.now());
        rule.setUpdateTime(LocalDateTime.now());
        if (rule.getDelFlag() == null) {
            rule.setDelFlag(NOT_DELETED);
        }
        dispatchRuleRepository.insert(rule);
        return rule.getId();
    }

    /**
     * 删除派单规则。
     *
     * @param id 规则主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteDispatchRule(Long id) {
        if (dispatchRuleRepository.selectById(id) == null) {
            throw new IllegalArgumentException("派单规则不存在或已删除");
        }
        dispatchRuleRepository.deleteById(id);
    }

    // ===== 时段规则 =====

    /**
     * 查某服务全部时段规则，供后台管理页展示。
     *
     * @param serviceId 服务主键
     * @return 规则列表
     */
    public List<FeRsvSlotRule> listSlotRules(Long serviceId) {
        return slotRuleRepository.listByServiceId(serviceId);
    }

    /**
     * 查某服务某天生效的时段规则，供时段生成任务使用。
     *
     * @param serviceId  服务主键
     * @param resourceId 资源主键，可空
     * @param date       目标日期
     * @return 规则列表
     */
    public List<FeRsvSlotRule> listEffectiveSlotRules(Long serviceId, Long resourceId, LocalDate date) {
        return slotRuleRepository.listEffectiveOnDate(serviceId, resourceId, date);
    }

    /**
     * 保存时段规则。
     *
     * @param rule 规则实体
     * @return 规则主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveSlotRule(FeRsvSlotRule rule) {
        requireService(rule.getServiceId());
        validateSlotRule(rule);
        rule.setCreateTime(LocalDateTime.now());
        rule.setUpdateTime(LocalDateTime.now());
        if (rule.getDelFlag() == null) {
            rule.setDelFlag(NOT_DELETED);
        }
        if (rule.getStatus() == null) {
            rule.setStatus("0");
        }
        slotRuleRepository.insert(rule);
        return rule.getId();
    }

    /**
     * 删除时段规则。
     *
     * @param id 规则主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteSlotRule(Long id) {
        if (slotRuleRepository.selectById(id) == null) {
            throw new IllegalArgumentException("时段规则不存在或已删除");
        }
        slotRuleRepository.deleteById(id);
    }

    /**
     * 校验时段规则的时间参数。
     * 这几项配错后不会报错，只会生成出零个或海量时段，靠人力去库存表里看才发现，
     * 因此在写入入口就挡住。
     */
    private void validateSlotRule(FeRsvSlotRule rule) {
        if (StringUtils.isBlank(rule.getRuleName())) {
            throw new IllegalArgumentException("规则名称不能为空");
        }
        if (rule.getDateFrom() != null && rule.getDateTo() != null
                && rule.getDateFrom().isAfter(rule.getDateTo())) {
            throw new IllegalArgumentException("生效起始日期不能晚于截止日期");
        }
        if (rule.getTimeFrom() != null && rule.getTimeTo() != null
                && !rule.getTimeFrom().isBefore(rule.getTimeTo())) {
            throw new IllegalArgumentException("每日起始时间必须早于截止时间");
        }
        if (rule.getSlotMinutes() != null && rule.getSlotMinutes() <= 0) {
            throw new IllegalArgumentException("时段长度必须大于 0 分钟");
        }
        if (rule.getIntervalMin() != null && rule.getIntervalMin() <= 0) {
            throw new IllegalArgumentException("时段间隔必须大于 0 分钟");
        }
        if (rule.getCapacity() != null && rule.getCapacity() < 0) {
            throw new IllegalArgumentException("每档名额不能为负");
        }
    }

    // ===== 时段例外 =====

    /**
     * 查某服务某天的例外，时段生成与可约查询都要用。
     *
     * @param serviceId  服务主键
     * @param resourceId 资源主键，可空
     * @param date       目标日期
     * @return 例外列表
     */
    public List<FeRsvSlotException> listExceptions(Long serviceId, Long resourceId, LocalDate date) {
        return slotExceptionRepository.listByDate(serviceId, resourceId, date);
    }

    /**
     * 保存时段例外。
     *
     * @param exception 例外实体
     * @return 例外主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveException(FeRsvSlotException exception) {
        requireService(exception.getServiceId());
        if (exception.getExceptionDate() == null) {
            throw new IllegalArgumentException("例外日期不能为空");
        }
        if (StringUtils.isBlank(exception.getExceptionType())) {
            throw new IllegalArgumentException("例外类型不能为空");
        }
        // partial 必须给出时间段，否则无法界定关闭范围；
        // close 是整日关闭、capacity 是调整名额，两者都不需要时间段
        if ("partial".equals(exception.getExceptionType())) {
            if (exception.getTimeFrom() == null || exception.getTimeTo() == null) {
                throw new IllegalArgumentException("部分关闭必须指定起止时间");
            }
            if (!exception.getTimeFrom().isBefore(exception.getTimeTo())) {
                throw new IllegalArgumentException("例外起始时间必须早于截止时间");
            }
        }
        if ("capacity".equals(exception.getExceptionType()) && exception.getCapacity() == null) {
            throw new IllegalArgumentException("调整名额必须指定名额数");
        }
        exception.setCreateTime(LocalDateTime.now());
        exception.setUpdateTime(LocalDateTime.now());
        if (exception.getDelFlag() == null) {
            exception.setDelFlag(NOT_DELETED);
        }
        slotExceptionRepository.insert(exception);
        return exception.getId();
    }

    /**
     * 删除时段例外。
     *
     * @param id 例外主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteException(Long id) {
        if (slotExceptionRepository.selectById(id) == null) {
            throw new IllegalArgumentException("例外不存在或已删除");
        }
        slotExceptionRepository.deleteById(id);
    }

    // ===== 资源请假 =====

    /**
     * 提交请假申请，初始状态待审批。
     *
     * @param leave 请假实体
     * @return 请假主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long applyLeave(FeRsvResourceLeave leave) {
        if (leave.getResourceId() == null) {
            throw new IllegalArgumentException("请假资源不能为空");
        }
        if (StringUtils.isBlank(leave.getLeaveType())) {
            throw new IllegalArgumentException("请假类型不能为空");
        }
        if (leave.getStartTime() == null || leave.getEndTime() == null) {
            throw new IllegalArgumentException("请假起止时间不能为空");
        }
        if (!leave.getStartTime().isBefore(leave.getEndTime())) {
            throw new IllegalArgumentException("请假开始时间必须早于结束时间");
        }
        leave.setStatus(LEAVE_PENDING);
        leave.setCreateTime(LocalDateTime.now());
        leave.setUpdateTime(LocalDateTime.now());
        if (leave.getDelFlag() == null) {
            leave.setDelFlag(NOT_DELETED);
        }
        leaveRepository.insert(leave);
        return leave.getId();
    }

    /**
     * 审批请假。
     *
     * @param id       请假主键
     * @param approved true=通过，false=驳回
     * @param approveBy 审批人主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void approveLeave(Long id, boolean approved, Long approveBy) {
        FeRsvResourceLeave leave = leaveRepository.selectById(id);
        if (leave == null) {
            throw new IllegalArgumentException("请假记录不存在或已删除");
        }
        if (!LEAVE_PENDING.equals(leave.getStatus())) {
            // 已审批过的记录再次审批会覆盖首次审批人与时间，审计链断掉，
            // 必须拒绝而不是静默改写
            throw new IllegalStateException("该请假已审批，当前状态：" + leave.getStatus());
        }
        FeRsvResourceLeave update = new FeRsvResourceLeave();
        update.setId(id);
        update.setStatus(approved ? LEAVE_APPROVED : "rejected");
        update.setApproveBy(approveBy);
        update.setApproveTime(LocalDateTime.now());
        update.setUpdateTime(LocalDateTime.now());
        leaveRepository.update(update);
        log.info("20261007-chenweihua：请假审批 id={} approved={} by={}", id, approved, approveBy);
    }

    /**
     * 分页查请假记录。
     *
     * @param pageNum    页码，从 1 开始
     * @param pageSize   每页条数
     * @param resourceId 资源主键，可空
     * @param status     审批状态，可空
     * @return 分页结果
     */
    public PageResultVO<FeRsvResourceLeave> pageLeave(Integer pageNum, Integer pageSize,
                                                    Long resourceId, String status) {
        // 夹紧后再传：传超大值会一次性把整表拉进内存
        int page = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvResourceLeave> result = leaveRepository.selectPage(new Page<>(page, size),
                resourceId, status);
        return PageResultVO.of(result.getRecords(), result.getTotal(), page, size);
    }

    /**
     * 校验服务存在。
     * 不静默放过：把配置挂到不存在或已删的服务上，用户侧表现为"配置了却不生效"，
     * 排查成本远高于创建时直接报错。
     */
    private FeRsvService requireService(Long serviceId) {
        if (serviceId == null) {
            throw new IllegalArgumentException("服务主键不能为空");
        }
        FeRsvService service = serviceRepository.selectById(serviceId);
        if (service == null) {
            throw new IllegalArgumentException("服务不存在或已删除");
        }
        return service;
    }

    // ===== 后台管理分页 =====

    /**
     * 分页查派单规则，供后台管理页。
     * 复用 listByServiceId 之外的列表场景：管理页要翻页、要模糊搜，而运行域只按服务列全量。
     */
    public PageResultVO<FeRsvDispatchRule> pageDispatchRule(Integer pageNum, Integer pageSize, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvDispatchRule> result = dispatchRuleRepository.selectPage(new Page<>(num, size), keyword);
        return PageResultVO.of(result.getRecords(), result.getTotal(), num, size);
    }

    /** 分页查时段规则，供后台管理页 */
    public PageResultVO<FeRsvSlotRule> pageSlotRule(Integer pageNum, Integer pageSize, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvSlotRule> result = slotRuleRepository.selectPage(new Page<>(num, size), keyword);
        return PageResultVO.of(result.getRecords(), result.getTotal(), num, size);
    }

    /** 分页查时段例外，供后台管理页 */
    public PageResultVO<FeRsvSlotException> pageSlotException(Integer pageNum, Integer pageSize, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvSlotException> result = slotExceptionRepository.selectPage(new Page<>(num, size), keyword);
        return PageResultVO.of(result.getRecords(), result.getTotal(), num, size);
    }
}

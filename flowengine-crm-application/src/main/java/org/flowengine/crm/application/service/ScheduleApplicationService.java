package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.ScheduleCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmSchedule;
import org.flowengine.crm.domain.enums.ScheduleStatusEnum;
import org.flowengine.crm.domain.query.ScheduleQuery;
import org.flowengine.crm.domain.repository.FeCrmScheduleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * CRM 日程应用服务。
 * 20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 §1.1：出现任何 *Mapper 字段即违规）。
 *
 * <p><b>数据权限</b>：日程是 owner 类资源，列表默认收敛到当前登录人。
 * 显式传 ownerId（看某人）或 deptId（看部门）时以传入值为准，
 * 否则主管在日程列表里只能看到自己的日程，无法协调下属日程。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmScheduleApplicationService")
@RequiredArgsConstructor
public class ScheduleApplicationService {

    private final FeCrmScheduleRepository scheduleRepository;

    /** 分页上限：防止前端传 pageSize=100000 把整表拖出来 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 默认每页条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** /list 接口的返回条数上限 */
    private static final int MAX_LIST_SIZE = 200;

    /**
     * 日程分页。
     * 20261026-chenweihua：pageSize 强制收敛到 200 —— 不设上限的话
     * 一次误操作就能把几十万行日程全查出来拖垮数据库。
     */
    public PageResult<FeCrmSchedule> page(int pageNum, int pageSize, ScheduleQuery query) {
        int safePageNum = Math.max(pageNum, 1);
        int safePageSize = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        return scheduleRepository.selectPage(safePageNum, safePageSize, applyOwnerScope(query));
    }

    /** 日程列表（下拉选择用），条数上限 200 */
    public List<FeCrmSchedule> list(ScheduleQuery query) {
        List<FeCrmSchedule> list = scheduleRepository.selectList(applyOwnerScope(query));
        return list.size() > MAX_LIST_SIZE ? list.subList(0, MAX_LIST_SIZE) : list;
    }

    /** 日程详情，不存在抛业务异常 */
    public FeCrmSchedule detail(Long id) {
        return requireExists(id);
    }

    /** 新建日程 */
    @Transactional(rollbackFor = Exception.class)
    public Long create(ScheduleCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("日程信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getTitle())) {
            throw new ServiceException("日程标题不能为空");
        }
        if (cmd.getStartTime() == null) {
            throw new ServiceException("日程开始时间不能为空");
        }
        if (cmd.getEndTime() != null && cmd.getEndTime().isBefore(cmd.getStartTime())) {
            throw new ServiceException("日程结束时间不能早于开始时间");
        }
        FeCrmSchedule entity = new FeCrmSchedule();
        entity.setTitle(cmd.getTitle());
        entity.setScheduleType(cmd.getScheduleType());
        entity.setStartTime(cmd.getStartTime());
        entity.setEndTime(cmd.getEndTime());
        entity.setStatus(ScheduleStatusEnum.NOT_STARTED.getCode());
        entity.setLocation(cmd.getLocation());
        entity.setContent(cmd.getContent());
        entity.setRemindType(cmd.getRemindType());
        entity.setCreatorId(cmd.getCreatorId() != null ? cmd.getCreatorId() : currentUserId());
        entity.setCreatorName(cmd.getCreatorName());
        entity.setOwnerId(cmd.getOwnerId());
        entity.setOwnerName(cmd.getOwnerName());
        entity.setDeptId(cmd.getDeptId());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag("0");
        return scheduleRepository.insert(entity);
    }

    /**
     * 修改日程。
     * 20261026-chenweihua：状态变更在这里也走状态机判定 ——
     * 否则前端直接改 status 就能把已取消的日程改回未开始。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(ScheduleCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("日程 id 不能为空");
        }
        FeCrmSchedule exist = requireExists(cmd.getId());
        if (StringUtils.isNotBlank(cmd.getStatus()) && !cmd.getStatus().equals(exist.getStatus())) {
            assertTransition(exist, cmd.getStatus());
        }
        exist.setTitle(StringUtils.isBlank(cmd.getTitle()) ? exist.getTitle() : cmd.getTitle());
        exist.setScheduleType(cmd.getScheduleType());
        exist.setStartTime(cmd.getStartTime() != null ? cmd.getStartTime() : exist.getStartTime());
        exist.setEndTime(cmd.getEndTime());
        exist.setLocation(cmd.getLocation());
        exist.setContent(cmd.getContent());
        exist.setRemindType(cmd.getRemindType());
        exist.setOwnerId(cmd.getOwnerId());
        exist.setOwnerName(cmd.getOwnerName());
        exist.setDeptId(cmd.getDeptId());
        exist.setRemark(cmd.getRemark());
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            exist.setStatus(cmd.getStatus());
        }
        scheduleRepository.update(exist);
    }

    /**
     * 逻辑删除日程。
     * 20261026-chenweihua：未开始 / 执行中 / 已超时的日程不可删除 ——
     * 这三种状态都还挂在参与人的日历上，没开完的日程直接删掉，
     * 参会人不会收到任何通知，日历上凭空少了一场会。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmSchedule exist = requireExists(id);
        ScheduleStatusEnum current = resolveStatus(exist.getStatus());
        if (current == ScheduleStatusEnum.NOT_STARTED
                || current == ScheduleStatusEnum.DOING
                || current == ScheduleStatusEnum.TIMEOUT) {
            throw new ServiceException("日程当前状态为「" + current.getLabel() + "」，不允许删除");
        }
        scheduleRepository.deleteById(exist.getId());
    }

    /**
     * 取消日程：status=cancelled。
     * 20261026-chenweihua：已结束的日程不能再取消 ——
     * 日程已经开完了还标成「已取消」，日历上会误导参会人。
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        FeCrmSchedule exist = requireExists(id);
        ScheduleStatusEnum current = resolveStatus(exist.getStatus());
        if (!current.canTransitionTo(ScheduleStatusEnum.CANCELLED)) {
            throw new ServiceException("日程当前状态为「" + current.getLabel() + "」，不允许取消");
        }
        exist.setStatus(ScheduleStatusEnum.CANCELLED.getCode());
        scheduleRepository.update(exist);
    }

    /** 状态流转合法性判定 */
    private void assertTransition(FeCrmSchedule exist, String targetStatus) {
        ScheduleStatusEnum current = resolveStatus(exist.getStatus());
        ScheduleStatusEnum target = ScheduleStatusEnum.ofCode(targetStatus);
        if (target == null) {
            throw new ServiceException("日程状态「" + targetStatus + "」不合法");
        }
        if (!current.canTransitionTo(target)) {
            throw new ServiceException("日程状态不允许从「" + current.getLabel() + "」变更为「" + target.getLabel() + "」");
        }
    }

    /** 解析日程状态，脏数据直接报错而不是静默当成未开始 */
    private ScheduleStatusEnum resolveStatus(String status) {
        ScheduleStatusEnum current = ScheduleStatusEnum.ofCode(status);
        if (current == null) {
            throw new ServiceException("日程状态「" + status + "」不合法");
        }
        return current;
    }

        /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径统一交给 {@link CrmDataScopeResolver} 解析 ——
     * 各域各写一遍必然分叉（客户域收敛了、订单域没收敛），
     * 分叉在界面上表现为「某些页面看得到别人的数据、某些看不到」，极难定位。
     */
    private ScheduleQuery applyOwnerScope(ScheduleQuery query) {
        ScheduleQuery effective = query == null ? new ScheduleQuery() : query;
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getOwnerId,
                effective::setOwnerId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true);
        return effective;
    }

    private FeCrmSchedule requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("日程 id 不能为空");
        }
        FeCrmSchedule exist = scheduleRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("日程不存在或已删除");
        }
        // 20261106-chenweihua（审计 C-2）：日程列表已按 owner_id 收敛，按 id 的读改删必须同口径，
        // 否则缝只是从「看得见改得动」挪到「看不见但照样改得动」。
        // 创建人是第二个归属位：我建了别人负责的日程，改和取消都得归我，
        // 否则「建完就再也管不着」。
        CrmScopeGuard.assertScope(exist, "日程",
                FeCrmSchedule::getId, FeCrmSchedule::getOwnerId, FeCrmSchedule::getCreatorId,
                FeCrmSchedule::getDeptId, null, null);
        return exist;
    }

    /** 当前登录人；定时任务 / 免登链路取不到时返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}

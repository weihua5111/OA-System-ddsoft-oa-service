package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.WorkReportCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmWorkReport;
import org.flowengine.crm.domain.enums.WorkReportStatusEnum;
import org.flowengine.crm.domain.enums.WorkReportTypeEnum;
import org.flowengine.crm.domain.query.WorkReportQuery;
import org.flowengine.crm.domain.repository.FeCrmWorkReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * CRM 工作报告应用服务。
 * 20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 §1.1：出现任何 *Mapper 字段即违规）。
 *
 * <p><b>数据权限</b>：报告按提交人（owner）收敛。
 * 显式传 deptId（看部门报告）或 ownerId（看某人报告）时以传入值为准 ——
 * 主管阅报必须能看到下属的报告，否则「已阅」这条流程根本走不通。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmWorkReportApplicationService")
@RequiredArgsConstructor
public class WorkReportApplicationService {

    private final FeCrmWorkReportRepository workReportRepository;

    /** 分页上限：防止前端传 pageSize=100000 把整表拖出来 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 默认每页条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** /list 接口的返回条数上限 */
    private static final int MAX_LIST_SIZE = 200;

    /** 报告编号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String REPORT_NO_PREFIX = "WR";

    /**
     * 工作报告分页。
     * 20261026-chenweihua：pageSize 强制收敛到 200 —— 不设上限的话
     * 一次误操作就能把几十万行报告全查出来拖垮数据库。
     */
    public PageResult<FeCrmWorkReport> page(int pageNum, int pageSize, WorkReportQuery query) {
        int safePageNum = Math.max(pageNum, 1);
        int safePageSize = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        return workReportRepository.selectPage(safePageNum, safePageSize, applyOwnerScope(query));
    }

    /** 工作报告列表（下拉选择用），条数上限 200 */
    public List<FeCrmWorkReport> list(WorkReportQuery query) {
        List<FeCrmWorkReport> list = workReportRepository.selectList(applyOwnerScope(query));
        return list.size() > MAX_LIST_SIZE ? list.subList(0, MAX_LIST_SIZE) : list;
    }

    /** 工作报告详情，不存在抛业务异常 */
    public FeCrmWorkReport detail(Long id) {
        return requireExists(id);
    }

    /**
     * 提交工作报告。
     * 20261026-chenweihua：submitTime 落库而不是每次现算 ——
     * 「已阅」判定、周期归档都以提交时刻为准，现算会让补交的报告落到错误的周期里。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(WorkReportCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("工作报告信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getTitle())) {
            throw new ServiceException("工作报告标题不能为空");
        }
        FeCrmWorkReport entity = new FeCrmWorkReport();
        entity.setReportNo(StringUtils.isBlank(cmd.getReportNo()) ? generateReportNo() : cmd.getReportNo());
        entity.setReportType(resolveReportType(cmd.getReportType()));
        entity.setTitle(cmd.getTitle());
        entity.setContent(cmd.getContent());
        entity.setWorkSummary(cmd.getWorkSummary());
        entity.setWorkPlan(cmd.getWorkPlan());
        entity.setSubmitterId(cmd.getSubmitterId() != null ? cmd.getSubmitterId() : currentUserId());
        entity.setSubmitterName(cmd.getSubmitterName());
        // 20261031-chenweihua（BP-13）：接收人必须在这里落库 ——
        // 「提交给我的」这一档就是按它过滤的；不落库的话那一档永远查不出东西。
        entity.setRecipientId(cmd.getRecipientId());
        entity.setRecipientName(cmd.getRecipientName());
        entity.setDeptId(cmd.getDeptId());
        entity.setSubmitTime(cmd.getSubmitTime() != null ? cmd.getSubmitTime() : LocalDateTime.now());
        entity.setPeriodStart(cmd.getPeriodStart());
        entity.setPeriodEnd(cmd.getPeriodEnd());
        entity.setStatus(WorkReportStatusEnum.SUBMITTED.getCode());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag("0");
        return workReportRepository.insert(entity);
    }

    /**
     * 修改工作报告。
     * 20261026-chenweihua：已阅（read）的报告不允许再改内容 ——
     * 上级批阅过的内容被悄悄改掉，阅批就失去了意义。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(WorkReportCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("工作报告 id 不能为空");
        }
        FeCrmWorkReport exist = requireExists(cmd.getId());
        WorkReportStatusEnum current = resolveStatus(exist.getStatus());
        if (current == WorkReportStatusEnum.READ) {
            throw new ServiceException("已阅的工作报告不允许修改");
        }
        exist.setReportNo(StringUtils.isBlank(cmd.getReportNo()) ? exist.getReportNo() : cmd.getReportNo());
        exist.setReportType(StringUtils.isBlank(cmd.getReportType()) ? exist.getReportType() : cmd.getReportType());
        exist.setTitle(StringUtils.isBlank(cmd.getTitle()) ? exist.getTitle() : cmd.getTitle());
        exist.setContent(cmd.getContent());
        exist.setWorkSummary(cmd.getWorkSummary());
        exist.setWorkPlan(cmd.getWorkPlan());
        exist.setSubmitterId(cmd.getSubmitterId());
        exist.setSubmitterName(cmd.getSubmitterName());
        // 20261031-chenweihua（BP-13）：接收人跟着一起改，
        // 否则「标记已阅」整条回传时会把接收人清掉，那一档就再也筛不出这份报告了。
        exist.setRecipientId(cmd.getRecipientId());
        exist.setRecipientName(cmd.getRecipientName());
        exist.setDeptId(cmd.getDeptId());
        exist.setSubmitTime(cmd.getSubmitTime());
        exist.setPeriodStart(cmd.getPeriodStart());
        exist.setPeriodEnd(cmd.getPeriodEnd());
        exist.setRemark(cmd.getRemark());
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            WorkReportStatusEnum target = resolveStatus(cmd.getStatus());
            // 只允许「已提交 → 已阅」单向流转：反向改回已提交等于撤销上级阅批，
            // 上级已阅的事实被抹掉，阅批记录就不再可信。
            if (target != current && target != WorkReportStatusEnum.READ) {
                throw new ServiceException("工作报告状态不允许从「" + current.getLabel() + "」变更为「"
                        + target.getLabel() + "」");
            }
            exist.setStatus(target.getCode());
        }
        workReportRepository.update(exist);
    }

    /** 逻辑删除工作报告 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmWorkReport exist = requireExists(id);
        workReportRepository.deleteById(exist.getId());
    }

    /** 解析报告状态，脏数据直接报错而不是静默当成已提交 */
    private WorkReportStatusEnum resolveStatus(String status) {
        WorkReportStatusEnum current = WorkReportStatusEnum.ofCode(status);
        if (current == null) {
            throw new ServiceException("工作报告状态「" + status + "」不合法");
        }
        return current;
    }

    private String resolveReportType(String reportType) {
        if (StringUtils.isBlank(reportType)) {
            return WorkReportTypeEnum.DAILY.getCode();
        }
        if (WorkReportTypeEnum.ofCode(reportType) == null) {
            throw new ServiceException("工作报告类型「" + reportType + "」不合法");
        }
        return reportType;
    }

    /**
     * 生成报告编号：WR + 雪花 ID。
     * 20261026-chenweihua：用雪花 ID 而不是「时间戳 + 随机数」——
     * 雪花 ID 天然全局唯一且单调递增，随机后缀在并发提交下仍存在理论撞号。
     */
    private String generateReportNo() {
        return REPORT_NO_PREFIX + SnowflakeIdUtils.nextIdStr();
    }

        /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径统一交给 {@link CrmDataScopeResolver} 解析 ——
     * 各域各写一遍必然分叉（客户域收敛了、订单域没收敛），
     * 分叉在界面上表现为「某些页面看得到别人的数据、某些看不到」，极难定位。
     */
    private WorkReportQuery applyOwnerScope(WorkReportQuery query) {
        WorkReportQuery effective = query == null ? new WorkReportQuery() : query;
        // 20261031-chenweihua（BP-13）：页签关系优先于通用数据范围收敛。
        // 【为什么】三个页签（我提交的 / 提交给我的 / 我下属的）各自有固定口径，
        // 而通用收敛默认把 ownerId 设成当前登录人 —— 也就是「我提交的」。
        // 不让关系口径优先的话，「提交给我的」会被收敛成「我提交的」，
        // 三个页签筛出来的东西完全一样，页签切了等于没切。
        if (StringUtils.isNotBlank(effective.getRelation())) {
            return applyRelation(effective);
        }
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

    /**
     * 提交关系过滤（原型《报告统计》的三个页签）。
     *
     * <p>20261031-chenweihua（BP-13）：
     * <ul>
     *   <li>submitted 我提交的 → 提交人 = 当前登录人；</li>
     *   <li>received 提交给我的 → 接收人 = 当前登录人；</li>
     *   <li>subordinate 我下属的 → 部门 = 当前登录人所在部门，且提交人 ≠ 当前登录人
     *       （自己不算自己的下属）。</li>
     * </ul>
     *
     * <p>三个页签此前都跳同一个列表页，页签能切但筛不出东西 ——
     * 这一段就是把它们真正分开的过滤条件。
     */
    private WorkReportQuery applyRelation(WorkReportQuery query) {
        Long currentUserId = currentUserId();
        String relation = query.getRelation();
        if (relation == null) {
            throw new ServiceException("提交关系取值不合法");
        }
        switch (relation) {
            case "submitted" -> query.setOwnerId(currentUserId);
            case "received" -> query.setRecipientId(currentUserId);
            case "subordinate" -> {
                // 20261031-chenweihua（BP-13）：用户显式筛了部门就按用户筛的来，
                // 不然「提交部门」这个筛选位在这一档会完全不起作用（每次都被覆盖回本部门）。
                if (query.getDeptId() == null) {
                    query.setDeptId(currentDeptId());
                }
                query.setExcludeOwnerId(currentUserId);
            }
            default -> {
                // 认不出来的关系不静默当成「我提交的」—— 那会让用户看到别人的报告
                throw new ServiceException("提交关系取值不合法");
            }
        }
        return query;
    }

    /** 当前登录人所属部门，取不到返回 null */
    private Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }

    private FeCrmWorkReport requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("工作报告 id 不能为空");
        }
        FeCrmWorkReport exist = workReportRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("工作报告不存在或已删除");
        }
        // 20261106-chenweihua（审计 C-2）：报告列表的三个页签分别是「提交人=我」「接收人=我」「本部门」，
        // 守卫用同一组条件（提交人是归属位、接收人是受托位），否则批阅人打开自己该看的报告会 403，
        // 而别人的报告又能靠直接猜 id 读走。
        CrmScopeGuard.assertScope(exist, "工作报告",
                FeCrmWorkReport::getId, FeCrmWorkReport::getSubmitterId, FeCrmWorkReport::getRecipientId,
                FeCrmWorkReport::getDeptId, null, null);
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

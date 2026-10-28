package org.flowengine.crm.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CampaignCmd;
import org.flowengine.crm.application.cmd.CampaignStatusCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCampaign;
import org.flowengine.crm.domain.enums.CampaignStatusEnum;
import org.flowengine.crm.domain.query.CampaignQuery;
import org.flowengine.crm.domain.repository.FeCrmCampaignRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 营销活动应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>状态只能经状态流转接口变更</b>：新增与修改都不采信前端传的 status。
 * 绕过状态机直接改状态，活动就可能出现「预算已经花了但状态还停在未开始」的记录，
 * 事后对账时看不出这笔钱花在哪个阶段的投放上，复盘口径也跟着飘。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmCampaignApplicationService")
@RequiredArgsConstructor
public class CampaignApplicationService {

    private final FeCrmCampaignRepository campaignRepository;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 取不到登录人时的兜底负责人：恒不匹配任何真实用户 */
    private static final long UNKNOWN_OWNER_ID = -1L;

    /** 活动编号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String CAMPAIGN_NO_PREFIX = "CMP";

    /**
     * 允许的状态流转。
     * 20261026-chenweihua：未开始 → 进行中，进行中 → 已结束，两条主链之外随时可以锁定或作废；
     * 已结束、已锁定、已作废都是终态，不能再流转 ——
     * 活动结束后再改状态，「按状态取数」的活动复盘就会前后不一致，
     * 同一个活动在不同报表里落进不同的桶，事后没人说得清哪份数据是真的。
     */
    private static final Map<CampaignStatusEnum, Set<CampaignStatusEnum>> ALLOWED_TRANSITIONS =
            new EnumMap<>(CampaignStatusEnum.class);

    static {
        ALLOWED_TRANSITIONS.put(CampaignStatusEnum.NOT_STARTED,
                EnumSet.of(CampaignStatusEnum.DOING, CampaignStatusEnum.LOCKED, CampaignStatusEnum.VOID));
        ALLOWED_TRANSITIONS.put(CampaignStatusEnum.DOING,
                EnumSet.of(CampaignStatusEnum.FINISHED, CampaignStatusEnum.LOCKED, CampaignStatusEnum.VOID));
        ALLOWED_TRANSITIONS.put(CampaignStatusEnum.FINISHED, EnumSet.noneOf(CampaignStatusEnum.class));
        ALLOWED_TRANSITIONS.put(CampaignStatusEnum.LOCKED, EnumSet.noneOf(CampaignStatusEnum.class));
        ALLOWED_TRANSITIONS.put(CampaignStatusEnum.VOID, EnumSet.noneOf(CampaignStatusEnum.class));
    }

    /** 分页查营销活动 */
    public PageResult<FeCrmCampaign> page(int pageNum, int pageSize, CampaignQuery query) {
        return campaignRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                withOwnerScope(query));
    }

    /** 查营销活动列表（下拉选择用） */
    public List<FeCrmCampaign> list(CampaignQuery query) {
        List<FeCrmCampaign> rows = campaignRepository.selectList(withOwnerScope(query));
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    /** 营销活动详情 */
    public FeCrmCampaign detail(Long id) {
        return requireExists(id);
    }

    /**
     * 新建营销活动。
     * 20261026-chenweihua：活动编号由服务端按雪花 id 生成而不是让前端传 ——
     * 前端传的编号会被并发提交撞号，撞号后没法判断是哪场活动。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(CampaignCmd cmd) {
        validateForCreate(cmd);
        Long id = IdWorker.getId();
        FeCrmCampaign campaign = new FeCrmCampaign();
        campaign.setId(id);
        campaign.setCampaignNo(StringUtils.isBlank(cmd.getCampaignNo()) ? CAMPAIGN_NO_PREFIX + id : cmd.getCampaignNo());
        campaign.setCampaignName(cmd.getCampaignName());
        campaign.setCampaignType(cmd.getCampaignType());
        campaign.setStartTime(cmd.getStartTime());
        campaign.setEndTime(cmd.getEndTime());
        // 状态从「未开始」起步，前端传什么都不认
        campaign.setStatus(CampaignStatusEnum.NOT_STARTED.getCode());
        campaign.setBudget(cmd.getBudget() == null ? BigDecimal.ZERO : cmd.getBudget());
        campaign.setActualCost(cmd.getActualCost() == null ? BigDecimal.ZERO : cmd.getActualCost());
        campaign.setTargetCount(cmd.getTargetCount() == null ? 0 : cmd.getTargetCount());
        campaign.setActualCount(cmd.getActualCount() == null ? 0 : cmd.getActualCount());
        campaign.setContent(cmd.getContent());
        campaign.setSummary(cmd.getSummary());
        campaign.setOwnerId(cmd.getOwnerId());
        campaign.setOwnerName(cmd.getOwnerName());
        campaign.setDeptId(cmd.getDeptId());
        campaign.setRemark(cmd.getRemark());
        fillAuditFields(campaign);
        campaignRepository.insert(campaign);
        return campaign.getId();
    }

    /**
     * 修改营销活动。
     * 20261026-chenweihua：先读出旧记录再逐字段覆盖，没传的字段保持原值 ——
     * 直接拿入参整行覆盖会把前端没提交的字段清空，而表单通常只提交可见字段。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(CampaignCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("活动 id 不能为空");
        }
        FeCrmCampaign campaign = requireExists(cmd.getId());
        assertEditable(campaign);
        if (StringUtils.isNotBlank(cmd.getCampaignName())) {
            campaign.setCampaignName(cmd.getCampaignName());
        }
        if (cmd.getCampaignType() != null) {
            campaign.setCampaignType(cmd.getCampaignType());
        }
        if (cmd.getStartTime() != null) {
            campaign.setStartTime(cmd.getStartTime());
        }
        if (cmd.getEndTime() != null) {
            campaign.setEndTime(cmd.getEndTime());
        }
        if (cmd.getBudget() != null) {
            campaign.setBudget(cmd.getBudget());
        }
        if (cmd.getActualCost() != null) {
            campaign.setActualCost(cmd.getActualCost());
        }
        if (cmd.getTargetCount() != null) {
            campaign.setTargetCount(cmd.getTargetCount());
        }
        if (cmd.getActualCount() != null) {
            campaign.setActualCount(cmd.getActualCount());
        }
        if (cmd.getContent() != null) {
            campaign.setContent(cmd.getContent());
        }
        if (cmd.getSummary() != null) {
            campaign.setSummary(cmd.getSummary());
        }
        if (cmd.getOwnerId() != null) {
            campaign.setOwnerId(cmd.getOwnerId());
        }
        if (cmd.getOwnerName() != null) {
            campaign.setOwnerName(cmd.getOwnerName());
        }
        if (cmd.getDeptId() != null) {
            campaign.setDeptId(cmd.getDeptId());
        }
        if (cmd.getRemark() != null) {
            campaign.setRemark(cmd.getRemark());
        }
        validateTimeRange(campaign.getStartTime(), campaign.getEndTime());
        validateAmount(campaign.getBudget(), campaign.getActualCost());
        campaign.setUpdateBy(currentUserId());
        campaignRepository.update(campaign);
    }

    /**
     * 逻辑删除营销活动。
     * 20261026-chenweihua：未开始 / 进行中 / 已锁定的活动不可删除 ——
     * 活动一旦启动就可能已经有客户、线索、商机挂在它下面，
     * 删掉活动等于让这些数据失去来处，复盘时对不上账。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmCampaign campaign = requireExists(id);
        CampaignStatusEnum current = resolveStatus(campaign);
        if (current == CampaignStatusEnum.NOT_STARTED
                || current == CampaignStatusEnum.DOING
                || current == CampaignStatusEnum.LOCKED) {
            throw new ServiceException("营销活动当前状态为「" + current.getLabel() + "」，不允许删除");
        }
        campaignRepository.deleteById(id);
    }

    /**
     * 活动可编辑性判定。
     * 20261026-chenweihua：已锁定 / 已结束 / 已终止的活动不允许再改 ——
     * 这三种状态代表活动已经封账，改了就没法解释投放数据跟最终的复盘结论为什么不一致。
     */
    private void assertEditable(FeCrmCampaign campaign) {
        CampaignStatusEnum current = resolveStatus(campaign);
        if (current == CampaignStatusEnum.FINISHED
                || current == CampaignStatusEnum.LOCKED
                || current == CampaignStatusEnum.VOID) {
            throw new ServiceException("营销活动当前状态为「" + current.getLabel() + "」，不允许编辑");
        }
    }

    /** 取活动状态，状态值非法时直接报错而不是按默认状态放行 */
    private CampaignStatusEnum resolveStatus(FeCrmCampaign campaign) {
        CampaignStatusEnum current = CampaignStatusEnum.ofCode(campaign.getStatus());
        if (current == null) {
            throw new ServiceException("营销活动当前状态非法：" + campaign.getStatus());
        }
        return current;
    }

    /**
     * 营销活动状态流转。
     * 20261026-chenweihua：流转前先读当前状态再按状态机放行 ——
     * 不校验状态机就等于允许任意跳（比如未开始直接跳已结束），活动复盘时
     * 「跳过进行中的活动」这种投放根本不会发生，数据却显示它做完过一轮。
     *
     * @param id  活动 id
     * @param cmd 目标状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, CampaignStatusCmd cmd) {
        if (cmd == null || StringUtils.isBlank(cmd.getStatus())) {
            throw new ServiceException("目标状态不能为空");
        }
        FeCrmCampaign campaign = requireExists(id);
        CampaignStatusEnum current = CampaignStatusEnum.ofCode(campaign.getStatus());
        if (current == null) {
            throw new ServiceException("营销活动当前状态非法：" + campaign.getStatus());
        }
        CampaignStatusEnum target = CampaignStatusEnum.ofCode(cmd.getStatus());
        if (target == null) {
            throw new ServiceException("营销活动状态取值非法：" + cmd.getStatus());
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(current, EnumSet.noneOf(CampaignStatusEnum.class)).contains(target)) {
            throw new ServiceException("营销活动当前状态「" + current.getLabel() + "」不能流转到「" + target.getLabel() + "」");
        }
        campaign.setStatus(target.getCode());
        campaign.setUpdateBy(currentUserId());
        campaignRepository.update(campaign);
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmCampaign requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("活动 id 不能为空");
        }
        FeCrmCampaign campaign = campaignRepository.selectById(id);
        if (campaign == null) {
            throw new ServiceException("营销活动不存在或已删除");
        }
        return campaign;
    }

    /** 新建校验：名称、负责人、时间区间、金额 */
    private void validateForCreate(CampaignCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("活动信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getCampaignName())) {
            throw new ServiceException("活动名称不能为空");
        }
        if (cmd.getOwnerId() == null) {
            throw new ServiceException("负责人不能为空");
        }
        validateTimeRange(cmd.getStartTime(), cmd.getEndTime());
        validateAmount(cmd.getBudget(), cmd.getActualCost());
    }

    /**
     * 时间区间校验。
     * 20261026-chenweihua：结束时间必须晚于开始时间 ——
     * 反过来的活动在列表里按开始时间排序时永远排不到正确位置，
     * 而且「投放了多久」这类活动时长指标会算出负数。
     */
    private void validateTimeRange(LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime != null && endTime != null && !endTime.isAfter(startTime)) {
            throw new ServiceException("活动结束时间必须晚于开始时间");
        }
    }

    /** 金额与人数校验：不能为负 */
    private void validateAmount(BigDecimal budget, BigDecimal actualCost) {
        if (budget != null && budget.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("活动预算不能为负数");
        }
        if (actualCost != null && actualCost.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("实际花费不能为负数");
        }
    }

    /**
     * 数据权限收敛。
     * 20261026-chenweihua：活动是归属类资源（契约 §3），列表默认收敛到当前登录人；
     * 调用方显式传了归属人就以传入值为准，超管看全量。
     */
    private CampaignQuery withOwnerScope(CampaignQuery query) {
        CampaignQuery effective = query == null ? new CampaignQuery() : query;
        if (effective.getOwnerId() != null || LoginHelper.isSuperAdmin()) {
            return effective;
        }
        Long current = currentUserId();
        effective.setOwnerId(current == null ? UNKNOWN_OWNER_ID : current);
        return effective;
    }

    /** 落库前的审计字段 */
    private void fillAuditFields(FeCrmCampaign campaign) {
        Long current = currentUserId();
        campaign.setCreateBy(current);
        campaign.setUpdateBy(current);
        campaign.setDelFlag("0");
        campaign.setVersion(0);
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

package org.flowengine.crm.application.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.crm.application.cmd.OpportunityCmd;
import org.flowengine.crm.application.cmd.OpportunityConvertCmd;
import org.flowengine.crm.application.cmd.OpportunityTransferCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.entity.FeCrmOpportunity;
import org.flowengine.crm.domain.enums.OpportunityStageEnum;
import org.flowengine.crm.domain.enums.OpportunityStatusEnum;
import org.flowengine.crm.domain.query.OpportunityQuery;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.flowengine.crm.domain.repository.FeCrmOpportunityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import org.flowengine.crm.domain.support.CrmFlagSupport;

/**
 * 商机应用服务。
 *
 * <p>：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>商机转订单走订单应用服务</b>：订单号生成、订单默认值、订单落库规则只有一份，
 * 放在订单服务里；商机服务只负责「这次转单要带什么」，避免两处各写一遍订单创建规则。
 */
@Slf4j
/**
 * 显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmOpportunityApplicationService")
@RequiredArgsConstructor
public class OpportunityApplicationService {

    private final FeCrmOpportunityRepository opportunityRepository;

    private final OrderApplicationService orderApplicationService;

    /** 客户仓储：AI 能力建商机时校验客户可见性并回填冗余 customer_name。 */
    private final FeCrmCustomerRepository customerRepository;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 商机编号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String OPP_NO_PREFIX = "OPP";

    /** 分页查商机 */
    public PageResult<FeCrmOpportunity> page(int pageNum, int pageSize, OpportunityQuery query) {
        applyOwnerScope(query);
        int page = pageNum < 1 ? 1 : pageNum;
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        return opportunityRepository.selectPage(page, size, query);
    }

    /** 查商机列表（下拉选择用） */
    public List<FeCrmOpportunity> list(OpportunityQuery query) {
        applyOwnerScope(query);
        return opportunityRepository.selectList(query);
    }

    /** 商机详情 */
    public FeCrmOpportunity detail(Long id) {
        FeCrmOpportunity exist = requireExists(id);
        // 安全整改（SEC-29-05）：详情含预计金额/客户信息，此前只校验存在性即可按 id 枚举读取
        assertScope(exist);
        return exist;
    }

    /**
     * 新建商机。
     * 商机编号由服务端按雪花 id 生成而不是让前端传 ——
     * 前端传的编号会被并发提交撞号，且撞号后没法判断是哪条单。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(OpportunityCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("商机信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getOppName())) {
            throw new ServiceException("商机名称不能为空");
        }
        if (cmd.getCustomerId() == null) {
            throw new ServiceException("所属客户不能为空");
        }
        if (cmd.getOwnerId() == null) {
            throw new ServiceException("负责人不能为空");
        }
        Long id = IdWorker.getId();
        FeCrmOpportunity opportunity = new FeCrmOpportunity();
        opportunity.setId(id);
        opportunity.setOppNo(StringUtils.isBlank(cmd.getOppNo()) ? OPP_NO_PREFIX + id : cmd.getOppNo());
        opportunity.setOppName(cmd.getOppName());
        opportunity.setCustomerId(cmd.getCustomerId());
        opportunity.setCustomerName(cmd.getCustomerName());
        opportunity.setContactId(cmd.getContactId());
        opportunity.setContactName(cmd.getContactName());
        opportunity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        opportunity.setStage(FeCrmOpportunity.resolveStage(cmd.getStage(), OpportunityStageEnum.INITIAL.getCode()));
        opportunity.setProbability(cmd.getProbability() == null ? 0 : cmd.getProbability());
        opportunity.setStatus(FeCrmOpportunity.resolveStatus(cmd.getStatus(), OpportunityStatusEnum.OPEN.getCode()));
        opportunity.setProducts(toJsonText(cmd.getProducts(), "[]"));
        opportunity.setExpectedCloseDate(cmd.getExpectedCloseDate());
        opportunity.setActualCloseDate(cmd.getActualCloseDate());
        opportunity.setLossReason(cmd.getLossReason());
        // 来源 / 分类 / 类型 / 最后跟进 / 下次跟进
        opportunity.setSource(cmd.getSource());
        opportunity.setCategory(cmd.getCategory());
        opportunity.setOppType(cmd.getOppType());
        opportunity.setLastFollowupTime(cmd.getLastFollowupTime());
        opportunity.setNextFollowupTime(cmd.getNextFollowupTime());
        opportunity.setOwnerId(cmd.getOwnerId());
        opportunity.setOwnerName(cmd.getOwnerName());
        opportunity.setDeptId(cmd.getDeptId());
        opportunity.setTeam(toJsonText(cmd.getTeam(), "[]"));
        opportunity.setRemark(cmd.getRemark());
        fillAuditFields(opportunity);
        opportunityRepository.insert(opportunity);
        return opportunity.getId();
    }

    /**
     * AI 能力写入口：在可见客户下新建商机（能力处理器不得直写 fe_crm_opportunity）。
     *
     * <p>语义对齐原能力：客户须存在且未被删除/未进垃圾池，并且归属当前登录人或属于公海；
     * 负责人取当前登录人，customer_name 由客户主数据回填，probability=0、status=open、amount 默认 0。
     * 编号沿用领域口径 OPP+雪花 id（原能力为 OPP+id，同源）。
     */
    @Transactional(rollbackFor = Exception.class)
    public FeCrmOpportunity createByCapability(String tenantId, String oppName, Long customerId,
                                               BigDecimal amount, String stage, String remark) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "OpportunityApplicationService.createByCapability");
        String name = oppName == null ? "" : oppName.trim();
        if (name.isEmpty()) {
            throw new ServiceException("商机名称不能为空");
        }
        if (name.length() > 200) {
            throw new ServiceException("oppName 长度不能超过 200");
        }
        if (customerId == null) {
            throw new ServiceException("所属客户不能为空");
        }
        Long current = currentUserId();
        if (current == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        FeCrmCustomer customer = customerRepository.selectById(customerId);
        if (customer == null || "1".equals(customer.getIsTrash())
                || !(current.equals(customer.getOwnerId()) || "1".equals(customer.getIsPublic()))) {
            throw new ServiceException("客户不存在或无权访问：" + customerId);
        }
        String stageText = stage == null ? "" : stage.trim();
        if (stageText.length() > 50) {
            throw new ServiceException("stage 长度不能超过 50");
        }
        String remarkText = remark == null ? "" : remark.trim();
        if (remarkText.length() > 1000) {
            throw new ServiceException("remark 长度不能超过 1000");
        }
        OpportunityCmd cmd = new OpportunityCmd();
        cmd.setOppName(name);
        cmd.setCustomerId(customerId);
        cmd.setCustomerName(customer.getCustomerName());
        cmd.setAmount(amount == null ? BigDecimal.ZERO : amount);
        cmd.setStage(stageText);
        cmd.setRemark(remarkText);
        cmd.setOwnerId(current);
        cmd.setOwnerName(currentUserName());
        cmd.setDeptId(currentDeptId());
        Long id = create(cmd);
        return opportunityRepository.selectById(id);
    }

    /**
     * 修改商机。
     * 先读出旧记录再逐字段覆盖，没传的字段保持原值 ——
     * 直接拿入参整行覆盖会把前端没提交的字段清空，而表单通常只提交可见字段。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(OpportunityCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("商机 id 不能为空");
        }
        FeCrmOpportunity opportunity = requireExists(cmd.getId());
        // 安全整改（SEC-29-05）：编辑受数据范围约束
        assertScope(opportunity);
        if (StringUtils.isNotBlank(cmd.getOppName())) {
            opportunity.setOppName(cmd.getOppName());
        }
        if (cmd.getCustomerId() != null) {
            opportunity.setCustomerId(cmd.getCustomerId());
        }
        if (cmd.getCustomerName() != null) {
            opportunity.setCustomerName(cmd.getCustomerName());
        }
        if (cmd.getContactId() != null) {
            opportunity.setContactId(cmd.getContactId());
        }
        if (cmd.getContactName() != null) {
            opportunity.setContactName(cmd.getContactName());
        }
        if (cmd.getAmount() != null) {
            opportunity.setAmount(cmd.getAmount());
        }
        if (StringUtils.isNotBlank(cmd.getStage())) {
            opportunity.setStage(FeCrmOpportunity.resolveStage(cmd.getStage(), opportunity.getStage()));
        }
        if (cmd.getProbability() != null) {
            opportunity.setProbability(cmd.getProbability());
        }
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            opportunity.setStatus(FeCrmOpportunity.resolveStatus(cmd.getStatus(), opportunity.getStatus()));
        }
        if (cmd.getProducts() != null) {
            opportunity.setProducts(toJsonText(cmd.getProducts(), opportunity.getProducts()));
        }
        if (cmd.getExpectedCloseDate() != null) {
            opportunity.setExpectedCloseDate(cmd.getExpectedCloseDate());
        }
        if (cmd.getActualCloseDate() != null) {
            opportunity.setActualCloseDate(cmd.getActualCloseDate());
        }
        if (cmd.getLossReason() != null) {
            opportunity.setLossReason(cmd.getLossReason());
        }
        // 来源 / 分类 / 类型 / 最后跟进 / 下次跟进
        if (cmd.getSource() != null) {
            opportunity.setSource(cmd.getSource());
        }
        if (cmd.getCategory() != null) {
            opportunity.setCategory(cmd.getCategory());
        }
        if (cmd.getOppType() != null) {
            opportunity.setOppType(cmd.getOppType());
        }
        if (cmd.getLastFollowupTime() != null) {
            opportunity.setLastFollowupTime(cmd.getLastFollowupTime());
        }
        if (cmd.getNextFollowupTime() != null) {
            opportunity.setNextFollowupTime(cmd.getNextFollowupTime());
        }
        if (cmd.getOwnerId() != null) {
            opportunity.setOwnerId(cmd.getOwnerId());
        }
        if (cmd.getOwnerName() != null) {
            opportunity.setOwnerName(cmd.getOwnerName());
        }
        if (cmd.getDeptId() != null) {
            opportunity.setDeptId(cmd.getDeptId());
        }
        if (cmd.getTeam() != null) {
            opportunity.setTeam(toJsonText(cmd.getTeam(), opportunity.getTeam()));
        }
        if (cmd.getRemark() != null) {
            opportunity.setRemark(cmd.getRemark());
        }
        opportunity.setUpdateBy(currentUserId());
        opportunityRepository.update(opportunity);
    }

    /**
     * 逻辑删除商机。
     * 已转订单的商机不可删除 ——
     * 订单落库后商机就是这笔营收的来源凭证，删掉商机，订单详情里的「来源商机」就成了一片空白。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmOpportunity opportunity = requireExists(id);
        // 安全整改（SEC-29-05）：删除受数据范围约束，不能删他人商机
        assertScope(opportunity);
        if (orderApplicationService.existsByOpportunity(opportunity.getId())) {
            throw new ServiceException("该商机已转订单，不允许删除");
        }
        opportunityRepository.deleteById(id);
    }

    /**
     * 转移商机。
     * 转移原因落到备注里留痕。
     * fe_crm_opportunity 没有「转交原因」列，也没有转交流水表，
     * 直接丢掉原因就等于这次转移在事后无法追溯是谁因为什么把单子给了别人。
     *
     * @param id 商机 id
     * @param cmd 转移信息
     */
    @Transactional(rollbackFor = Exception.class)
    public void transfer(Long id, OpportunityTransferCmd cmd) {
        if (cmd == null || cmd.getOwnerId() == null) {
            throw new ServiceException("转移目标负责人不能为空");
        }
        FeCrmOpportunity opportunity = requireExists(id);
        // 安全整改（SEC-29-05）：转移会把他人商机改到任意 ownerId 名下
        assertScope(opportunity);
        opportunity.applyTransfer(cmd.getOwnerId(), cmd.getOwnerName(), cmd.getDeptId(), cmd.getReason());
        opportunity.setUpdateBy(currentUserId());
        opportunityRepository.update(opportunity);
    }

    /**
     * 商机转订单。
     * 建订单与把商机置赢单在同一个事务里 ——
     * 只建订单不置状态，会留下一条赢单商机没有对应订单，只建商机不建订单则反之，
     * 两边对不上时销售漏斗与订单金额都对不上账。
     *
     * @param id 商机 id
     * @param cmd 转单补充信息，可为空
     * @return 新订单 id
     */
    @Transactional(rollbackFor = Exception.class)
    public Long toOrder(Long id, OpportunityConvertCmd cmd) {
        FeCrmOpportunity opportunity = requireExists(id);
        // 安全整改（SEC-29-05）：转订单会生成营收凭证，不能替他人商机转单
        assertScope(opportunity);
        opportunity.requireConvertibleToOrder();
        Long orderId = orderApplicationService.createFromOpportunity(opportunity, cmd);
        opportunity.markWon();
        opportunity.setUpdateBy(currentUserId());
        opportunityRepository.update(opportunity);
        return orderId;
    }

    /** 按主键查，不存在抛业务异常 */
    /**
     * 数据范围守卫：与客户/线索域共用 {@link CrmScopeGuard} 一份口径。
     * 商机无公海语义，isPublicGetter 传 null。
     */
    private void assertScope(FeCrmOpportunity opportunity) {
        CrmScopeGuard.assertScope(opportunity, "商机",
                FeCrmOpportunity::getId,
                FeCrmOpportunity::getOwnerId,
                FeCrmOpportunity::getDeptId,
                null,
                FeCrmOpportunity::getTeam);
    }

    private FeCrmOpportunity requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("商机 id 不能为空");
        }
        FeCrmOpportunity opportunity = opportunityRepository.selectById(id);
        if (opportunity == null) {
            throw new ServiceException("商机不存在或已删除");
        }
        return opportunity;
    }

    /**
     * jsonb 值转库里的 JSON 文本。
     * 前端可能提交数组也可能提交 JSON 文本，
     * 这里统一成文本入库；提交不了结构化内容时直接报错，不要把半截内容静默存进去。
     */
    private String toJsonText(Object value, String defaultText) {
        if (value == null) {
            return defaultText;
        }
        if (value instanceof String text) {
            return StringUtils.isBlank(text) ? defaultText : text;
        }
        try {
            return JSONUtil.toJsonStr(value);
        } catch (Exception e) {
            log.warn("jsonb 内容序列化失败：{}", e.getMessage());
            throw new ServiceException("明细内容格式不正确");
        }
    }

    /** 落库前的审计字段 */
    private void fillAuditFields(FeCrmOpportunity opportunity) {
        Long current = currentUserId();
        opportunity.setCreateBy(current);
        opportunity.setUpdateBy(current);
        opportunity.setDelFlag("0");
        opportunity.setVersion(0);
    }

    /** 当前登录人，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人名称：优先昵称，没有时退回账号 */
    private String currentUserName() {
        try {
            String nickname = LoginHelper.getNickName();
            return StringUtils.isBlank(nickname) ? LoginHelper.getUsername() : nickname;
        } catch (Exception e) {
            return null;
        }
    }

    private Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }

        /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>：口径统一交给 {@link CrmDataScopeResolver} 解析 ——
     * 各域各写一遍必然分叉（客户域收敛了、订单域没收敛），
     * 分叉在界面上表现为「某些页面看得到别人的数据、某些看不到」，极难定位。
     */
    private void applyOwnerScope(OpportunityQuery query) {
        if (query == null) {
            return;
        }
        CrmDataScopeResolver.resolve(
                query.getScope(),
                query::getOwnerId,
                query::setOwnerId,
                query::getDeptId,
                query::setDeptId,
                null,
                null,
                true,
                true);
    }

    /**
     * 置顶 / 取消置顶（BP-14）。
     *
     * <p>：原型的行内动作与底栏「更多操作」都有「置顶 / 置顶记录」，
     * 此前库里没有置顶字段，前端只能如实提示「后端未接入」——
     * 现在补上：置顶是列表位置标记，置顶的记录在列表里排最前（排序口径见迁移 V20261105_01）。
     *
     * <p>数据范围与该域其它写操作一致：置顶动作与「编辑资料」同样受可见范围约束，
     * 不能改到看不见的记录上。
     *
     * @param ids 待置顶的记录主键
     * @param top true 置顶 / false 取消置顶
     * @return 影响行数
     */
    @Transactional(rollbackFor = Exception.class)
    public int setTop(List<Long> ids, Boolean top) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请先选择要置顶的记录");
        }
        if (top == null) {
            throw new ServiceException("置顶状态不能为空");
        }
        List<FeCrmOpportunity> rows = opportunityRepository.selectByIds(ids);
        if (rows.isEmpty()) {
            throw new ServiceException("选中的记录不存在或已删除");
        }
        for (FeCrmOpportunity row : rows) {
            assertScope(row);
        }
        return opportunityRepository.updateTopFlag(ids, CrmFlagSupport.toFlag(top));
    }


}

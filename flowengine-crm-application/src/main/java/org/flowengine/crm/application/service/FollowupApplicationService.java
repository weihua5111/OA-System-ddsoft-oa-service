package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.crm.application.cmd.BizChangeLogCmd;
import org.flowengine.crm.application.cmd.FollowupCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmContact;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.entity.FeCrmFollowup;
import org.flowengine.crm.domain.entity.FeCrmLead;
import org.flowengine.crm.domain.entity.FeCrmOpportunity;
import org.flowengine.crm.domain.enums.CrmChangeTypeEnum;
import org.flowengine.crm.domain.enums.FollowBizTypeEnum;
import org.flowengine.crm.domain.enums.FollowTypeEnum;
import org.flowengine.crm.domain.query.FollowupQuery;
import org.flowengine.crm.domain.repository.FeCrmContactRepository;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.flowengine.crm.domain.repository.FeCrmFollowupRepository;
import org.flowengine.crm.domain.repository.FeCrmLeadRepository;
import org.flowengine.crm.domain.repository.FeCrmOpportunityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 跟进记录应用服务（契约 §4.2）。
 * 编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 §1.1：出现任何 *Mapper 字段即违规）。
 *
 * <p><b>跟进次数与最后跟进时间在写跟进时同步维护</b>：这两个值落在客户表上，
 * 若只在统计时现算，每次看客户详情都要回扫跟进表；写成冗余列则必须与跟进记录同事务更新，
 * 否则计数会与真实记录数长期漂移。
 */
@Slf4j
/**
 * 显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmFollowupApplicationService")
@RequiredArgsConstructor
public class FollowupApplicationService {

    private final FeCrmFollowupRepository followupRepository;

    private final FeCrmCustomerRepository customerRepository;

    private final FeCrmLeadRepository leadRepository;

    /**
     * 联系人仓储（，BP-12）。
     *
     * <p>跟进可以直接挂在联系人名下（FollowBizTypeEnum.CONTACT），
     * 冗余对象名称要按联系人档案回填。
     */
    private final FeCrmContactRepository contactRepository;

    /**
     * 业务变更流水（，BP-12）。
     *
     * <p>写跟进要落一条「跟进」流水 —— 线索 / 联系人详情的「操作日志」页签
     * 才能看到「谁在什么时候写了一条跟进」。
     */
    private final CrmBizChangeLogApplicationService bizChangeLogApplicationService;

    /** 商机仓储：AI 能力建跟进时校验商机可见性并回填冗余 biz_name。 */
    private final FeCrmOpportunityRepository opportunityRepository;

    /** 分页上限：防止 pageSize 传成十万把整表拉进内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定 pageSize 时的默认条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** /list 接口的条数上限：下拉选择场景不需要更多 */
    private static final int MAX_LIST_SIZE = 500;

    /** 附件列表的初始值：空数组而不是 null，前端无需判空 */
    private static final String EMPTY_ATTACHMENTS = "[]";

    /**
     * 跟进记录分页。
     *
     * <p> C-2）：本表归属列叫 creator_id（谁做的跟进），
     * 此前因为「没有 owner_id 这个列名」而整域没接口径，列表页全量可见。
     * 口径写进 creatorId，与前端「按跟进人筛」是同一个条件；
     * 带 bizId 时豁免 —— 那是客户/商机详情页里的跟进页签，看的是这个业务对象的全部跟进，
     * 收敛到人会把同事记的跟进一起藏掉。
     */
    public PageResult<FeCrmFollowup> page(int pageNum, int pageSize, FollowupQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        return followupRepository.selectPage(num, size, applyOwnerScope(query));
    }

    /** 跟进记录列表，条数受上限约束 */
    public List<FeCrmFollowup> list(FollowupQuery query) {
        List<FeCrmFollowup> result = followupRepository.selectList(applyOwnerScope(query));
        return result.size() > MAX_LIST_SIZE ? result.subList(0, MAX_LIST_SIZE) : result;
    }

    /** 跟进记录详情，不存在抛业务异常 */
    public FeCrmFollowup detail(Long id) {
        return requireExists(id);
    }

    /** 新增跟进记录 */
    @Transactional(rollbackFor = Exception.class)
    public Long create(FollowupCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("跟进记录不能为空");
        }
        if (StringUtils.isBlank(cmd.getBizType())) {
            throw new ServiceException("跟进对象类型不能为空");
        }
        if (cmd.getBizId() == null) {
            throw new ServiceException("跟进对象不能为空");
        }
        if (StringUtils.isBlank(cmd.getContent())) {
            throw new ServiceException("跟进内容不能为空");
        }
        FeCrmFollowup entity = new FeCrmFollowup();
        entity.setBizType(cmd.getBizType());
        entity.setBizId(cmd.getBizId());
        entity.setBizName(cmd.getBizName());
        entity.setFollowType(StringUtils.isBlank(cmd.getFollowType())
                ? FollowTypeEnum.PHONE.getCode() : cmd.getFollowType());
        entity.setContent(cmd.getContent());
        entity.setFollowTime(cmd.getFollowTime() == null ? LocalDateTime.now() : cmd.getFollowTime());
        entity.setNextFollowupTime(cmd.getNextFollowupTime());
        entity.setNextContent(cmd.getNextContent());
        entity.setAttachments(StringUtils.isBlank(cmd.getAttachments()) ? EMPTY_ATTACHMENTS : cmd.getAttachments());
        entity.setCreatorId(cmd.getCreatorId() == null ? currentUserId() : cmd.getCreatorId());
        entity.setCreatorName(StringUtils.isBlank(cmd.getCreatorName()) ? currentUserName() : cmd.getCreatorName());
        entity.setDeptId(cmd.getDeptId() == null ? currentDeptId() : cmd.getDeptId());
        entity.setDelFlag("0");
        validateEnums(entity);
        // 冗余对象名称以主数据为准：客户/线索改名后跟进列表不应留着旧名字
        fillBizName(entity);
        Long id = followupRepository.insert(entity);
        adjustCustomerCounter(entity, 1);
        recordFollowup(entity);
        return id;
    }

    /**
     * AI 能力写入口：为可见客户或商机新增跟进记录（能力处理器不得直写 fe_crm_followup）。
     *
     * <p>语义对齐原能力：bizType 支持 CUSTOMER / OPPORTUNITY（大小写不敏感，落库按领域小写枚举 code）；
     * 客户须归属当前登录人或属于公海且未进垃圾池，商机须归属当前登录人或归属可见客户；
     * biz_name 取业务对象主数据。复用 {@link #create(FollowupCmd)} 的落库、客户计数与流水。
     */
    @Transactional(rollbackFor = Exception.class)
    public FeCrmFollowup createByCapability(String tenantId, String bizType, Long bizId, String followType,
                                            String content, String nextContent, LocalDateTime nextTime) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "FollowupApplicationService.createByCapability");
        Long current = currentUserId();
        if (current == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        if (bizId == null) {
            throw new ServiceException("跟进对象不能为空");
        }
        String contentText = content == null ? "" : content.trim();
        if (contentText.isEmpty()) {
            throw new ServiceException("跟进内容不能为空");
        }
        if (contentText.length() > 5000) {
            throw new ServiceException("content 长度不能超过 5000");
        }
        String nextContentText = nextContent == null ? "" : nextContent.trim();
        if (nextContentText.length() > 1000) {
            throw new ServiceException("nextContent 长度不能超过 1000");
        }
        String followTypeText = followType == null ? "" : followType.trim();
        if (followTypeText.length() > 50) {
            throw new ServiceException("followType 长度不能超过 50");
        }
        String type = bizType == null ? "" : bizType.trim().toUpperCase();
        String bizCode;
        String bizName;
        if ("CUSTOMER".equals(type)) {
            FeCrmCustomer customer = requireVisibleCustomer(bizId);
            bizCode = FollowBizTypeEnum.CUSTOMER.getCode();
            bizName = customer.getCustomerName();
        } else if ("OPPORTUNITY".equals(type)) {
            FeCrmOpportunity opportunity = opportunityRepository.selectById(bizId);
            if (opportunity == null
                    || !(current.equals(opportunity.getOwnerId())
                    || isVisibleCustomer(opportunity.getCustomerId()))) {
                throw new ServiceException("商机不存在或无权访问：" + bizId);
            }
            bizCode = FollowBizTypeEnum.OPPORTUNITY.getCode();
            bizName = opportunity.getOppName();
        } else {
            throw new ServiceException("bizType 仅支持 CUSTOMER 或 OPPORTUNITY");
        }
        FollowupCmd cmd = new FollowupCmd();
        cmd.setBizType(bizCode);
        cmd.setBizId(bizId);
        cmd.setBizName(bizName);
        cmd.setFollowType(resolveFollowType(followTypeText));
        cmd.setContent(contentText);
        cmd.setNextContent(nextContentText);
        cmd.setNextFollowupTime(nextTime);
        Long id = create(cmd);
        return followupRepository.selectById(id);
    }

    /** 能力口径的客户可见性：未删除、未进垃圾池，且归属当前登录人或属于公海。 */
    private FeCrmCustomer requireVisibleCustomer(Long customerId) {
        FeCrmCustomer customer = customerRepository.selectById(customerId);
        if (customer == null || "1".equals(customer.getIsTrash())
                || !isVisibleCustomer(customer)) {
            throw new ServiceException("客户不存在或无权访问：" + customerId);
        }
        return customer;
    }

    private boolean isVisibleCustomer(FeCrmCustomer customer) {
        if (customer == null || "1".equals(customer.getIsTrash())) {
            return false;
        }
        Long current = currentUserId();
        return current != null && (current.equals(customer.getOwnerId()) || "1".equals(customer.getIsPublic()));
    }

    private boolean isVisibleCustomer(Long customerId) {
        return customerId != null && isVisibleCustomer(customerRepository.selectById(customerId));
    }

    /**
     * 跟进方式归一化：空白默认电话；兼容能力侧传中文标签（如「电话」）映射到领域枚举 code；
     * 其余原样交给领域 validateEnums 校验，非法值统一报「跟进方式取值不合法」。
     */
    private String resolveFollowType(String followType) {
        if (StringUtils.isBlank(followType)) {
            return FollowTypeEnum.PHONE.getCode();
        }
        if (FollowTypeEnum.ofCode(followType) != null) {
            return followType;
        }
        for (FollowTypeEnum item : FollowTypeEnum.values()) {
            if (item.getLabel().equals(followType)) {
                return item.getCode();
            }
        }
        return followType;
    }

    /**
     * 修改跟进记录。
     * 跟进归属（creatorId/creatorName）不可改 ——
     * 「谁做的跟进」是事实，改了等于伪造跟进历史。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FollowupCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("跟进记录 id 不能为空");
        }
        FeCrmFollowup exist = requireExists(cmd.getId());
        if (StringUtils.isBlank(cmd.getContent())) {
            throw new ServiceException("跟进内容不能为空");
        }
        boolean rebind = cmd.getBizType() != null && cmd.getBizId() != null
                && (!cmd.getBizType().equals(exist.getBizType()) || !cmd.getBizId().equals(exist.getBizId()));
        String oldBizType = exist.getBizType();
        Long oldBizId = exist.getBizId();
        exist.setBizType(StringUtils.isBlank(cmd.getBizType()) ? exist.getBizType() : cmd.getBizType());
        exist.setBizId(cmd.getBizId() == null ? exist.getBizId() : cmd.getBizId());
        exist.setBizName(cmd.getBizName());
        exist.setFollowType(StringUtils.isBlank(cmd.getFollowType()) ? exist.getFollowType() : cmd.getFollowType());
        exist.setContent(cmd.getContent());
        exist.setFollowTime(cmd.getFollowTime() == null ? exist.getFollowTime() : cmd.getFollowTime());
        exist.setNextFollowupTime(cmd.getNextFollowupTime());
        exist.setNextContent(cmd.getNextContent());
        exist.setAttachments(StringUtils.isBlank(cmd.getAttachments()) ? exist.getAttachments() : cmd.getAttachments());
        validateEnums(exist);
        fillBizName(exist);
        followupRepository.update(exist);
        if (rebind) {
            // 换绑了业务对象：旧对象的计数要减、新对象的计数要加，否则两边都会漂移
            adjustCustomerCounter(oldBizType, oldBizId, -1, null);
            adjustCustomerCounter(exist, 1);
        }
    }

    /** 逻辑删除跟进记录 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmFollowup exist = requireExists(id);
        followupRepository.deleteById(id);
        adjustCustomerCounter(exist, -1);
    }

    /**
     * 维护客户表上的跟进次数与最后跟进时间。
     *
     * <p>：只在业务对象是客户时维护 ——
     * 线索表也有 followup_count，但线索的跟进统计口径与客户不同，本轮不混在一起改。
     *
     * @param delta  +1 新增、-1 删除
     */
    private void adjustCustomerCounter(FeCrmFollowup followup, int delta) {
        adjustCustomerCounter(followup.getBizType(), followup.getBizId(), delta, followup.getFollowTime());
    }

    private void adjustCustomerCounter(String bizType, Long bizId, int delta, LocalDateTime followTime) {
        if (!FollowBizTypeEnum.CUSTOMER.getCode().equals(bizType) || bizId == null) {
            return;
        }
        FeCrmCustomer customer = customerRepository.selectById(bizId);
        if (customer == null) {
            return;
        }
        int count = customer.getFollowupCount() == null ? 0 : customer.getFollowupCount();
        customer.setFollowupCount(Math.max(0, count + delta));
        if (delta > 0 && followTime != null) {
            LocalDateTime last = customer.getLastFollowupTime();
            if (last == null || followTime.isAfter(last)) {
                customer.setLastFollowupTime(followTime);
            }
        }
        customerRepository.update(customer);
    }

    /**
     * 回填冗余的跟进对象名称。
     * 只对客户与线索回填 —— 商机与订单的仓储端口不在本模块内，
     * 跨域引用会形成 application → 其他域 infrastructure 的反向依赖。
     *
     * <p>：联系人也补上 ——
     * 跟进可以直接挂在联系人名下（FollowBizTypeEnum.CONTACT），
     * 不回填的话联系人动态里显示的是空名字。
     */
    private void fillBizName(FeCrmFollowup followup) {
        if (!StringUtils.isBlank(followup.getBizName()) || followup.getBizId() == null) {
            return;
        }
        if (FollowBizTypeEnum.CUSTOMER.getCode().equals(followup.getBizType())) {
            FeCrmCustomer customer = customerRepository.selectById(followup.getBizId());
            if (customer != null) {
                followup.setBizName(customer.getCustomerName());
            }
            return;
        }
        if (FollowBizTypeEnum.LEAD.getCode().equals(followup.getBizType())) {
            FeCrmLead lead = leadRepository.selectById(followup.getBizId());
            if (lead != null) {
                followup.setBizName(lead.getLeadName());
            }
            return;
        }
        if (FollowBizTypeEnum.CONTACT.getCode().equals(followup.getBizType())) {
            FeCrmContact contact = contactRepository.selectById(followup.getBizId());
            if (contact != null) {
                followup.setBizName(contact.getContactName());
            }
        }
    }

    /**
     * 写跟进落一条「跟进」流水。
     *
     * <p>：流水挂在被跟进的业务对象上
     * （线索的流水挂线索、联系人的流水挂联系人）——
     * 挂在跟进记录自己身上，业务对象的「操作日志」页签就查不到了。
     */
    private void recordFollowup(FeCrmFollowup followup) {
        if (followup.getBizId() == null || StringUtils.isBlank(followup.getBizType())) {
            return;
        }
        BizChangeLogCmd cmd = new BizChangeLogCmd();
        cmd.setBizType(followup.getBizType());
        cmd.setBizId(followup.getBizId());
        cmd.setBizName(followup.getBizName());
        cmd.setChangeType(CrmChangeTypeEnum.FOLLOWUP.getCode());
        cmd.setChangeField("followupContent");
        cmd.setNewValue(followup.getContent());
        cmd.setReason("写了一条跟进（" + followup.getFollowType() + "）");
        cmd.setOperatorId(followup.getCreatorId());
        cmd.setOperatorName(followup.getCreatorName());
        cmd.setDeptId(followup.getDeptId());
        cmd.setChangeTime(followup.getFollowTime());
        bizChangeLogApplicationService.record(cmd);
    }

    /** 枚举取值白名单校验：写入前拦掉契约外的 code */
    private void validateEnums(FeCrmFollowup entity) {
        if (FollowBizTypeEnum.ofCode(entity.getBizType()) == null) {
            throw new ServiceException("跟进对象类型取值不合法");
        }
        if (entity.getFollowType() != null && FollowTypeEnum.ofCode(entity.getFollowType()) == null) {
            throw new ServiceException("跟进方式取值不合法");
        }
    }

    /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>归属槽用 creatorId —— 跟进表的「归谁」就是「谁做的跟进」，列名不叫 owner_id 但语义相同，
     * 所以把口径写进这个已有列，而不是给表凭空补一列。
     */
    private FollowupQuery applyOwnerScope(FollowupQuery query) {
        FollowupQuery effective = query == null ? new FollowupQuery() : query;
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getCreatorId,
                effective::setCreatorId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true,
                effective.getBizId() != null);
        return effective;
    }

    private FeCrmFollowup requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("跟进记录 id 不能为空");
        }
        FeCrmFollowup exist = followupRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("跟进记录不存在或已删除");
        }
        // C-2）：列表收敛之后，按 id 的单条操作必须同样收口
        CrmScopeGuard.assertScope(exist, "跟进记录",
                FeCrmFollowup::getId, FeCrmFollowup::getCreatorId, FeCrmFollowup::getDeptId,
                null, null);
        return exist;
    }

    /** 当前登录人主键；未登录返回 null（由调用方决定是拦截还是不过滤） */
    private Long currentUserId() {
        return LoginHelper.getUserId();
    }

    /** 当前登录人名称：优先昵称（列表上展示的是人名），没有昵称时退回账号 */
    private String currentUserName() {
        String nickname = LoginHelper.getNickName();
        return StringUtils.isBlank(nickname) ? LoginHelper.getUsername() : nickname;
    }

    private Long currentDeptId() {
        return LoginHelper.getDeptId();
    }
}

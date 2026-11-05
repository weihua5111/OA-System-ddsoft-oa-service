package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.BizChangeLogCmd;
import org.flowengine.crm.application.cmd.LeadCmd;
import org.flowengine.crm.application.cmd.LeadTransferCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmBizChangeLog;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.entity.FeCrmLead;
import org.flowengine.crm.domain.enums.CrmChangeTypeEnum;
import org.flowengine.crm.domain.enums.CustomerLevelEnum;
import org.flowengine.crm.domain.enums.CustomerStatusEnum;
import org.flowengine.crm.domain.enums.CustomerTypeEnum;
import org.flowengine.crm.domain.enums.LeadStatusEnum;
import org.flowengine.crm.domain.query.BizChangeLogQuery;
import org.flowengine.crm.domain.query.LeadQuery;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.flowengine.crm.domain.repository.FeCrmLeadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.flowengine.crm.domain.support.CrmFlagSupport;

/**
 * 销售线索应用服务（契约 §4.2）。
 * 20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 §1.1：出现任何 *Mapper 字段即违规）。
 *
 * <p><b>转客户是一次「新建 + 改状态」的双写</b>，必须同事务：
 * 只建客户不标记线索会让同一条线索被反复转出、产生多个重复客户；
 * 只标记线索不建客户则会留下永远指向空主体的死线索。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmLeadApplicationService")
@RequiredArgsConstructor
public class LeadApplicationService {

    private final FeCrmLeadRepository leadRepository;

    private final FeCrmCustomerRepository customerRepository;

    /**
     * 业务变更流水（20261102-chenweihua，BP-12）。
     *
     * <p>线索详情的「操作日志」页签要按 biz_type='lead' 查这张表；
     * 转客户 / 领取 / 转移 / 改资料都要落一条流水。
     */
    private final CrmBizChangeLogApplicationService bizChangeLogApplicationService;

    /** 分页上限：防止 pageSize 传成十万把整表拉进内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定 pageSize 时的默认条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** /list 接口的条数上限：下拉选择场景不需要更多 */
    private static final int MAX_LIST_SIZE = 500;

    private static final String FLAG_ON = "1";
    private static final String FLAG_OFF = "0";

    /** 客户编号前缀 */
    private static final String CUSTOMER_NO_PREFIX = "KH";

    /** 线索编号前缀 */
    private static final String LEAD_NO_PREFIX = "XS";

    /** 协作人列表的初始值：空数组而不是 null，前端无需判空 */
    private static final String EMPTY_TEAM = "[]";

    /** 业务变更流水里的业务对象类型（BP-12） */
    private static final String BIZ_TYPE = "lead";

    /**
     * 线索分页。
     * 20261026-chenweihua：列表按当前登录人收敛（契约 §2.2）——
     * 显式查公共线索（isPublic='1'）时不做归属收敛，公共线索的 owner_id 无意义。
     */
    public PageResult<FeCrmLead> page(int pageNum, int pageSize, LeadQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        applyOwnerScope(query);
        return leadRepository.selectPage(num, size, query);
    }

    /** 线索列表（下拉选择用），条数受上限约束 */
    public List<FeCrmLead> list(LeadQuery query) {
        applyOwnerScope(query);
        List<FeCrmLead> result = leadRepository.selectList(query);
        return result.size() > MAX_LIST_SIZE ? result.subList(0, MAX_LIST_SIZE) : result;
    }

    /** 线索详情，不存在抛业务异常 */
    public FeCrmLead detail(Long id) {
        FeCrmLead exist = requireExists(id);
        // 安全整改（SEC-29-05）：详情含联系人手机/邮箱，此前只校验存在性，
        // 任意持 crm:lead:query 权限者可按 id 枚举读取他人线索
        assertScope(exist);
        return exist;
    }

    /**
     * 线索操作日志（BP-12）。
     *
     * <p>原型《线索详情》的「操作日志」页签：操作时间 / 操作人员 / 操作类型 /
     * 字段名 / 旧字段值 / 新字段值 / 备注，按时间倒序，支持时间区间筛。
     *
     * <p>数据权限与线索详情一致：能看到这条线索，才能看到它的操作日志。
     *
     * @param id        线索主键
     * @param pageNum   页码
     * @param pageSize  每页条数
     * @param timeStart 变更时间下界（含），可空
     * @param timeEnd   变更时间上界（含），可空
     * @return 流水分页
     */
    public PageResult<FeCrmBizChangeLog> opLog(Long id, int pageNum, int pageSize,
                                                LocalDateTime timeStart, LocalDateTime timeEnd) {
        FeCrmLead lead = requireExists(id);
        assertScope(lead);
        BizChangeLogQuery query = new BizChangeLogQuery()
                .setBizType(BIZ_TYPE)
                .setBizId(id)
                .setTimeStart(timeStart)
                .setTimeEnd(timeEnd);
        return bizChangeLogApplicationService.page(pageNum, pageSize, query);
    }

    /**
     * 新增线索。
     * 20261026-chenweihua：线索编号在服务端生成，前端不传时撞库内 NOT NULL 约束，
     * 由前端各自拼编号又会撞号。
     *
     * <p>20261026-chenweihua：不指定归属人即入公共线索 —— 归属人是选填项，
     * 忘了选归属的线索若还私藏着，就永远没人认领它，等于录入白做。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(LeadCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("线索信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getLeadName())) {
            throw new ServiceException("线索名称不能为空");
        }
        assertLeadNameUnique(cmd.getLeadName(), null);
        assertContactPhoneUnique(cmd.getContactPhone(), null);
        assertContactEmailUnique(cmd.getContactEmail(), null);
        FeCrmLead entity = new FeCrmLead();
        entity.setLeadNo(StringUtils.isBlank(cmd.getLeadNo())
                ? LEAD_NO_PREFIX + SnowflakeIdUtils.nextIdStr()
                : cmd.getLeadNo());
        entity.setLeadName(cmd.getLeadName());
        entity.setCustomerName(cmd.getCustomerName());
        entity.setSource(cmd.getSource());
        entity.setStatus(StringUtils.isBlank(cmd.getStatus()) ? LeadStatusEnum.NEW.getCode() : cmd.getStatus());
        entity.setLevel(cmd.getLevel() == null ? CustomerLevelEnum.LEVEL_3.getCode() : cmd.getLevel());
        entity.setContactName(cmd.getContactName());
        entity.setContactPhone(cmd.getContactPhone());
        entity.setContactEmail(cmd.getContactEmail());
        // 20261102-chenweihua（BP-12）：联系人属性七件套，详见迁移 V20261102_01
        entity.setHonorific(cmd.getHonorific());
        entity.setRole(cmd.getRole());
        entity.setPosition(cmd.getPosition());
        entity.setTel(cmd.getTel());
        entity.setFax(cmd.getFax());
        entity.setWechat(cmd.getWechat());
        entity.setQq(cmd.getQq());
        entity.setIndustry(cmd.getIndustry());
        entity.setCity(cmd.getCity());
        // 不选归属人即自动进公共线索：归属口径看的是「有没有指定归属人」，
        // 所以这里判入参 cmd.getOwnerId()，不判后面用当前登录人兜底后的 owner_id。
        // 显式传了 isPublic='1' 的以入参为准 —— 「直接放进公共线索」是合法业务动作，
        // 不能因为调用方顺手填了归属人就被改写成私有线索。
        entity.setIsPublic(cmd.getOwnerId() == null || Boolean.TRUE.equals(cmd.getIsPublic()) ? FLAG_ON : FLAG_OFF);
        entity.setNextFollowupTime(cmd.getNextFollowupTime());
        entity.setRemark(cmd.getRemark());
        // 转换痕迹与聚合计数由系统维护：允许客户端写入等于允许伪造「已转客户」
        entity.setConvertedCustomerId(null);
        entity.setConvertTime(null);
        entity.setFollowupCount(0);
        entity.setLastFollowupTime(null);
        Long currentUserId = currentUserId();
        entity.setOwnerId(cmd.getOwnerId() == null ? currentUserId : cmd.getOwnerId());
        entity.setOwnerName(StringUtils.isBlank(cmd.getOwnerName()) ? currentUserName() : cmd.getOwnerName());
        entity.setDeptId(cmd.getDeptId() == null ? currentDeptId() : cmd.getDeptId());
        entity.setDelFlag(FLAG_OFF);
        if (entity.getOwnerId() == null) {
            throw new ServiceException("线索归属人不能为空");
        }
        validateEnums(entity);
        Long leadId = leadRepository.insert(entity);
        recordCreate(entity);
        return leadId;
    }

    /**
     * 修改线索资料。
     * 20261026-chenweihua：只改「资料」，不改归属与转换痕迹 ——
     * 归属只能经 transfer / claim 变更，转换痕迹只能由转客户动作写入。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(LeadCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("线索 id 不能为空");
        }
        FeCrmLead exist = requireExists(cmd.getId());
        if (StringUtils.isBlank(cmd.getLeadName())) {
            throw new ServiceException("线索名称不能为空");
        }
        // 安全整改（SEC-29-05）：编辑受数据范围约束，不能改写他人线索资料
        assertScope(exist);
        assertLeadNameUnique(cmd.getLeadName(), cmd.getId());
        assertContactPhoneUnique(cmd.getContactPhone(), cmd.getId());
        assertContactEmailUnique(cmd.getContactEmail(), cmd.getId());
        // 20261102-chenweihua（BP-12）：改动前先拍一份快照 —— 操作日志的「旧字段值」列要靠它
        Map<String, String> oldValues = leadSnapshot(exist);
        exist.setLeadNo(StringUtils.isBlank(cmd.getLeadNo()) ? exist.getLeadNo() : cmd.getLeadNo());
        exist.setLeadName(cmd.getLeadName());
        exist.setCustomerName(cmd.getCustomerName());
        exist.setSource(cmd.getSource());
        exist.setStatus(StringUtils.isBlank(cmd.getStatus()) ? exist.getStatus() : cmd.getStatus());
        exist.setLevel(cmd.getLevel() == null ? exist.getLevel() : cmd.getLevel());
        exist.setContactName(cmd.getContactName());
        exist.setContactPhone(cmd.getContactPhone());
        exist.setContactEmail(cmd.getContactEmail());
        exist.setHonorific(cmd.getHonorific());
        exist.setRole(cmd.getRole());
        exist.setPosition(cmd.getPosition());
        exist.setTel(cmd.getTel());
        exist.setFax(cmd.getFax());
        exist.setWechat(cmd.getWechat());
        exist.setQq(cmd.getQq());
        exist.setIndustry(cmd.getIndustry());
        exist.setCity(cmd.getCity());
        exist.setNextFollowupTime(cmd.getNextFollowupTime());
        exist.setRemark(cmd.getRemark());
        validateEnums(exist);
        leadRepository.update(exist);
        bizChangeLogApplicationService.recordFieldChanges(
                "lead", exist.getId(), exist.getLeadName(), oldValues, leadSnapshot(exist));
    }

    /** 逻辑删除线索 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmLead exist = requireExists(id);
        // 安全整改（SEC-29-05）：此前删除连存在性之外什么都不校验——
        // 任意登录用户可删任意 id 的线索（客户域的删除至少还要求超管）
        assertScope(exist);
        leadRepository.deleteById(id);
    }

    /**
     * 线索转客户（契约 §4.2）：新建客户 + 线索置 converted 并回填 convertedCustomerId/convertTime。
     *
     * <p>20261026-chenweihua：已转客户的线索不允许再次转 —— 主体已经迁移，
     * 再转一次会造出第二个内容相近的客户，两份主体的跟进与成交额就此分裂。
     *
     * <p>新客户的归属沿用线索归属：跟进这条线索的人继续负责这个客户，
     * 中间换人会让刚积累的跟进上下文断掉。
     *
     * @param id 线索主键
     * @return 新建客户的主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long convert(Long id) {
        FeCrmLead lead = requireExists(id);
        // 安全整改（SEC-29-05）：转客户会把他人线索的主体与跟进上下文迁走
        assertScope(lead);
        if (LeadStatusEnum.CONVERTED.getCode().equals(lead.getStatus())) {
            throw new ServiceException("该线索已转客户，不能重复转换");
        }
        FeCrmCustomer customer = new FeCrmCustomer();
        customer.setCustomerNo(CUSTOMER_NO_PREFIX + SnowflakeIdUtils.nextIdStr());
        customer.setCustomerName(StringUtils.isBlank(lead.getCustomerName())
                ? lead.getLeadName() : lead.getCustomerName());
        customer.setCustomerType(CustomerTypeEnum.ENTERPRISE.getCode());
        customer.setSource(lead.getSource());
        customer.setLevel(lead.getLevel() == null ? CustomerLevelEnum.LEVEL_3.getCode() : lead.getLevel());
        // 契约未定义转客户后的客户状态，沿用 DDL 默认的「潜在客户」：转化只代表主体成立，不代表已成交
        customer.setStatus(CustomerStatusEnum.POTENTIAL.getCode());
        customer.setIndustry(lead.getIndustry());
        customer.setCity(lead.getCity());
        customer.setOwnerId(lead.getOwnerId());
        customer.setOwnerName(lead.getOwnerName());
        customer.setDeptId(lead.getDeptId());
        customer.setTeam(EMPTY_TEAM);
        customer.setIsPublic(FLAG_OFF);
        customer.setIsKey(FLAG_OFF);
        customer.setProtectFlag(FLAG_OFF);
        customer.setFollowupCount(0);
        customer.setDealCount(0);
        customer.setTotalAmount(BigDecimal.ZERO);
        customer.setRemark(lead.getRemark());
        customer.setDelFlag(FLAG_OFF);
        if (customer.getOwnerId() == null) {
            throw new ServiceException("线索归属人为空，无法转客户");
        }
        Long customerId = customerRepository.insert(customer);

        String oldStatus = lead.getStatus();
        lead.setStatus(LeadStatusEnum.CONVERTED.getCode());
        lead.setConvertedCustomerId(customerId);
        lead.setConvertTime(LocalDateTime.now());
        leadRepository.update(lead);
        recordConvert(lead, oldStatus, customerId);
        log.info("[CMR·线索] 线索转客户 leadId={}, customerId={}", id, customerId);
        return customerId;
    }

    /**
     * 领取公共线索（契约 §4.2）。
     * 20261026-chenweihua：归属改为当前登录人，客户端不传归属人 ——
     * 领取的语义就是「归我」。
     */
    @Transactional(rollbackFor = Exception.class)
    public void claim(Long id) {
        FeCrmLead lead = requireExists(id);
        if (!FLAG_ON.equals(lead.getIsPublic())) {
            throw new ServiceException("该线索不是公共线索，无法领取");
        }
        Long userId = currentUserId();
        if (userId == null) {
            throw new ServiceException("未获取到当前登录用户，无法领取线索");
        }
        lead.setOwnerId(userId);
        lead.setOwnerName(currentUserName());
        lead.setDeptId(currentDeptId());
        lead.setIsPublic(FLAG_OFF);
        leadRepository.update(lead);
        recordOwnerChange(lead, lead.getOwnerName(), "领取公共线索");
        log.info("[CMR·线索] 线索领取 leadId={}, ownerId={}", id, userId);
    }

    /**
     * 转移线索归属（契约 §4.2）。
     * 20261026-chenweihua：转移同时把线索移出公共池 —— 有了明确归属人就不该继续被重复领取。
     */
    @Transactional(rollbackFor = Exception.class)
    public void transfer(Long id, LeadTransferCmd cmd) {
        if (cmd == null || cmd.getOwnerId() == null) {
            throw new ServiceException("新的归属人不能为空");
        }
        FeCrmLead lead = requireExists(id);
        // 安全整改（SEC-29-05）：转移会把他人线索改到任意 ownerId 名下
        assertScope(lead);
        String oldOwnerName = lead.getOwnerName();
        lead.setOwnerId(cmd.getOwnerId());
        lead.setOwnerName(cmd.getOwnerName());
        lead.setDeptId(cmd.getDeptId());
        lead.setIsPublic(FLAG_OFF);
        leadRepository.update(lead);
        recordOwnerChange(lead, oldOwnerName, cmd.getReason());
        log.info("[CMR·线索] 线索转移 leadId={}, to={}, reason={}",
                id, cmd.getOwnerName(), cmd.getReason());
    }

    /* ---------------- 操作日志（BP-12） ---------------- */

    /**
     * 线索字段快照。
     *
     * <p>20261102-chenweihua（BP-12）：操作日志的列是「字段名 / 旧字段值 / 新字段值」——
     * 要先把改动前的值拍一份快照，改完再拍一份，两份一比就是改了哪几项。
     */
    private Map<String, String> leadSnapshot(FeCrmLead lead) {
        Map<String, String> snapshot = new LinkedHashMap<>();
        snapshot.put("leadName", lead.getLeadName());
        snapshot.put("customerName", lead.getCustomerName());
        snapshot.put("source", lead.getSource());
        snapshot.put("status", lead.getStatus());
        snapshot.put("level", lead.getLevel() == null ? null : String.valueOf(lead.getLevel()));
        snapshot.put("contactName", lead.getContactName());
        snapshot.put("contactPhone", lead.getContactPhone());
        snapshot.put("contactEmail", lead.getContactEmail());
        snapshot.put("honorific", lead.getHonorific());
        snapshot.put("role", lead.getRole());
        snapshot.put("position", lead.getPosition());
        snapshot.put("tel", lead.getTel());
        snapshot.put("fax", lead.getFax());
        snapshot.put("wechat", lead.getWechat());
        snapshot.put("qq", lead.getQq());
        snapshot.put("industry", lead.getIndustry());
        snapshot.put("city", lead.getCity());
        snapshot.put("ownerName", lead.getOwnerName());
        snapshot.put("nextFollowupTime",
                lead.getNextFollowupTime() == null ? null : lead.getNextFollowupTime().toString());
        snapshot.put("remark", lead.getRemark());
        return snapshot;
    }

    /** 新建线索落一条「新建」流水 */
    private void recordCreate(FeCrmLead lead) {
        BizChangeLogCmd cmd = new BizChangeLogCmd();
        cmd.setBizType(BIZ_TYPE);
        cmd.setBizId(lead.getId());
        cmd.setBizName(lead.getLeadName());
        cmd.setChangeType(CrmChangeTypeEnum.CREATE.getCode());
        cmd.setNewValue(lead.getLeadName());
        bizChangeLogApplicationService.record(cmd);
    }

    /** 转客户落一条「转客户」流水 */
    private void recordConvert(FeCrmLead lead, String oldStatus, Long customerId) {
        BizChangeLogCmd cmd = new BizChangeLogCmd();
        cmd.setBizType(BIZ_TYPE);
        cmd.setBizId(lead.getId());
        cmd.setBizName(lead.getLeadName());
        cmd.setChangeType(CrmChangeTypeEnum.CONVERT.getCode());
        cmd.setChangeField("status");
        cmd.setOldValue(oldStatus);
        cmd.setNewValue(LeadStatusEnum.CONVERTED.getCode());
        cmd.setReason("已转为客户，客户 id = " + customerId);
        bizChangeLogApplicationService.record(cmd);
    }

    /** 归属变更落一条「归属变更」流水 */
    private void recordOwnerChange(FeCrmLead lead, String oldOwnerName, String reason) {
        BizChangeLogCmd cmd = new BizChangeLogCmd();
        cmd.setBizType(BIZ_TYPE);
        cmd.setBizId(lead.getId());
        cmd.setBizName(lead.getLeadName());
        cmd.setChangeType(CrmChangeTypeEnum.OWNER_CHANGE.getCode());
        cmd.setChangeField("ownerName");
        cmd.setOldValue(oldOwnerName);
        cmd.setNewValue(lead.getOwnerName());
        cmd.setReason(reason);
        bizChangeLogApplicationService.record(cmd);
    }

    /**
     * 线索名称唯一性校验。
     * 20261026-chenweihua：同名线索多半是同一来源重复提交，重复入库会让跟进工作量翻倍，
     * 转客户时还会造出两个内容相近的客户；排除自身是为了让只改其它字段的编辑不被自己挡住。
     */
    private void assertLeadNameUnique(String leadName, Long excludeId) {
        if (StringUtils.isBlank(leadName)) {
            return;
        }
        if (leadRepository.countByLeadName(leadName, excludeId) > 0) {
            throw new ServiceException("线索名称「" + leadName + "」已存在，请换一个");
        }
    }

    /**
     * 联系人手机号唯一性校验。
     * 20261026-chenweihua：手机号是业务方识别线索的主要凭据，重复会让跟进记录挂错主体。
     */
    private void assertContactPhoneUnique(String contactPhone, Long excludeId) {
        if (StringUtils.isBlank(contactPhone)) {
            return;
        }
        if (leadRepository.countByContactPhone(contactPhone, excludeId) > 0) {
            throw new ServiceException("联系人手机号「" + contactPhone + "」已存在，请换一个");
        }
    }

    /**
     * 联系人邮箱唯一性校验。
     * 20261026-chenweihua：同邮箱重复录入的线索多为同一来源重复提交，会污染公共线索池。
     */
    private void assertContactEmailUnique(String contactEmail, Long excludeId) {
        if (StringUtils.isBlank(contactEmail)) {
            return;
        }
        if (leadRepository.countByContactEmail(contactEmail, excludeId) > 0) {
            throw new ServiceException("联系人邮箱「" + contactEmail + "」已存在，请换一个");
        }
    }

    /** 枚举取值白名单校验：写入前拦掉契约外的 code，避免库里出现前端无法渲染的脏值 */
    private void validateEnums(FeCrmLead entity) {
        if (entity.getStatus() != null && LeadStatusEnum.ofCode(entity.getStatus()) == null) {
            throw new ServiceException("线索状态取值不合法");
        }
        if (entity.getLevel() != null && !CustomerLevelEnum.isValid(entity.getLevel())) {
            throw new ServiceException("线索星级只能是 1~5");
        }
        if (entity.getIsPublic() != null
                && !FLAG_ON.equals(entity.getIsPublic()) && !FLAG_OFF.equals(entity.getIsPublic())) {
            throw new ServiceException("公共线索标记只能是 0 或 1");
        }
    }

        /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径统一交给 {@link CrmDataScopeResolver} 解析 ——
     * 各域各写一遍必然分叉（客户域收敛了、订单域没收敛），
     * 分叉在界面上表现为「某些页面看得到别人的数据、某些看不到」，极难定位。
     */
    private void applyOwnerScope(LeadQuery query) {
        if (query == null) {
            return;
        }
        CrmDataScopeResolver.resolve(
                query.getScope(),
                query::getOwnerId,
                query::setOwnerId,
                query::getDeptId,
                query::setDeptId,
                query::getIsPublic,
                query::setIsPublic,
                true,
                true);
    }

    /**
     * 数据范围守卫：与客户域共用 {@link CrmScopeGuard} 一份口径。
     * 线索无协作人（team）语义，teamGetter 传 null。
     */
    private void assertScope(FeCrmLead lead) {
        CrmScopeGuard.assertScope(lead, "线索",
                FeCrmLead::getId,
                FeCrmLead::getOwnerId,
                FeCrmLead::getDeptId,
                FeCrmLead::getIsPublic,
                null);
    }

    private FeCrmLead requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("线索 id 不能为空");
        }
        FeCrmLead exist = leadRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("线索不存在或已删除");
        }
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

    /**
     * 置顶 / 取消置顶（BP-14）。
     *
     * <p>20261105-chenweihua：原型的行内动作与底栏「更多操作」都有「置顶 / 置顶记录」，
     * 此前库里没有置顶字段，前端只能如实提示「后端未接入」——
     * 现在补上：置顶是列表位置标记，**置顶的记录在列表里排最前**（排序口径见迁移 V20261105_01）。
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
        List<FeCrmLead> rows = leadRepository.selectByIds(ids);
        if (rows.isEmpty()) {
            throw new ServiceException("选中的记录不存在或已删除");
        }
        for (FeCrmLead row : rows) {
            assertScope(row);
        }
        return leadRepository.updateTopFlag(ids, CrmFlagSupport.toFlag(top));
    }


}

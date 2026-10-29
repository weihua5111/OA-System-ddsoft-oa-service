package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CustomerBatchCmd;
import org.flowengine.crm.application.cmd.CustomerCmd;
import org.flowengine.crm.application.cmd.CustomerKeyCmd;
import org.flowengine.crm.application.cmd.CustomerMergeCmd;
import org.flowengine.crm.application.cmd.CustomerToPublicCmd;
import org.flowengine.crm.application.cmd.CustomerTransferCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmContact;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.entity.FeCrmFollowup;
import org.flowengine.crm.domain.enums.CustomerLevelEnum;
import org.flowengine.crm.domain.enums.CustomerStatusEnum;
import org.flowengine.crm.domain.enums.CustomerTypeEnum;
import org.flowengine.crm.domain.enums.FollowBizTypeEnum;
import org.flowengine.crm.domain.support.CrmFlagSupport;
import org.flowengine.crm.domain.query.CustomerQuery;
import org.flowengine.crm.domain.repository.FeCrmContactRepository;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.flowengine.crm.domain.repository.FeCrmFollowupRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 客户应用服务（契约 §4.1）。
 * 20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 §1.1：出现任何 *Mapper 字段即违规）。
 *
 * <p><b>归属与公海是一套状态机，不是一组可随意改的字段</b>：归属只能经由 transfer / claim / to-public
 * 三个动作变更，通用 update 不碰 owner_* 与 is_public —— 否则「编辑客户资料」这条最普通的路径
 * 就能绕过客户保护把别人的客户改成自己的。
 *
 * <p><b>客户保护在应用层拦截</b>：protect_flag='1' 且 protect_expire_date 不早于今天时禁止
 * transfer / to-public / remove，
 * 这是写操作的准入规则，与具体动作绑定，故放应用层而非领域实体。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmCustomerApplicationService")
@RequiredArgsConstructor
public class CustomerApplicationService {

    private final FeCrmCustomerRepository customerRepository;

    private final FeCrmContactRepository contactRepository;

    private final FeCrmFollowupRepository followupRepository;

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

    /** 协作人列表的初始值：空数组而不是 null，前端无需判空 */
    private static final String EMPTY_TEAM = "[]";

    /**
     * 客户分页。
     *
     * <p>20261026-chenweihua：列表按当前登录人收敛（契约 §2.2）——
     * 不传归属人时只看自己的客户；显式查公海（isPublic='1'）时不做归属收敛，
     * 因为公海客户的 owner_id 无意义，收敛了公海就对所有人不可见。
     */
    public PageResult<FeCrmCustomer> page(int pageNum, int pageSize, CustomerQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        applyOwnerScope(query);
        return customerRepository.selectPage(num, size, query);
    }

    /** 客户列表（下拉选择用），条数受上限约束 */
    public List<FeCrmCustomer> list(CustomerQuery query) {
        applyOwnerScope(query);
        List<FeCrmCustomer> result = customerRepository.selectList(query);
        return result.size() > MAX_LIST_SIZE ? result.subList(0, MAX_LIST_SIZE) : result;
    }

    /** 客户详情，不存在抛业务异常 */
    public FeCrmCustomer detail(Long id) {
        FeCrmCustomer exist = requireExists(id);
        // 安全整改（SEC-29-05）：详情含 taxNo / bankAccount 等敏感字段，
        // 此前只校验存在性，任意持 crm:customer:query 权限者可按 id 枚举读取他人客户
        assertScope(exist);
        return exist;
    }

    /**
     * 新增客户。
     * 20261026-chenweihua：客户编号在服务端生成 —— 前端不传时若留空会撞库内 NOT NULL 约束，
     * 让前端各自拼编号又会撞号；服务端统一用雪花号保证唯一。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(CustomerCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("客户信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getCustomerName())) {
            throw new ServiceException("客户名称不能为空");
        }
        assertCustomerNameUnique(cmd.getCustomerName(), null);
        FeCrmCustomer entity = new FeCrmCustomer();
        entity.setCustomerNo(StringUtils.isBlank(cmd.getCustomerNo())
                ? CUSTOMER_NO_PREFIX + SnowflakeIdUtils.nextIdStr()
                : cmd.getCustomerNo());
        entity.setCustomerName(cmd.getCustomerName());
        entity.setCustomerType(StringUtils.isBlank(cmd.getCustomerType())
                ? CustomerTypeEnum.ENTERPRISE.getCode() : cmd.getCustomerType());
        entity.setSource(cmd.getSource());
        entity.setLevel(cmd.getLevel() == null ? CustomerLevelEnum.LEVEL_3.getCode() : cmd.getLevel());
        entity.setStatus(StringUtils.isBlank(cmd.getStatus())
                ? CustomerStatusEnum.POTENTIAL.getCode() : cmd.getStatus());
        entity.setIndustry(cmd.getIndustry());
        entity.setScale(cmd.getScale());
        entity.setProvince(cmd.getProvince());
        entity.setCity(cmd.getCity());
        entity.setDistrict(cmd.getDistrict());
        entity.setAddress(cmd.getAddress());
        entity.setWebsite(cmd.getWebsite());
        entity.setLegalPerson(cmd.getLegalPerson());
        entity.setRegisterCapital(cmd.getRegisterCapital());
        entity.setEstablishDate(cmd.getEstablishDate());
        entity.setTaxNo(cmd.getTaxNo());
        entity.setBankName(cmd.getBankName());
        entity.setBankAccount(cmd.getBankAccount());
        entity.setTeam(StringUtils.isBlank(cmd.getTeam()) ? EMPTY_TEAM : cmd.getTeam());
        entity.setIsPublic(CrmFlagSupport.toFlag(cmd.getIsPublic(), FLAG_OFF));
        entity.setIsKey(CrmFlagSupport.toFlag(cmd.getIsKey(), FLAG_OFF));
        entity.setProtectFlag(CrmFlagSupport.toFlag(cmd.getProtectFlag(), FLAG_OFF));
        entity.setProtectExpireDate(cmd.getProtectExpireDate());
        entity.setNextFollowupTime(cmd.getNextFollowupTime());
        entity.setRemark(cmd.getRemark());
        // 聚合值由系统维护：允许客户端写入等于允许伪造成交额
        entity.setFollowupCount(0);
        entity.setDealCount(0);
        entity.setTotalAmount(BigDecimal.ZERO);
        entity.setLastFollowupTime(null);
        // owner_id 在库里是 NOT NULL：未指定归属时落到当前登录人
        Long currentUserId = currentUserId();
        entity.setOwnerId(cmd.getOwnerId() == null ? currentUserId : cmd.getOwnerId());
        entity.setOwnerName(StringUtils.isBlank(cmd.getOwnerName()) ? currentUserName() : cmd.getOwnerName());
        entity.setDeptId(cmd.getDeptId() == null ? currentDeptId() : cmd.getDeptId());
        entity.setDeptName(StringUtils.isBlank(cmd.getDeptName()) ? currentDeptName() : cmd.getDeptName());
        entity.setDelFlag(FLAG_OFF);
        if (entity.getOwnerId() == null) {
            throw new ServiceException("客户归属人不能为空");
        }
        validateEnums(entity);
        return customerRepository.insert(entity);
    }

    /**
     * 修改客户资料。
     * 20261026-chenweihua：只改「资料」，不改归属。归属（owner_id、dept_id、is_public）
     * 只能经 transfer / claim / to-public 变更，通用编辑改归属等于绕过客户保护；
     * 聚合值（跟进次数、成交次数、成交额、最后跟进时间）也不接受客户端入参。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(CustomerCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("客户 id 不能为空");
        }
        FeCrmCustomer exist = requireExists(cmd.getId());
        if (StringUtils.isBlank(cmd.getCustomerName())) {
            throw new ServiceException("客户名称不能为空");
        }
        // 安全整改（SEC-29-05）：编辑资料同样受数据范围约束——否则「编辑客户资料」
        // 这条最普通的路径就能改写任意 id 的客户（类注释声明的归属状态机约束被绕过）
        assertScope(exist);
        assertCustomerNameUnique(cmd.getCustomerName(), cmd.getId());
        exist.setCustomerNo(StringUtils.isBlank(cmd.getCustomerNo()) ? exist.getCustomerNo() : cmd.getCustomerNo());
        exist.setCustomerName(cmd.getCustomerName());
        exist.setCustomerType(StringUtils.isBlank(cmd.getCustomerType())
                ? exist.getCustomerType() : cmd.getCustomerType());
        exist.setSource(cmd.getSource());
        exist.setLevel(cmd.getLevel() == null ? exist.getLevel() : cmd.getLevel());
        exist.setStatus(StringUtils.isBlank(cmd.getStatus()) ? exist.getStatus() : cmd.getStatus());
        exist.setIndustry(cmd.getIndustry());
        exist.setScale(cmd.getScale());
        exist.setProvince(cmd.getProvince());
        exist.setCity(cmd.getCity());
        exist.setDistrict(cmd.getDistrict());
        exist.setAddress(cmd.getAddress());
        exist.setWebsite(cmd.getWebsite());
        exist.setLegalPerson(cmd.getLegalPerson());
        exist.setRegisterCapital(cmd.getRegisterCapital());
        exist.setEstablishDate(cmd.getEstablishDate());
        exist.setTaxNo(cmd.getTaxNo());
        exist.setBankName(cmd.getBankName());
        exist.setBankAccount(cmd.getBankAccount());
        exist.setTeam(StringUtils.isBlank(cmd.getTeam()) ? exist.getTeam() : cmd.getTeam());
        exist.setIsKey(CrmFlagSupport.toFlag(cmd.getIsKey(), exist.getIsKey()));
        exist.setProtectFlag(CrmFlagSupport.toFlag(cmd.getProtectFlag(), exist.getProtectFlag()));
        exist.setProtectExpireDate(cmd.getProtectExpireDate());
        exist.setNextFollowupTime(cmd.getNextFollowupTime());
        exist.setRemark(cmd.getRemark());
        validateEnums(exist);
        customerRepository.update(exist);
    }

    /**
     * 逻辑删除客户。
     *
     * <p>20261026-chenweihua：删除前做客户保护校验 —— 保护期内的客户被删掉，
     * 线索/联系人/跟进就都失去了归属主体，保护语义形同虚设。
     *
     * <p>20261026-chenweihua：删除权收在管理员手里，且管理员也只能清理垃圾客户 ——
     * 客户是全量主数据，普通销售删一条客户等于抹掉整条业务链的入口；
     * 公海中的客户还可能被他人领取，替别人做这个决定不合适。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmCustomer exist = requireExists(id);
        assertIsSuperAdminForDelete();
        assertNotProtected(exist, "删除");
        assertDeletableScope(exist);
        customerRepository.deleteById(id);
    }

    /**
     * 转移客户归属（契约 §4.1）。
     * 20261026-chenweihua：转移同时把客户移出公海 —— 公海客户的 owner_id 无意义，
     * 转移后它有了明确归属人，就不该继续出现在公海池里被重复领取。
     */
    @Transactional(rollbackFor = Exception.class)
    public void transfer(Long id, CustomerTransferCmd cmd) {
        if (cmd == null || cmd.getOwnerId() == null) {
            throw new ServiceException("新的归属人不能为空");
        }
        FeCrmCustomer exist = requireExists(id);
        // 安全整改（SEC-29-05）：转移会把客户改到任意 ownerId 名下，
        // 此前仅校验保护期，等于任意持 transfer 权限者可把他人客户转走
        assertScope(exist);
        assertNotProtected(exist, "转移");
        exist.setOwnerId(cmd.getOwnerId());
        exist.setOwnerName(cmd.getOwnerName());
        exist.setDeptId(cmd.getDeptId());
        exist.setDeptName(cmd.getDeptName());
        exist.setIsPublic(FLAG_OFF);
        customerRepository.update(exist);
        log.info("[CMR·客户] 客户转移 customerId={}, from={}, to={}, reason={}",
                id, exist.getOwnerName(), cmd.getOwnerName(), cmd.getReason());
    }

    /**
     * 移入公海（契约 §4.1）。
     *
     * <p>20261026-chenweihua：清掉归属展示字段（owner_name/dept_id/dept_name），
     * 但 <b>owner_id 保持原值</b> —— fe_crm_customer.owner_id 是 NOT NULL，置空会直接撞库约束；
     * 而公海口径下 owner_id 本就无意义（契约 §2.2），保留旧值不影响任何查询。
     * 若要求公海客户彻底没有归属，需要把该列改成可空或约定 0 占位（需主控决策）。
     *
     * <p>20261026-chenweihua：协作人（team）一并清空 —— 客户回到公海就要能被重新领取，
     * 留着上一轮的协作人等于让旧协作人跟着客户一起挂到新主人名下。
     */
    @Transactional(rollbackFor = Exception.class)
    public void toPublic(Long id, CustomerToPublicCmd cmd) {
        FeCrmCustomer exist = requireExists(id);
        // 安全整改（SEC-29-05）：移入公海会让客户可被任意人领取，等同剥夺原归属
        assertScope(exist);
        assertNotProtected(exist, "移入公海");
        exist.setIsPublic(FLAG_ON);
        exist.setOwnerName(null);
        exist.setDeptId(null);
        exist.setDeptName(null);
        exist.setTeam(EMPTY_TEAM);
        customerRepository.update(exist);
        log.info("[CMR·客户] 客户移入公海 customerId={}, reason={}",
                id, cmd == null ? null : cmd.getReason());
    }

    /**
     * 从公海领取客户（契约 §4.1）。
     * 20261026-chenweihua：归属改为当前登录人 —— 领取动作的语义就是「归我」，
     * 让客户端再传 ownerId 等于允许把别人的公海客户领走。
     */
    @Transactional(rollbackFor = Exception.class)
    public void claim(Long id) {
        FeCrmCustomer exist = requireExists(id);
        if (!FLAG_ON.equals(exist.getIsPublic())) {
            throw new ServiceException("该客户不在公海，无法领取");
        }
        Long userId = currentUserId();
        if (userId == null) {
            throw new ServiceException("未获取到当前登录用户，无法领取客户");
        }
        exist.setOwnerId(userId);
        exist.setOwnerName(currentUserName());
        exist.setDeptId(currentDeptId());
        exist.setDeptName(currentDeptName());
        exist.setIsPublic(FLAG_OFF);
        customerRepository.update(exist);
        log.info("[CMR·客户] 客户领取 customerId={}, ownerId={}", id, userId);
    }

    /**
     * 设为重点客户（契约 §4.1）。
     * 20261026-chenweihua：列表页上的快捷动作，单独开接口是为了让权限位与「编辑资料」解耦，
     * 只读岗位可以授权不了客户资料编辑但能切换重点标记。
     */
    @Transactional(rollbackFor = Exception.class)
    public void setKey(Long id, CustomerKeyCmd cmd) {
        if (cmd == null || cmd.getIsKey() == null) {
            throw new ServiceException("重点客户标记不能为空");
        }
        FeCrmCustomer exist = requireExists(id);
        // 安全整改（SEC-29-05）：重点标记是列表页快捷动作，权限位与编辑解耦，
        // 但数据范围仍需一致——不能改他人客户的标记
        assertScope(exist);
        exist.setIsKey(CrmFlagSupport.toFlag(cmd.getIsKey()));
        customerRepository.update(exist);
    }

    /**
     * 合并客户（契约 §4.1）：源客户的联系人与跟进记录迁到目标客户，源客户逻辑删除。
     *
     * <p>20261026-chenweihua：迁移与删除在同一事务里 —— 先迁后删，任一步失败整体回滚，
     * 否则会出现「源客户已删、联系人却还挂在它上面」的孤儿数据。
     *
     * <p>源客户的成交额/成交次数/跟进次数一并累加到目标客户：源客户被逻辑删除后不再进统计，
     * 不累加等于这笔钱凭空消失。
     */
    @Transactional(rollbackFor = Exception.class)
    public void merge(CustomerMergeCmd cmd) {
        if (cmd == null || cmd.getTargetId() == null) {
            throw new ServiceException("目标客户不能为空");
        }
        if (cmd.getSourceIds() == null || cmd.getSourceIds().isEmpty()) {
            throw new ServiceException("待合并的客户不能为空");
        }
        if (cmd.getSourceIds().contains(cmd.getTargetId())) {
            throw new ServiceException("目标客户不能同时是被合并的客户");
        }
        FeCrmCustomer target = requireExists(cmd.getTargetId());
        // 安全整改（SEC-29-05）：合并会把联系人与跟进记录迁走并逻辑删除源客户，
        // 目标与每个源都必须在当前人的数据范围内——否则可把任意他人客户合并进任意目标
        assertScope(target);
        List<FeCrmContact> contactsToMove = new ArrayList<>();
        List<FeCrmFollowup> followupsToMove = new ArrayList<>();
        int mergedFollowupCount = 0;
        int mergedDealCount = 0;
        BigDecimal mergedAmount = BigDecimal.ZERO;
        for (Long sourceId : cmd.getSourceIds()) {
            if (sourceId == null || sourceId.equals(cmd.getTargetId())) {
                continue;
            }
            FeCrmCustomer source = requireExists(sourceId);
            assertScope(source);
            assertNotProtected(source, "合并");
            for (FeCrmContact contact : contactRepository.selectByCustomerId(sourceId)) {
                contact.setCustomerId(target.getId());
                contact.setCustomerName(target.getCustomerName());
                contactsToMove.add(contact);
            }
            for (FeCrmFollowup followup : followupRepository.selectByBiz(
                    FollowBizTypeEnum.CUSTOMER.getCode(), sourceId)) {
                followup.setBizId(target.getId());
                followup.setBizName(target.getCustomerName());
                followupsToMove.add(followup);
            }
            mergedFollowupCount += source.getFollowupCount() == null ? 0 : source.getFollowupCount();
            mergedDealCount += source.getDealCount() == null ? 0 : source.getDealCount();
            mergedAmount = mergedAmount.add(source.getTotalAmount() == null ? BigDecimal.ZERO : source.getTotalAmount());
            customerRepository.deleteById(sourceId);
        }
        if (!contactsToMove.isEmpty()) {
            contactRepository.updateBatch(contactsToMove);
        }
        if (!followupsToMove.isEmpty()) {
            followupRepository.updateBatch(followupsToMove);
        }
        target.setFollowupCount((target.getFollowupCount() == null ? 0 : target.getFollowupCount()) + mergedFollowupCount);
        target.setDealCount((target.getDealCount() == null ? 0 : target.getDealCount()) + mergedDealCount);
        target.setTotalAmount((target.getTotalAmount() == null ? BigDecimal.ZERO : target.getTotalAmount())
                .add(mergedAmount));
        customerRepository.update(target);
        log.info("[CMR·客户] 客户合并 targetId={}, sourceIds={}, contacts={}, followups={}",
                cmd.getTargetId(), cmd.getSourceIds(), contactsToMove.size(), followupsToMove.size());
    }

    /**
     * 批量编辑客户（契约 §4.1）。
     * 20261026-chenweihua：批量写走 updateBatch —— 逐条 update 会把一次操作放大成 N 次数据库往返。
     * patch 语义是「非空才覆盖」，否则批量改一个字段会把其余字段清空。
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchUpdate(CustomerBatchCmd cmd) {
        if (cmd == null || cmd.getIds() == null || cmd.getIds().isEmpty()) {
            throw new ServiceException("待编辑的客户不能为空");
        }
        if (cmd.getPatch() == null) {
            throw new ServiceException("待编辑的内容不能为空");
        }
        CustomerCmd patch = cmd.getPatch();
        List<FeCrmCustomer> entities = customerRepository.selectByIds(cmd.getIds());
        if (entities.isEmpty()) {
            throw new ServiceException("待编辑的客户不存在或已删除");
        }
        // 安全整改（SEC-29-05）：批量编辑同样逐条校验数据范围，任一条越权即整体拒绝——
        // 静默跳过越权项会让用户以为「全部改成功了」，实际部分未生效
        assertScopeAll(entities);
        for (FeCrmCustomer entity : entities) {
            if (patch.getCustomerNo() != null) {
                entity.setCustomerNo(patch.getCustomerNo());
            }
            if (patch.getCustomerName() != null) {
                entity.setCustomerName(patch.getCustomerName());
            }
            if (patch.getCustomerType() != null) {
                entity.setCustomerType(patch.getCustomerType());
            }
            if (patch.getSource() != null) {
                entity.setSource(patch.getSource());
            }
            if (patch.getLevel() != null) {
                entity.setLevel(patch.getLevel());
            }
            if (patch.getStatus() != null) {
                entity.setStatus(patch.getStatus());
            }
            if (patch.getIndustry() != null) {
                entity.setIndustry(patch.getIndustry());
            }
            if (patch.getCity() != null) {
                entity.setCity(patch.getCity());
            }
            if (patch.getScale() != null) {
                entity.setScale(patch.getScale());
            }
            if (patch.getIsKey() != null) {
                entity.setIsKey(CrmFlagSupport.toFlag(patch.getIsKey()));
            }
            if (patch.getProtectFlag() != null) {
                entity.setProtectFlag(CrmFlagSupport.toFlag(patch.getProtectFlag()));
            }
            if (patch.getProtectExpireDate() != null) {
                entity.setProtectExpireDate(patch.getProtectExpireDate());
            }
            if (patch.getNextFollowupTime() != null) {
                entity.setNextFollowupTime(patch.getNextFollowupTime());
            }
            if (patch.getRemark() != null) {
                entity.setRemark(patch.getRemark());
            }
            validateEnums(entity);
        }
        customerRepository.updateBatch(entities);
    }

    /**
     * 客户保护守卫：保护期内禁止移入公海/转移/删除。
     *
     * <p>20261026-chenweihua：保护期按「protect_flag='1' 且 protect_expire_date 不早于今天」判定 ——
     * 原型把保护期定义成一段有起止的窗口，只写了保护位却没写到期日的记录无法判断窗口是否仍在，
     * 按「未写到期日即不在保护期」处理，避免一条陈旧数据把客户永久锁死。
     */
    private void assertNotProtected(FeCrmCustomer customer, String actionName) {
        if (!FLAG_ON.equals(customer.getProtectFlag())) {
            return;
        }
        LocalDate expireDate = customer.getProtectExpireDate();
        if (expireDate == null || expireDate.isBefore(LocalDate.now())) {
            return;
        }
        throw new ServiceException("客户处于保护期（至 " + expireDate + "），不能" + actionName);
    }

    /**
     * 客户名称唯一性校验。
     * 20261026-chenweihua：同名客户会让「这条跟进/这笔订单属于谁」说不清，
     * 必须在写库前拦下来；排除自身是让「只改备注」这类编辑不被自己的旧值挡住。
     *
     * @param customerName 客户名称
     * @param excludeId 排除的客户主键；新建时传 null
     */
    private void assertCustomerNameUnique(String customerName, Long excludeId) {
        if (StringUtils.isBlank(customerName)) {
            return;
        }
        if (customerRepository.countByCustomerName(customerName, excludeId) > 0) {
            throw new ServiceException("客户名称「" + customerName + "」已存在，请换一个");
        }
    }

    /**
     * 删除权限校验：只有超管能删客户。
     * 20261026-chenweihua：客户是全量主数据，删掉一条会让它名下的线索、联系人、
     * 跟进记录全部失去入口，而逻辑删除不可逆，普通销售的误删没有挽回余地。
     */
    private void assertIsSuperAdminForDelete() {
        if (!LoginHelper.isSuperAdmin()) {
            throw new ServiceException("只有管理员可以删除客户");
        }
    }

    /**
     * 可删范围校验：管理员也只能清理垃圾客户。
     * 20261026-chenweihua：公海中的客户还可能被他人领取，删掉等于替别人做了决定；
     * 只有已流失的垃圾客户属于「没有主人、留着也没用」的存量。
     */
    private void assertDeletableScope(FeCrmCustomer customer) {
        if (!CustomerStatusEnum.LOST.getCode().equals(customer.getStatus())) {
            throw new ServiceException("只有垃圾客户可以删除，该客户当前状态为「"
                    + statusLabel(customer.getStatus()) + "」");
        }
        if (FLAG_ON.equals(customer.getIsPublic())) {
            throw new ServiceException("公海中的客户不可删除");
        }
    }

    /** 状态中文名：报错时给用户看得懂的词，而不是裸 code */
    private String statusLabel(String status) {
        if (status == null) {
            return "未知";
        }
        CustomerStatusEnum statusEnum = CustomerStatusEnum.ofCode(status);
        return statusEnum == null ? status : statusEnum.getLabel();
    }

    /** 枚举取值白名单校验：写入前拦掉契约外的 code，避免库里出现前端无法渲染的脏值 */
    private void validateEnums(FeCrmCustomer entity) {
        if (entity.getCustomerType() != null && CustomerTypeEnum.ofCode(entity.getCustomerType()) == null) {
            throw new ServiceException("客户类型取值不合法");
        }
        if (entity.getStatus() != null && CustomerStatusEnum.ofCode(entity.getStatus()) == null) {
            throw new ServiceException("客户状态取值不合法");
        }
        if (entity.getLevel() != null && !CustomerLevelEnum.isValid(entity.getLevel())) {
            throw new ServiceException("客户星级只能是 1~5");
        }
        if (entity.getIsPublic() != null
                && !FLAG_ON.equals(entity.getIsPublic()) && !FLAG_OFF.equals(entity.getIsPublic())) {
            throw new ServiceException("公海标记只能是 0 或 1");
        }
        if (entity.getIsKey() != null
                && !FLAG_ON.equals(entity.getIsKey()) && !FLAG_OFF.equals(entity.getIsKey())) {
            throw new ServiceException("重点客户标记只能是 0 或 1");
        }
        if (entity.getProtectFlag() != null
                && !FLAG_ON.equals(entity.getProtectFlag()) && !FLAG_OFF.equals(entity.getProtectFlag())) {
            throw new ServiceException("客户保护标记只能是 0 或 1");
        }
    }

        /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径统一交给 {@link CrmDataScopeResolver} 解析 ——
     * 各域各写一遍必然分叉（客户域收敛了、订单域没收敛），
     * 分叉在界面上表现为「某些页面看得到别人的数据、某些看不到」，极难定位。
     */
    private void applyOwnerScope(CustomerQuery query) {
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

    private FeCrmCustomer requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("客户 id 不能为空");
        }
        FeCrmCustomer exist = customerRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("客户不存在或已删除");
        }
        return exist;
    }

    /**
     * 数据范围守卫：单条操作前校验当前登录人对该客户是否有权限。
     *
     * <p>安全整改（SEC-29-05）：列表口径（{@link #applyOwnerScope} → {@link CrmDataScopeResolver}）
     * 已按「我的 / 公海 / 本部门 / 超管全部」收敛，但收敛只发生在列表查询上；
     * 所有按 id 的单条操作走 {@code selectById}，仓储层只过滤 id + del_flag，
     * 不带任何归属条件，于是「列表看不到、直接按 id 打接口就能读能改」（水平越权 CWE-639）。
     * 客户表带 taxNo / bankAccount 等敏感字段，detail 越权即敏感数据泄露。</p>
     *
     * <p>判定口径统一收在 {@link CrmScopeGuard}，与客户/线索/商机/订单共用一份实现 ——
     * 各域各写一遍必然分叉（客户域收紧了、订单域没收紧），这正是本仓
     * {@code CrmDataScopeResolver} 注释里已经踩过的坑。</p>
     */
    private void assertScope(FeCrmCustomer customer) {
        CrmScopeGuard.assertScope(customer, "客户",
                FeCrmCustomer::getId,
                FeCrmCustomer::getOwnerId,
                FeCrmCustomer::getDeptId,
                FeCrmCustomer::getIsPublic,
                FeCrmCustomer::getTeam);
    }

    /** 批量场景的范围守卫：逐条校验，任一条越权即整体拒绝（不做「跳过越权项」的静默降级） */
    private void assertScopeAll(List<FeCrmCustomer> customers) {
        if (customers == null) {
            return;
        }
        for (FeCrmCustomer customer : customers) {
            assertScope(customer);
        }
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

    private String currentDeptName() {
        return LoginHelper.getDeptName();
    }
}

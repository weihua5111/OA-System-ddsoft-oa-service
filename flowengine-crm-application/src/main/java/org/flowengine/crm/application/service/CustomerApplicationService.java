package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.BizChangeLogCmd;
import org.flowengine.crm.application.cmd.CustomerBatchCmd;
import org.flowengine.crm.application.cmd.CustomerCmd;
import org.flowengine.crm.application.cmd.CustomerKeyCmd;
import org.flowengine.crm.application.cmd.CustomerMergeCmd;
import org.flowengine.crm.application.cmd.CustomerOwnershipCmd;
import org.flowengine.crm.application.cmd.CustomerToPublicCmd;
import org.flowengine.crm.application.cmd.CustomerTransferCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmBizChangeLog;
import org.flowengine.crm.domain.entity.FeCrmContact;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.entity.FeCrmCustomerOwnership;
import org.flowengine.crm.domain.entity.FeCrmFollowup;
import org.flowengine.crm.domain.enums.CrmChangeTypeEnum;
import org.flowengine.crm.domain.enums.CrmOwnershipActionEnum;
import org.flowengine.crm.domain.enums.CustomerLevelEnum;
import org.flowengine.crm.domain.enums.CustomerStatusEnum;
import org.flowengine.crm.domain.enums.CustomerTypeEnum;
import org.flowengine.crm.domain.enums.FollowBizTypeEnum;
import org.flowengine.crm.domain.support.CrmFlagSupport;
import org.flowengine.crm.domain.query.BizChangeLogQuery;
import org.flowengine.crm.domain.query.CustomerOwnershipQuery;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    /** 业务变更流水（BP-10）：客户域的「操作日志」页签查它 */
    private final CrmBizChangeLogApplicationService bizChangeLogApplicationService;

    /** 客户归属变更流水（BP-10）：客户域的「归属记录」页签查它 */
    private final CustomerOwnershipApplicationService customerOwnershipApplicationService;

    /** 分页上限：防止 pageSize 传成十万把整表拉进内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定 pageSize 时的默认条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** /list 接口的条数上限：下拉选择场景不需要更多 */
    private static final int MAX_LIST_SIZE = 500;

    private static final String FLAG_ON = "1";
    private static final String FLAG_OFF = "0";

    /** 变更流水里的业务对象类型：客户 */
    private static final String BIZ_TYPE = "customer";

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
     * 客户归属记录（BP-10）。
     *
     * <p>原型《客户详情》的「归属记录」页签用这个接口 ——
     * 列是「目前归属 / 原来归属 / 客户类型 / 客户状态 / 所属行业 / 保护起始 / 保护截止 /
     * 操作方式 / 操作人 / 操作时间」。
     *
     * <p>权限沿用 {@code crm:customer:query} —— 能看客户详情就能看它的归属历史，
     * 归属历史里没有比客户详情更多的敏感信息。
     *
     * @param id        客户主键
     * @param pageNum   页码
     * @param pageSize  每页条数
     * @param timeStart 操作时间下界（含，yyyy-MM-dd HH:mm:ss），可空
     * @param timeEnd   操作时间上界（含，yyyy-MM-dd HH:mm:ss），可空
     * @return 归属记录分页
     */
    public PageResult<FeCrmCustomerOwnership> ownership(Long id, int pageNum, int pageSize,
                                                         LocalDateTime timeStart, LocalDateTime timeEnd) {
        FeCrmCustomer exist = requireExists(id);
        assertScope(exist);
        CustomerOwnershipQuery query = new CustomerOwnershipQuery()
                .setCustomerId(id)
                .setTimeStart(timeStart)
                .setTimeEnd(timeEnd);
        return customerOwnershipApplicationService.page(pageNum, pageSize, query);
    }

    /**
     * 客户操作日志（BP-10）。
     *
     * <p>原型《客户详情》的「操作日志」页签用这个接口 ——
     * 列是「操作时间 / 操作人员 / 操作类型 / 字段名 / 旧字段值 / 新字段值 / 备注」。
     *
     * @param id        客户主键
     * @param pageNum   页码
     * @param pageSize  每页条数
     * @param timeStart 变更时间下界（含，yyyy-MM-dd HH:mm:ss），可空
     * @param timeEnd   变更时间上界（含，yyyy-MM-dd HH:mm:ss），可空
     * @return 流水分页
     */
    public PageResult<FeCrmBizChangeLog> changes(Long id, int pageNum, int pageSize,
                                                  LocalDateTime timeStart, LocalDateTime timeEnd) {
        FeCrmCustomer exist = requireExists(id);
        assertScope(exist);
        BizChangeLogQuery query = new BizChangeLogQuery()
                .setBizType(BIZ_TYPE)
                .setBizId(id)
                .setTimeStart(timeStart)
                .setTimeEnd(timeEnd);
        return bizChangeLogApplicationService.page(pageNum, pageSize, query);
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
        // 20261103-chenweihua（BP-10）：开启保护时保护期起始日默认为今天
        entity.setProtectStartDate(resolveProtectStart(null, cmd.getProtectStartDate(),
                FLAG_ON.equals(entity.getProtectFlag())));
        entity.setProtectExpireDate(cmd.getProtectExpireDate());
        // 新建客户一律不是垃圾客户：垃圾池成员只能由「移入垃圾池」这个动作产生
        entity.setIsTrash(FLAG_OFF);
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
        Long customerId = customerRepository.insert(entity);
        // 20261103-chenweihua（BP-10）：建档即第一条归属流水 + 第一条操作日志
        recordOwnership(entity, null, null, CrmOwnershipActionEnum.CREATE.getCode(), "客户建档");
        recordChangeLog(entity, CrmChangeTypeEnum.CREATE.getCode(), "customerName", null,
                entity.getCustomerName(), "客户建档");
        return customerId;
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
        // 20261103-chenweihua（BP-10）：改动前先拍一份快照 —— 操作日志的「旧字段值」列要靠它
        Map<String, String> oldValues = customerSnapshot(exist);
        exist.setCustomerNo(StringUtils.isBlank(cmd.getCustomerNo()) ? exist.getCustomerNo() : cmd.getCustomerNo());
        exist.setCustomerName(cmd.getCustomerName());
        exist.setCustomerType(StringUtils.isBlank(cmd.getCustomerType())
                ? exist.getCustomerType() : cmd.getCustomerType());
        exist.setSource(cmd.getSource());
        exist.setLevel(cmd.getLevel() == null ? exist.getLevel() : cmd.getLevel());
        String beforeStatus = exist.getStatus();
        exist.setStatus(StringUtils.isBlank(cmd.getStatus()) ? exist.getStatus() : cmd.getStatus());
        // 20261031-chenweihua：状态变成「已流失」的那一刻记下流失时间 ——
        // 《客户成交率分析》的流失率按月算，缺这一列就只能拿 update_time 冒充，
        // 而资料改一次 update_time 就跟着变，客户会「在每个月流失一次」。
        applyLostTime(exist, beforeStatus);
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
        String beforeProtectFlag = exist.getProtectFlag();
        exist.setProtectFlag(CrmFlagSupport.toFlag(cmd.getProtectFlag(), exist.getProtectFlag()));
        // 20261103-chenweihua（BP-10）：保护期起始日随保护开关联动 ——
        // 开保护时补今天（已在保护期内的沿用原起始日），关保护时清空。
        exist.setProtectStartDate(resolveProtectStart(exist.getProtectStartDate(), cmd.getProtectStartDate(),
                FLAG_ON.equals(exist.getProtectFlag())));
        exist.setProtectExpireDate(cmd.getProtectExpireDate());
        exist.setNextFollowupTime(cmd.getNextFollowupTime());
        exist.setRemark(cmd.getRemark());
        validateEnums(exist);
        customerRepository.update(exist);
        // 20261103-chenweihua（BP-10）：资料变更落流水 —— 客户详情「操作日志」页签的数据源
        bizChangeLogApplicationService.recordFieldChanges(
                BIZ_TYPE, exist.getId(), exist.getCustomerName(), oldValues, customerSnapshot(exist));
        // 保护开关本身也是一次「资料变更」，单独记一条，页面上才看得出客户被保护/解保护
        if (!java.util.Objects.equals(beforeProtectFlag, exist.getProtectFlag())) {
            recordChangeLog(exist, CrmChangeTypeEnum.FIELD_CHANGE.getCode(), "protectFlag",
                    beforeProtectFlag, exist.getProtectFlag(), "客户保护开关变更");
        }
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
        // 20261103-chenweihua（BP-10）：删除前留一条流水 ——
        // 客户被彻底删除后归属记录页签就再也查不到它了，这条流水是唯一的痕迹。
        recordChangeLog(exist, CrmChangeTypeEnum.OTHER.getCode(), "customerName",
                exist.getCustomerName(), null, "客户被删除");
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
        // 20261103-chenweihua（BP-10）：改动前记下原归属 ——
        // 归属记录页签的「原来归属」列靠它
        Long beforeOwnerId = exist.getOwnerId();
        String beforeOwnerName = exist.getOwnerName();
        exist.setOwnerId(cmd.getOwnerId());
        exist.setOwnerName(cmd.getOwnerName());
        exist.setDeptId(cmd.getDeptId());
        exist.setDeptName(cmd.getDeptName());
        exist.setIsPublic(FLAG_OFF);
        // 20261103-chenweihua（BP-10）：从垃圾池里转走的客户就不再是垃圾客户了
        exist.setIsTrash(FLAG_OFF);
        customerRepository.update(exist);
        recordOwnership(exist, beforeOwnerId, beforeOwnerName,
                CrmOwnershipActionEnum.TRANSFER.getCode(), cmd.getReason());
        recordChangeLog(exist, CrmChangeTypeEnum.TRANSFER.getCode(), "ownerName",
                beforeOwnerName, exist.getOwnerName(), cmd.getReason());
        log.info("[CMR·客户] 客户转移 customerId={}, from={}, to={}, reason={}",
                id, beforeOwnerName, cmd.getOwnerName(), cmd.getReason());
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
        // 20261103-chenweihua（BP-10）：从垃圾池移回公海 —— 操作方式记「移出垃圾池」，
        // 「移入公海」和「移出垃圾池」是两件事，归属记录页签要能分开看。
        boolean fromTrash = FLAG_ON.equals(exist.getIsTrash());
        Long beforeOwnerId = exist.getOwnerId();
        String beforeOwnerName = exist.getOwnerName();
        exist.setIsPublic(FLAG_ON);
        exist.setIsTrash(FLAG_OFF);
        exist.setOwnerName(null);
        exist.setDeptId(null);
        exist.setDeptName(null);
        exist.setTeam(EMPTY_TEAM);
        customerRepository.update(exist);
        recordOwnership(exist, beforeOwnerId, beforeOwnerName,
                fromTrash ? CrmOwnershipActionEnum.RESTORE.getCode() : CrmOwnershipActionEnum.TO_PUBLIC.getCode(),
                cmd == null ? null : cmd.getReason());
        recordChangeLog(exist, CrmChangeTypeEnum.OWNER_CHANGE.getCode(), "ownerName",
                beforeOwnerName, null, cmd == null ? null : cmd.getReason());
        log.info("[CMR·客户] 客户移入公海 customerId={}, reason={}",
                id, cmd == null ? null : cmd.getReason());
    }

    /**
     * 移入垃圾客户池（BP-10）。
     *
     * <p>20261103-chenweihua（BP-10）：原型《客户流转与保护核心模型》
     * 「删除（删除至垃圾客户池）」与《业务规则》5「公海中超过 N 天未跟进客户
     * 定时转垃圾客户」都要求垃圾客户是一个独立的池。
     *
     * <p><b>归属保留</b>：客户进垃圾池后仍然记得它原来是谁的 ——
     * 归属记录页签的「原来归属」列与垃圾客户页的「前归属人」列都靠这个值；
     * 清掉归属就等于把「这条客户是怎么作废的」这条线索也一起扔了。
     *
     * <p>保护期内的客户不允许进垃圾池：保护期的语义是「这段时间内不准动它」。
     */
    @Transactional(rollbackFor = Exception.class)
    public void trash(Long id, CustomerToPublicCmd cmd) {
        FeCrmCustomer exist = requireExists(id);
        assertScope(exist);
        assertNotProtected(exist, "移入垃圾池");
        if (FLAG_ON.equals(exist.getIsTrash())) {
            throw new ServiceException("该客户已在垃圾客户池中");
        }
        Long beforeOwnerId = exist.getOwnerId();
        String beforeOwnerName = exist.getOwnerName();
        exist.setIsTrash(FLAG_ON);
        // 垃圾池与公海互斥：客户不能同时在两个池子里
        exist.setIsPublic(FLAG_OFF);
        customerRepository.update(exist);
        recordOwnership(exist, beforeOwnerId, beforeOwnerName,
                CrmOwnershipActionEnum.TRASH.getCode(), cmd == null ? null : cmd.getReason());
        recordChangeLog(exist, CrmChangeTypeEnum.TRASH.getCode(), "isTrash",
                FLAG_OFF, FLAG_ON, cmd == null ? "客户作废，移入垃圾客户池" : cmd.getReason());
        log.info("[CMR·客户] 客户移入垃圾池 customerId={}, reason={}",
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
        // 20261103-chenweihua（BP-10）：垃圾池也能领取 ——
        // 原型《客户流转与保护核心模型》把「领取垃圾客户」列为客户流入的一条正式路径。
        boolean fromPublic = FLAG_ON.equals(exist.getIsPublic());
        boolean fromTrash = FLAG_ON.equals(exist.getIsTrash());
        if (!fromPublic && !fromTrash) {
            throw new ServiceException("该客户不在公海或垃圾客户池中，无法领取");
        }
        Long userId = currentUserId();
        if (userId == null) {
            throw new ServiceException("未获取到当前登录用户，无法领取客户");
        }
        Long beforeOwnerId = exist.getOwnerId();
        String beforeOwnerName = exist.getOwnerName();
        exist.setOwnerId(userId);
        exist.setOwnerName(currentUserName());
        exist.setDeptId(currentDeptId());
        exist.setDeptName(currentDeptName());
        exist.setIsPublic(FLAG_OFF);
        exist.setIsTrash(FLAG_OFF);
        customerRepository.update(exist);
        recordOwnership(exist, beforeOwnerId, beforeOwnerName,
                CrmOwnershipActionEnum.CLAIM.getCode(), fromTrash ? "从垃圾客户池领取" : "从公海领取");
        recordChangeLog(exist, CrmChangeTypeEnum.OWNER_CHANGE.getCode(), "ownerName",
                beforeOwnerName, exist.getOwnerName(), fromTrash ? "从垃圾客户池领取" : "从公海领取");
        log.info("[CMR·客户] 客户领取 customerId={}, ownerId={}, fromTrash={}", id, userId, fromTrash);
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
        String beforeIsKey = exist.getIsKey();
        exist.setIsKey(CrmFlagSupport.toFlag(cmd.getIsKey()));
        customerRepository.update(exist);
        // 20261103-chenweihua（BP-10）：重点标记也是一次资料变更，操作日志页签要能看到
        recordChangeLog(exist, CrmChangeTypeEnum.FIELD_CHANGE.getCode(), "isKey",
                beforeIsKey, exist.getIsKey(), "重点客户标记变更");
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
            // 20261103-chenweihua（BP-10）：源客户被合并掉之前留一条归属流水 ——
            // 源客户随后就被逻辑删除了，这条流水是它「去了哪里」的唯一记录。
            recordOwnership(source, target.getOwnerId(), target.getOwnerName(),
                    source.getOwnerId(), source.getOwnerName(),
                    CrmOwnershipActionEnum.MERGE.getCode(), "已合并至客户「" + target.getCustomerName() + "」");
            recordChangeLog(source, CrmChangeTypeEnum.OTHER.getCode(), "customerName",
                    source.getCustomerName(), target.getCustomerName(),
                    "已合并至客户「" + target.getCustomerName() + "」");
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
        // 20261103-chenweihua（BP-10）：目标客户这边也留一条，页面上要能看出它合并了谁
        recordChangeLog(target, CrmChangeTypeEnum.OTHER.getCode(), "customerName",
                target.getCustomerName(), target.getCustomerName(),
                "合并了 " + cmd.getSourceIds().size() + " 个客户");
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
        // 20261103-chenweihua（BP-10）：批量编辑同样要落资料变更流水 ——
        // 逐个客户先拍快照，改完再拍一份，两份一比就是改了哪几项。
        Map<Long, Map<String, String>> snapshots = new LinkedHashMap<>();
        for (FeCrmCustomer entity : entities) {
            snapshots.put(entity.getId(), customerSnapshot(entity));
        }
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
                String beforeStatus = entity.getStatus();
                entity.setStatus(patch.getStatus());
                // 20261031-chenweihua：与整单更新同口径 —— 状态变成「已流失」时记流失时间
                applyLostTime(entity, beforeStatus);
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
        for (FeCrmCustomer entity : entities) {
            bizChangeLogApplicationService.recordFieldChanges(
                    BIZ_TYPE, entity.getId(), entity.getCustomerName(),
                    snapshots.get(entity.getId()), customerSnapshot(entity));
        }
    }

    /**
     * 客户字段快照。
     *
     * <p>20261103-chenweihua（BP-10）：操作日志的列是「字段名 / 旧字段值 / 新字段值」——
     * 要先把改动前的值拍一份快照，改完再拍一份，两份一比就是改了哪几项。
     *
     * <p><b>不纳入 taxNo / bankAccount</b>：流水会被导出、会被复制到多处，
     * 把税号与银行账号的「旧值 / 新值」写进流水等于把敏感信息复制到日志表里 ——
     * 日志的可见范围通常比客户详情更宽（导出文件谁都能下载）。
     * 客户详情里这两个字段照常显示，缺的只是「改过税号」这一条历史。
     */
    private Map<String, String> customerSnapshot(FeCrmCustomer customer) {
        Map<String, String> snapshot = new LinkedHashMap<>();
        snapshot.put("customerNo", customer.getCustomerNo());
        snapshot.put("customerName", customer.getCustomerName());
        snapshot.put("customerType", customer.getCustomerType());
        snapshot.put("source", customer.getSource());
        snapshot.put("level", customer.getLevel() == null ? null : String.valueOf(customer.getLevel()));
        snapshot.put("status", customer.getStatus());
        snapshot.put("industry", customer.getIndustry());
        snapshot.put("scale", customer.getScale());
        snapshot.put("province", customer.getProvince());
        snapshot.put("city", customer.getCity());
        snapshot.put("district", customer.getDistrict());
        snapshot.put("address", customer.getAddress());
        snapshot.put("website", customer.getWebsite());
        snapshot.put("legalPerson", customer.getLegalPerson());
        snapshot.put("registerCapital",
                customer.getRegisterCapital() == null ? null : customer.getRegisterCapital().toPlainString());
        snapshot.put("establishDate",
                customer.getEstablishDate() == null ? null : customer.getEstablishDate().toString());
        snapshot.put("isKey", customer.getIsKey());
        snapshot.put("protectFlag", customer.getProtectFlag());
        snapshot.put("protectExpireDate",
                customer.getProtectExpireDate() == null ? null : customer.getProtectExpireDate().toString());
        snapshot.put("nextFollowupTime",
                customer.getNextFollowupTime() == null ? null : customer.getNextFollowupTime().toString());
        snapshot.put("remark", customer.getRemark());
        return snapshot;
    }

    /**
     * 落一条归属变更流水。
     *
     * <p>20261103-chenweihua（BP-10）：归属记录页签的「目前归属 / 原来归属」两列
     * 一次归属变更记一行 —— 拆成两行就成了「变更前 / 变更后」，读起来是另一张表。
     */
    private void recordOwnership(FeCrmCustomer customer, Long previousOwnerId, String previousOwnerName,
                                 String actionType, String reason) {
        recordOwnership(customer, customer.getOwnerId(), customer.getOwnerName(),
                previousOwnerId, previousOwnerName, actionType, reason);
    }

    /** 落一条归属变更流水（归属人与原归属人显式指定，用于被合并的源客户） */
    private void recordOwnership(FeCrmCustomer customer, Long ownerId, String ownerName,
                                 Long previousOwnerId, String previousOwnerName,
                                 String actionType, String reason) {
        CustomerOwnershipCmd cmd = new CustomerOwnershipCmd();
        cmd.setCustomerId(customer.getId());
        cmd.setCustomerName(customer.getCustomerName());
        cmd.setCustomerType(customer.getCustomerType());
        cmd.setCustomerStatus(customer.getStatus());
        cmd.setIndustry(customer.getIndustry());
        cmd.setOwnerId(ownerId);
        cmd.setOwnerName(ownerName);
        cmd.setPreviousOwnerId(previousOwnerId);
        cmd.setPreviousOwnerName(previousOwnerName);
        cmd.setIsPublic(customer.getIsPublic());
        cmd.setProtectStart(customer.getProtectStartDate());
        cmd.setProtectEnd(customer.getProtectExpireDate());
        cmd.setActionType(actionType);
        cmd.setReason(reason);
        customerOwnershipApplicationService.record(cmd);
    }

    /** 落一条操作日志流水（客户域的 biz_type 固定是 customer） */
    private void recordChangeLog(FeCrmCustomer customer, String changeType, String field,
                                 String oldValue, String newValue, String reason) {
        BizChangeLogCmd cmd = new BizChangeLogCmd();
        cmd.setBizType(BIZ_TYPE);
        cmd.setBizId(customer.getId());
        cmd.setBizName(customer.getCustomerName());
        cmd.setChangeType(changeType);
        cmd.setChangeField(field);
        cmd.setOldValue(oldValue);
        cmd.setNewValue(newValue);
        cmd.setReason(reason);
        bizChangeLogApplicationService.record(cmd);
    }

    /**
     * 保护期起始日的落定口径。
     *
     * <p>20261103-chenweihua（BP-10）：
     * <ul>
     *   <li>关闭保护 → 清空（保护期没了，还留着起始日会让人以为保护期在进行中）；</li>
     *   <li>开启保护且之前就在保护 → 沿用原起始日（保护期是连续的一段，不能每改一次资料就重新计时）；</li>
     *   <li>开启保护且之前没保护 → 默认今天（客户端显式传了以客户端为准）。</li>
     * </ul>
     */
    private LocalDate resolveProtectStart(LocalDate before, LocalDate requested, boolean protectOn) {
        if (!protectOn) {
            return null;
        }
        if (requested != null) {
            return requested;
        }
        return before != null ? before : LocalDate.now();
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
     *
     * <p>20261026-chenweihua：公海中的客户还可能被他人领取，删掉等于替别人做了决定；
     * 只有已流失的垃圾客户属于「没有主人、留着也没用」的存量。
     *
     * <p>20261103-chenweihua（BP-10）：垃圾客户的口径扩成两个来源 ——
     * 「状态=已流失」（业务上已经没戏了）与「已移入垃圾客户池」（人为作废）。
     * 两者都是「留着也没用」的存量；只有「活跃」的客户被删掉才会抹掉整条业务链。
     */
    private void assertDeletableScope(FeCrmCustomer customer) {
        boolean lost = CustomerStatusEnum.LOST.getCode().equals(customer.getStatus());
        boolean trashed = FLAG_ON.equals(customer.getIsTrash());
        if (!lost && !trashed) {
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

    /**
     * 维护流失时间。
     *
     * <p>20261031-chenweihua：状态变成「已流失」的那一刻记下流失时间；
     * 从「已流失」改回其它状态时清掉 —— 客户已经回来了，留着旧时间会让统计继续把它算成流失。
     *
     * <p>历史已流失的客户这一项是 null（无可靠来源），统计时不算进任何月份的流失数。
     *
     * @param entity       客户实体（就地改写）
     * @param beforeStatus 改状态之前的旧状态
     */
    private void applyLostTime(FeCrmCustomer entity, String beforeStatus) {
        String status = entity.getStatus();
        if (CustomerStatusEnum.LOST.getCode().equals(status)) {
            if (!CustomerStatusEnum.LOST.getCode().equals(beforeStatus)) {
                entity.setLostTime(LocalDateTime.now());
            }
            return;
        }
        if (CustomerStatusEnum.LOST.getCode().equals(beforeStatus)) {
            entity.setLostTime(null);
        }
    }

    /** 枚举取值白名单校验：写入前拦掉契约外的 code，避免库里出现前端无法渲染的脏值 */
    private void validateEnums(FeCrmCustomer entity) {        if (entity.getCustomerType() != null && CustomerTypeEnum.ofCode(entity.getCustomerType()) == null) {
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
        // 20261103-chenweihua（BP-10）：垃圾客户页查的是**共享池**，
        // 不做归属收敛 —— 与公海口径一致（公海客户的 owner_id 本就无意义）。
        // 收敛了垃圾池，客户就没人领得走，原型里「领取垃圾客户」这条流入路径直接作废。
        if (Boolean.TRUE.equals(query.getIsTrash())) {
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
        // 20261103-chenweihua（BP-10）：垃圾客户池是**共享池**，与公海一样对所有人可见可操作 ——
        // 垃圾客户页查的是全池（applyOwnerScope 对 isTrash 不做归属收敛），
        // 若这里还按归属拦，就会出现「列表里看得到、点进去 403」的口径分裂
        // （这正是 CrmScopeGuard 注释里说的那个坑）。
        if (customer != null && FLAG_ON.equals(customer.getIsTrash())) {
            return;
        }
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
        List<FeCrmCustomer> rows = customerRepository.selectByIds(ids);
        if (rows.isEmpty()) {
            throw new ServiceException("选中的记录不存在或已删除");
        }
        for (FeCrmCustomer row : rows) {
            assertScope(row);
        }
        return customerRepository.updateTopFlag(ids, CrmFlagSupport.toFlag(top));
    }


}

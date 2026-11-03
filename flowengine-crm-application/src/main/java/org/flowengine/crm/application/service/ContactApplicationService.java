package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.BizChangeLogCmd;
import org.flowengine.crm.application.cmd.ContactCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmBizChangeLog;
import org.flowengine.crm.domain.entity.FeCrmContact;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.enums.CrmChangeTypeEnum;
import org.flowengine.crm.domain.support.CrmFlagSupport;
import org.flowengine.crm.domain.query.BizChangeLogQuery;
import org.flowengine.crm.domain.query.ContactQuery;
import org.flowengine.crm.domain.repository.FeCrmContactRepository;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 联系人应用服务（契约 §4.2）。
 * 20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 §1.1：出现任何 *Mapper 字段即违规）。
 *
 * <p><b>客户名在写入时就冗余落库</b>：联系人列表要显示客户名，
 * 若列表里逐条回查 fe_crm_customer 就是典型 N+1。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmContactApplicationService")
@RequiredArgsConstructor
public class ContactApplicationService {

    private final FeCrmContactRepository contactRepository;

    private final FeCrmCustomerRepository customerRepository;

    /**
     * 业务变更流水（20261102-chenweihua，BP-12）。
     *
     * <p>联系人详情的「联系人动态」要能显示资料变更 / 归属变更，
     * 与跟进混在一条时间线上。
     */
    private final CrmBizChangeLogApplicationService bizChangeLogApplicationService;

    /** 业务变更流水里的业务对象类型（BP-12） */
    private static final String BIZ_TYPE = "contact";

    /** 分页上限：防止 pageSize 传成十万把整表拉进内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定 pageSize 时的默认条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** /list 接口的条数上限：下拉选择场景不需要更多 */
    private static final int MAX_LIST_SIZE = 500;

    private static final String FLAG_ON = "1";
    private static final String FLAG_OFF = "0";

    /**
     * 联系人分页。
     *
     * <p>20261026-chenweihua：按客户查看（传了 customerId）时不收敛归属 ——
     * 客户详情页要展示该客户下的全部联系人，按归属收敛会把别人录入的联系人藏掉；
     * 其余场景收敛到当前登录人，符合契约 §2.2 的「我的联系人」口径。
     */
    public PageResult<FeCrmContact> page(int pageNum, int pageSize, ContactQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        applyOwnerScope(query);
        return contactRepository.selectPage(num, size, query);
    }

    /** 联系人列表（下拉选择用），条数受上限约束 */
    public List<FeCrmContact> list(ContactQuery query) {
        applyOwnerScope(query);
        List<FeCrmContact> result = contactRepository.selectList(query);
        return result.size() > MAX_LIST_SIZE ? result.subList(0, MAX_LIST_SIZE) : result;
    }

    /** 联系人详情，不存在抛业务异常 */
    public FeCrmContact detail(Long id) {
        return requireExists(id);
    }

    /**
     * 联系人操作日志（BP-12）。
     *
     * <p>联系人详情的「联系人动态」要把跟进与资料变更混在一条时间线上，
     * 这里就是资料变更那一半的数据源。
     *
     * @param id        联系人主键
     * @param pageNum   页码
     * @param pageSize  每页条数
     * @param timeStart 变更时间下界（含），可空
     * @param timeEnd   变更时间上界（含），可空
     * @return 流水分页
     */
    public PageResult<FeCrmBizChangeLog> opLog(Long id, int pageNum, int pageSize,
                                                LocalDateTime timeStart, LocalDateTime timeEnd) {
        requireExists(id);
        BizChangeLogQuery query = new BizChangeLogQuery()
                .setBizType(BIZ_TYPE)
                .setBizId(id)
                .setTimeStart(timeStart)
                .setTimeEnd(timeEnd);
        return bizChangeLogApplicationService.page(pageNum, pageSize, query);
    }

    /** 新增联系人 */
    @Transactional(rollbackFor = Exception.class)
    public Long create(ContactCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("联系人信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getContactName())) {
            throw new ServiceException("联系人姓名不能为空");
        }
        assertPhoneUnique(cmd.getPhone(), null);
        assertEmailUnique(cmd.getEmail(), null);
        assertWechatUnique(cmd.getWechat(), null);
        FeCrmContact entity = new FeCrmContact();
        entity.setContactNo(cmd.getContactNo());
        entity.setContactName(cmd.getContactName());
        entity.setGender(cmd.getGender());
        entity.setBirthday(cmd.getBirthday());
        entity.setPosition(cmd.getPosition());
        entity.setRole(cmd.getRole());
        entity.setPhone(cmd.getPhone());
        entity.setWechat(cmd.getWechat());
        entity.setEmail(cmd.getEmail());
        // 20261102-chenweihua（BP-12）：固定电话 / 传真 / QQ / 所在地区 / 详细地址 / 下次跟进
        entity.setTel(cmd.getTel());
        entity.setFax(cmd.getFax());
        entity.setQq(cmd.getQq());
        entity.setRegion(cmd.getRegion());
        entity.setAddress(cmd.getAddress());
        entity.setNextFollowupTime(cmd.getNextFollowupTime());
        entity.setCustomerId(cmd.getCustomerId());
        entity.setCustomerName(cmd.getCustomerName());
        entity.setIsKey(CrmFlagSupport.toFlag(cmd.getIsKey(), FLAG_OFF));
        entity.setOwnerId(cmd.getOwnerId() == null ? currentUserId() : cmd.getOwnerId());
        entity.setOwnerName(StringUtils.isBlank(cmd.getOwnerName()) ? currentUserName() : cmd.getOwnerName());
        entity.setDeptId(cmd.getDeptId() == null ? currentDeptId() : cmd.getDeptId());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        // 冗余客户名以客户主数据为准：客户改名后联系人列表不应留着旧名字
        FeCrmCustomer customer = requireCustomerIfPresent(cmd.getCustomerId());
        if (customer != null) {
            entity.setCustomerName(customer.getCustomerName());
        }
        validateFlags(entity);
        Long contactId = contactRepository.insert(entity);
        recordCreate(entity);
        return contactId;
    }

    /** 修改联系人 */
    @Transactional(rollbackFor = Exception.class)
    public void update(ContactCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("联系人 id 不能为空");
        }
        FeCrmContact exist = requireExists(cmd.getId());
        if (StringUtils.isBlank(cmd.getContactName())) {
            throw new ServiceException("联系人姓名不能为空");
        }
        assertPhoneUnique(cmd.getPhone(), cmd.getId());
        assertEmailUnique(cmd.getEmail(), cmd.getId());
        assertWechatUnique(cmd.getWechat(), cmd.getId());
        // 20261102-chenweihua（BP-12）：改动前先拍一份快照 —— 操作日志的「旧字段值」列要靠它
        Map<String, String> oldValues = contactSnapshot(exist);
        exist.setContactNo(cmd.getContactNo());
        exist.setContactName(cmd.getContactName());
        exist.setGender(cmd.getGender());
        exist.setBirthday(cmd.getBirthday());
        exist.setPosition(cmd.getPosition());
        exist.setRole(cmd.getRole());
        exist.setPhone(cmd.getPhone());
        exist.setWechat(cmd.getWechat());
        exist.setEmail(cmd.getEmail());
        exist.setTel(cmd.getTel());
        exist.setFax(cmd.getFax());
        exist.setQq(cmd.getQq());
        exist.setRegion(cmd.getRegion());
        exist.setAddress(cmd.getAddress());
        exist.setNextFollowupTime(cmd.getNextFollowupTime());
        exist.setCustomerId(cmd.getCustomerId());
        exist.setCustomerName(cmd.getCustomerName());
        exist.setIsKey(CrmFlagSupport.toFlag(cmd.getIsKey(), exist.getIsKey()));
        exist.setRemark(cmd.getRemark());
        FeCrmCustomer customer = requireCustomerIfPresent(cmd.getCustomerId());
        if (customer != null) {
            exist.setCustomerName(customer.getCustomerName());
        }
        validateFlags(exist);
        contactRepository.update(exist);
        bizChangeLogApplicationService.recordFieldChanges(
                BIZ_TYPE, exist.getId(), exist.getContactName(), oldValues, contactSnapshot(exist));
    }

    /** 逻辑删除联系人 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        requireExists(id);
        contactRepository.deleteById(id);
    }

    /**
     * 联系人字段快照。
     *
     * <p>20261102-chenweihua（BP-12）：操作日志的列是「字段名 / 旧字段值 / 新字段值」——
     * 要先把改动前的值拍一份快照，改完再拍一份，两份一比就是改了哪几项。
     */
    private Map<String, String> contactSnapshot(FeCrmContact contact) {
        Map<String, String> snapshot = new LinkedHashMap<>();
        snapshot.put("contactName", contact.getContactName());
        snapshot.put("gender", contact.getGender());
        snapshot.put("birthday", contact.getBirthday() == null ? null : contact.getBirthday().toString());
        snapshot.put("position", contact.getPosition());
        snapshot.put("role", contact.getRole());
        snapshot.put("phone", contact.getPhone());
        snapshot.put("wechat", contact.getWechat());
        snapshot.put("email", contact.getEmail());
        snapshot.put("tel", contact.getTel());
        snapshot.put("fax", contact.getFax());
        snapshot.put("qq", contact.getQq());
        snapshot.put("region", contact.getRegion());
        snapshot.put("address", contact.getAddress());
        snapshot.put("customerName", contact.getCustomerName());
        snapshot.put("ownerName", contact.getOwnerName());
        snapshot.put("nextFollowupTime",
                contact.getNextFollowupTime() == null ? null : contact.getNextFollowupTime().toString());
        snapshot.put("remark", contact.getRemark());
        return snapshot;
    }

    /** 新建联系人落一条「新建」流水 */
    private void recordCreate(FeCrmContact contact) {
        BizChangeLogCmd cmd = new BizChangeLogCmd();
        cmd.setBizType(BIZ_TYPE);
        cmd.setBizId(contact.getId());
        cmd.setBizName(contact.getContactName());
        cmd.setChangeType(CrmChangeTypeEnum.CREATE.getCode());
        cmd.setNewValue(contact.getContactName());
        bizChangeLogApplicationService.record(cmd);
    }

    /**
     * 客户存在性校验：传了 customerId 就必须指向真实存在的客户。
     * 20261026-chenweihua：不校验的话，指向已删除客户的联系人会变成查不出主人的孤儿记录。
     *
     * @param customerId 客户主键，可为空（表示尚未归属客户）
     * @return 客户实体；customerId 为空时返回 null
     */
    private FeCrmCustomer requireCustomerIfPresent(Long customerId) {
        if (customerId == null) {
            return null;
        }
        FeCrmCustomer customer = customerRepository.selectById(customerId);
        if (customer == null) {
            throw new ServiceException("所属客户不存在或已删除");
        }
        return customer;
    }

    /**
     * 手机号唯一性校验。
     * 20261026-chenweihua：一个手机号对应多个联系人时，打过去不知道该找谁，
     * 同一自然人还会被重复挂到不同客户名下；排除自身是让只改其它字段的编辑不被自己挡住。
     */
    private void assertPhoneUnique(String phone, Long excludeId) {
        if (StringUtils.isBlank(phone)) {
            return;
        }
        if (contactRepository.countByPhone(phone, excludeId) > 0) {
            throw new ServiceException("手机号「" + phone + "」已存在，请换一个");
        }
    }

    /**
     * 邮箱唯一性校验。
     * 20261026-chenweihua：邮箱是跨客户识别同一自然人的唯一线索，重复即重复建档。
     */
    private void assertEmailUnique(String email, Long excludeId) {
        if (StringUtils.isBlank(email)) {
            return;
        }
        if (contactRepository.countByEmail(email, excludeId) > 0) {
            throw new ServiceException("邮箱「" + email + "」已存在，请换一个");
        }
    }

    /**
     * 微信号唯一性校验。
     * 20261026-chenweihua：微信号在部分行业是首选联系方式，重复同样意味着重复建档。
     */
    private void assertWechatUnique(String wechat, Long excludeId) {
        if (StringUtils.isBlank(wechat)) {
            return;
        }
        if (contactRepository.countByWechat(wechat, excludeId) > 0) {
            throw new ServiceException("微信号「" + wechat + "」已存在，请换一个");
        }
    }

    /** 枚举取值白名单校验：写入前拦掉契约外的 code */
    private void validateFlags(FeCrmContact entity) {
        if (entity.getIsKey() != null
                && !FLAG_ON.equals(entity.getIsKey()) && !FLAG_OFF.equals(entity.getIsKey())) {
            throw new ServiceException("关键联系人标记只能是 0 或 1");
        }
    }

        /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径统一交给 {@link CrmDataScopeResolver} 解析 ——
     * 各域各写一遍必然分叉（客户域收敛了、订单域没收敛），
     * 分叉在界面上表现为「某些页面看得到别人的数据、某些看不到」，极难定位。
     */
    private void applyOwnerScope(ContactQuery query) {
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
                true,
                query.getCustomerId() != null);
    }

    private FeCrmContact requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("联系人 id 不能为空");
        }
        FeCrmContact exist = contactRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("联系人不存在或已删除");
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
}

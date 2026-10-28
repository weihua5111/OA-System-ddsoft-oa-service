package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CustomerCareCmd;
import org.flowengine.crm.application.cmd.CustomerCareHandleCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCustomerCare;
import org.flowengine.crm.domain.enums.CustomerCareStatusEnum;
import org.flowengine.crm.domain.enums.CustomerCareTypeEnum;
import org.flowengine.crm.domain.query.CustomerCareQuery;
import org.flowengine.crm.domain.repository.FeCrmCustomerCareRepository;
import org.flowengine.crm.domain.support.CrmCareExpiry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 客户关怀应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>过期是查询期算出来的，不落库</b>：库里存的是未处理，
 * 「生日落在本月且今天已过生日」由仓储层翻译成过滤条件、由本层翻译成出参状态，
 * 两边用同一个判定口径（领域层的 CrmCareExpiry），否则会出现「筛出来的和显示的对不上」。
 *
 * <p><b>列表不按登录人收敛</b>：本表没有归属人列（见 CustomerCareQuery 的说明），
 * 无法按「谁负责这条关怀」过滤；按创建人收敛又会把别人录入、自己该处理的提醒藏掉，
 * 所以这里不过滤 —— 要真正按人收敛，得先给表补归属列。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmCustomerCareApplicationService")
@RequiredArgsConstructor
public class CustomerCareApplicationService {

    private final FeCrmCustomerCareRepository customerCareRepository;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /**
     * 允许的状态流转。
     * 20261026-chenweihua：未处理 → 已处理/已忽略；已处理可以撤销回未处理（送错了要能改回来）；
     * 已忽略与已过期都是终态 —— 已忽略说明这次提醒明确不送，再送一次是骚扰客户；
     * 已过期说明生日已经过了，再补处理没有意义。
     */
    private static final Map<CustomerCareStatusEnum, Set<CustomerCareStatusEnum>> ALLOWED_TRANSITIONS =
            new EnumMap<>(CustomerCareStatusEnum.class);

    static {
        ALLOWED_TRANSITIONS.put(CustomerCareStatusEnum.UNHANDLED,
                EnumSet.of(CustomerCareStatusEnum.HANDLED, CustomerCareStatusEnum.IGNORED));
        ALLOWED_TRANSITIONS.put(CustomerCareStatusEnum.HANDLED,
                EnumSet.of(CustomerCareStatusEnum.UNHANDLED));
        ALLOWED_TRANSITIONS.put(CustomerCareStatusEnum.IGNORED, EnumSet.noneOf(CustomerCareStatusEnum.class));
        ALLOWED_TRANSITIONS.put(CustomerCareStatusEnum.EXPIRED, EnumSet.noneOf(CustomerCareStatusEnum.class));
    }

    /** 分页查客户关怀 */
    public PageResult<FeCrmCustomerCare> page(int pageNum, int pageSize, CustomerCareQuery query) {
        PageResult<FeCrmCustomerCare> result = customerCareRepository.selectPage(
                normalizePageNum(pageNum), normalizePageSize(pageSize), query);
        markExpired(result.getRows());
        return result;
    }

    /** 查客户关怀列表（下拉选择用） */
    public List<FeCrmCustomerCare> list(CustomerCareQuery query) {
        List<FeCrmCustomerCare> rows = customerCareRepository.selectList(query);
        markExpired(rows);
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    /** 客户关怀详情 */
    public FeCrmCustomerCare detail(Long id) {
        FeCrmCustomerCare care = requireExists(id);
        markExpired(List.of(care));
        return care;
    }

    /**
     * 新建客户关怀。
     * 20261026-chenweihua：状态一律从「未处理」起步，处理信息留空 ——
     * 前端传了「已处理」也一律忽略，处理只能经处理动作发生，否则处理过没处理过在账上分不出来。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(CustomerCareCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("客户关怀信息不能为空");
        }
        if (cmd.getCustomerId() == null) {
            throw new ServiceException("客户不能为空");
        }
        String careType = normalizeCareType(cmd.getCareType());
        FeCrmCustomerCare care = new FeCrmCustomerCare();
        care.setCustomerId(cmd.getCustomerId());
        care.setCustomerName(cmd.getCustomerName());
        care.setContactId(cmd.getContactId());
        care.setContactName(cmd.getContactName());
        care.setBirthday(cmd.getBirthday());
        care.setCareType(careType);
        care.setStatus(CustomerCareStatusEnum.UNHANDLED.getCode());
        care.setWishContent(cmd.getWishContent());
        care.setSendChannel(cmd.getSendChannel());
        care.setRemark(cmd.getRemark());
        fillAuditFields(care);
        customerCareRepository.insert(care);
        return care.getId();
    }

    /**
     * 修改客户关怀。
     * 20261026-chenweihua：状态与处理三列不采信前端传值 ——
     * 状态只能经处理动作流转，处理信息也只能由那个动作写入。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(CustomerCareCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("客户关怀 id 不能为空");
        }
        FeCrmCustomerCare care = requireExists(cmd.getId());
        if (cmd.getCustomerId() != null) {
            care.setCustomerId(cmd.getCustomerId());
        }
        if (cmd.getCustomerName() != null) {
            care.setCustomerName(cmd.getCustomerName());
        }
        if (cmd.getContactId() != null) {
            care.setContactId(cmd.getContactId());
        }
        if (cmd.getContactName() != null) {
            care.setContactName(cmd.getContactName());
        }
        if (cmd.getBirthday() != null) {
            care.setBirthday(cmd.getBirthday());
        }
        if (StringUtils.isNotBlank(cmd.getCareType())) {
            care.setCareType(normalizeCareType(cmd.getCareType()));
        }
        if (cmd.getWishContent() != null) {
            care.setWishContent(cmd.getWishContent());
        }
        if (cmd.getSendChannel() != null) {
            care.setSendChannel(cmd.getSendChannel());
        }
        if (cmd.getRemark() != null) {
            care.setRemark(cmd.getRemark());
        }
        care.setUpdateBy(currentUserId());
        customerCareRepository.update(care);
    }

    /** 逻辑删除客户关怀 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        requireExists(id);
        customerCareRepository.deleteById(id);
    }

    /**
     * 处理客户关怀。
     * 20261026-chenweihua：处理动作一次性把「谁在什么时候处理了、祝福语是什么、走哪个渠道」写全 ——
     * 只改状态不写处理人，事后就分不出这条提醒到底是谁送的；
     * 撤销处理要把处理痕迹一起清掉，否则状态写着未处理、处理人却还挂着，界面上自相矛盾。
     *
     * @param id  客户关怀 id
     * @param cmd 处理结果
     */
    @Transactional(rollbackFor = Exception.class)
    public void handle(Long id, CustomerCareHandleCmd cmd) {
        if (cmd == null || StringUtils.isBlank(cmd.getStatus())) {
            throw new ServiceException("处理状态不能为空");
        }
        FeCrmCustomerCare care = requireExists(id);
        CustomerCareStatusEnum current = CustomerCareStatusEnum.ofCode(care.getStatus());
        if (current == null) {
            throw new ServiceException("客户关怀当前状态非法：" + care.getStatus());
        }
        CustomerCareStatusEnum target = CustomerCareStatusEnum.ofCode(cmd.getStatus());
        if (target == null) {
            throw new ServiceException("处理状态取值非法：" + cmd.getStatus());
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(current, EnumSet.noneOf(CustomerCareStatusEnum.class)).contains(target)) {
            throw new ServiceException("客户关怀当前状态「" + current.getLabel() + "」不能变更为「" + target.getLabel() + "」");
        }
        if (target == CustomerCareStatusEnum.HANDLED || target == CustomerCareStatusEnum.IGNORED) {
            care.setHandleTime(LocalDateTime.now());
            care.setHandleUserId(currentUserId());
            care.setHandleUserName(currentUserName());
        } else {
            // 撤销：处理痕迹一并清空，状态与处理信息必须自洽
            care.setHandleTime(null);
            care.setHandleUserId(null);
            care.setHandleUserName(null);
        }
        if (cmd.getWishContent() != null) {
            care.setWishContent(cmd.getWishContent());
        }
        if (cmd.getSendChannel() != null) {
            care.setSendChannel(cmd.getSendChannel());
        }
        care.setStatus(target.getCode());
        care.setUpdateBy(currentUserId());
        customerCareRepository.update(care);
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmCustomerCare requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("客户关怀 id 不能为空");
        }
        FeCrmCustomerCare care = customerCareRepository.selectById(id);
        if (care == null) {
            throw new ServiceException("客户关怀不存在或已删除");
        }
        return care;
    }

    /**
     * 出参状态补上「已过期」。
     * 20261026-chenweihua：库里没有过期这一列值（过期是查询期算出来的），
     * 所以出参要在这里补上，否则前端拿到的是未处理，
     * 而这条记录其实已经过了生日 —— 列表页的状态标签会骗人。
     */
    private void markExpired(List<FeCrmCustomerCare> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        LocalDate today = LocalDate.now();
        for (FeCrmCustomerCare care : rows) {
            if (CustomerCareStatusEnum.UNHANDLED.getCode().equals(care.getStatus())
                    && CrmCareExpiry.isExpiredCandidate(care.getCareType(), care.getBirthday(), today)) {
                care.setStatus(CustomerCareStatusEnum.EXPIRED.getCode());
            }
        }
    }

    /** 关怀类型取值校验：留空取生日 */
    private String normalizeCareType(String value) {
        if (StringUtils.isBlank(value)) {
            return CustomerCareTypeEnum.BIRTHDAY.getCode();
        }
        CustomerCareTypeEnum careType = CustomerCareTypeEnum.ofCode(value);
        if (careType == null) {
            throw new ServiceException("关怀类型取值非法：" + value);
        }
        return careType.getCode();
    }

    /** 落库前的审计字段 */
    private void fillAuditFields(FeCrmCustomerCare care) {
        Long current = currentUserId();
        care.setCreateBy(current);
        care.setUpdateBy(current);
        care.setDelFlag("0");
        care.setVersion(0);
    }

    /** 当前登录人 id，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人展示名，取不到返回 null */
    private String currentUserName() {
        try {
            String nickname = LoginHelper.getNickName();
            return StringUtils.isBlank(nickname) ? LoginHelper.getUsername() : nickname;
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

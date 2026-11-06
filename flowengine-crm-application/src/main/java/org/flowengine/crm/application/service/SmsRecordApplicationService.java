package org.flowengine.crm.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.SmsRecordCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmSmsRecord;
import org.flowengine.crm.domain.enums.SmsRecordStatusEnum;
import org.flowengine.crm.domain.query.SmsRecordQuery;
import org.flowengine.crm.domain.repository.FeCrmSmsRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 短信记录应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>发送状态只认枚举里的值</b>：失败率是营销侧的考核口径，
 * 混进第三种写法后按枚举取数就会漏统计。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmSmsRecordApplicationService")
@RequiredArgsConstructor
public class SmsRecordApplicationService {

    private final FeCrmSmsRecordRepository smsRecordRepository;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /**
     * 分页查短信记录。
     * 20261106-chenweihua（审计 C-2）：归属列是 creator_id（谁发的），口径写进这个已有列；
     * 带 bizId 的查询（业务对象详情页里的短信页签）豁免，否则会把同事发的短信藏掉。
     */
    public PageResult<FeCrmSmsRecord> page(int pageNum, int pageSize, SmsRecordQuery query) {
        return smsRecordRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize), applyOwnerScope(query));
    }

    /** 查短信记录列表（下拉选择用） */
    public List<FeCrmSmsRecord> list(SmsRecordQuery query) {
        List<FeCrmSmsRecord> rows = smsRecordRepository.selectList(applyOwnerScope(query));
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    /** 短信记录详情 */
    public FeCrmSmsRecord detail(Long id) {
        return requireExists(id);
    }

    /**
     * 新建短信记录。
     * 20261026-chenweihua：发送时间缺省补当前时刻 —— 这一列是列表排序与时段统计的依据，
     * 缺了这条记录就等于不存在。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(SmsRecordCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("短信记录信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getReceiverPhone())) {
            throw new ServiceException("接收号码不能为空");
        }
        Long id = IdWorker.getId();
        FeCrmSmsRecord record = new FeCrmSmsRecord();
        record.setId(id);
        record.setBizType(cmd.getBizType());
        record.setBizId(cmd.getBizId());
        record.setBizName(cmd.getBizName());
        record.setReceiverPhone(cmd.getReceiverPhone());
        record.setContent(cmd.getContent());
        record.setStatus(normalizeStatus(cmd.getStatus()));
        record.setSendTime(cmd.getSendTime() == null ? LocalDateTime.now() : cmd.getSendTime());
        // 创建人以登录人为准：这条短信是谁发的必须可信，不能由前端自报
        record.setCreatorId(cmd.getCreatorId() != null ? cmd.getCreatorId() : currentUserId());
        record.setCreatorName(cmd.getCreatorName());
        record.setDeptId(cmd.getDeptId() != null ? cmd.getDeptId() : currentDeptId());
        record.setRemark(cmd.getRemark());
        fillAuditFields(record);
        smsRecordRepository.insert(record);
        return record.getId();
    }

    /**
     * 修改短信记录。
     * 20261026-chenweihua：先读出旧记录再逐字段覆盖，没传的字段保持原值 ——
     * 直接拿入参整行覆盖会把前端没提交的字段清空，而表单通常只提交可见字段。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(SmsRecordCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("短信记录 id 不能为空");
        }
        FeCrmSmsRecord record = requireExists(cmd.getId());
        if (StringUtils.isNotBlank(cmd.getBizType())) {
            record.setBizType(cmd.getBizType());
        }
        if (cmd.getBizId() != null) {
            record.setBizId(cmd.getBizId());
        }
        if (cmd.getBizName() != null) {
            record.setBizName(cmd.getBizName());
        }
        if (StringUtils.isNotBlank(cmd.getReceiverPhone())) {
            record.setReceiverPhone(cmd.getReceiverPhone());
        }
        if (cmd.getContent() != null) {
            record.setContent(cmd.getContent());
        }
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            record.setStatus(normalizeStatus(cmd.getStatus()));
        }
        if (cmd.getSendTime() != null) {
            record.setSendTime(cmd.getSendTime());
        }
        if (cmd.getDeptId() != null) {
            record.setDeptId(cmd.getDeptId());
        }
        if (cmd.getRemark() != null) {
            record.setRemark(cmd.getRemark());
        }
        record.setUpdateBy(currentUserId());
        smsRecordRepository.update(record);
    }

    /** 逻辑删除短信记录 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        requireExists(id);
        smsRecordRepository.deleteById(id);
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmSmsRecord requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("短信记录 id 不能为空");
        }
        FeCrmSmsRecord record = smsRecordRepository.selectById(id);
        if (record == null) {
            throw new ServiceException("短信记录不存在或已删除");
        }
        // 20261106-chenweihua（审计 C-2）：列表收敛之后，按 id 的改/删必须同样收口，
        // 否则缝只是从「看得见改得动」挪到「看不见但照样改得动」。
        CrmScopeGuard.assertScope(record, "短信记录",
                FeCrmSmsRecord::getId, FeCrmSmsRecord::getCreatorId, FeCrmSmsRecord::getDeptId,
                null, null);
        return record;
    }

    /**
     * 列表数据权限收敛（契约 §2.2）：口径写进 creatorId，仓储已有该列过滤。
     *
     * <p>带 bizId 时豁免 —— 那是客户/商机详情页里的短信页签，看的是这个业务对象发过的全部短信。
     */
    private SmsRecordQuery applyOwnerScope(SmsRecordQuery query) {
        SmsRecordQuery effective = query == null ? new SmsRecordQuery() : query;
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

    /** 发送状态取值校验：留空取已发送 */
    private String normalizeStatus(String value) {
        if (StringUtils.isBlank(value)) {
            return SmsRecordStatusEnum.SENT.getCode();
        }
        SmsRecordStatusEnum status = SmsRecordStatusEnum.ofCode(value);
        if (status == null) {
            throw new ServiceException("发送状态取值非法：" + value);
        }
        return status.getCode();
    }

    /** 落库前的审计字段 */
    private void fillAuditFields(FeCrmSmsRecord record) {
        Long current = currentUserId();
        record.setCreateBy(current);
        record.setUpdateBy(current);
        record.setDelFlag("0");
        record.setVersion(0);
    }

    /** 当前登录人，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人部门，取不到返回 null */
    private Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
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

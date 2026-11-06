package org.flowengine.crm.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CallRecordCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCallRecord;
import org.flowengine.crm.domain.enums.CallRecordDirectionEnum;
import org.flowengine.crm.domain.enums.CallRecordStatusEnum;
import org.flowengine.crm.domain.query.CallRecordQuery;
import org.flowengine.crm.domain.repository.FeCrmCallRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 通话记录应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>方向与接通状态只认枚举里的值</b>：这两列是「有效通话量」统计的过滤条件，
 * 混进第三种写法后按枚举取数就会漏统计。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmCallRecordApplicationService")
@RequiredArgsConstructor
public class CallRecordApplicationService {

    private final FeCrmCallRecordRepository callRecordRepository;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 通话编号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String CALL_NO_PREFIX = "CALL";

    /**
     * 分页查通话记录。
     * 20261106-chenweihua（审计 C-2）：归属列是 caller_id（主叫人），口径此前整域没接，
     * 带 bizId 的查询（业务对象详情页里的通话页签）豁免收敛，否则会把同事打的电话藏掉。
     */
    public PageResult<FeCrmCallRecord> page(int pageNum, int pageSize, CallRecordQuery query) {
        return callRecordRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize), applyOwnerScope(query));
    }

    /** 查通话记录列表（下拉选择用） */
    public List<FeCrmCallRecord> list(CallRecordQuery query) {
        List<FeCrmCallRecord> rows = callRecordRepository.selectList(applyOwnerScope(query));
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    /** 通话记录详情 */
    public FeCrmCallRecord detail(Long id) {
        return requireExists(id);
    }

    /**
     * 新建通话记录。
     * 20261026-chenweihua：通话编号由服务端按雪花 id 生成；通话时间缺省补当前时刻 ——
     * 这一列是列表排序与时段统计的依据，缺了这条记录就等于不存在。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(CallRecordCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("通话记录信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getCalleePhone())) {
            throw new ServiceException("被叫号码不能为空");
        }
        Long id = IdWorker.getId();
        FeCrmCallRecord record = new FeCrmCallRecord();
        record.setId(id);
        record.setCallNo(StringUtils.isBlank(cmd.getCallNo()) ? CALL_NO_PREFIX + id : cmd.getCallNo());
        record.setBizType(cmd.getBizType());
        record.setBizId(cmd.getBizId());
        record.setBizName(cmd.getBizName());
        record.setCallerId(cmd.getCallerId() != null ? cmd.getCallerId() : currentUserId());
        record.setCallerName(cmd.getCallerName());
        record.setCalleePhone(cmd.getCalleePhone());
        record.setDirection(normalizeDirection(cmd.getDirection()));
        record.setDuration(cmd.getDuration() == null ? 0 : cmd.getDuration());
        record.setStatus(normalizeStatus(cmd.getStatus()));
        record.setRecordUrl(cmd.getRecordUrl());
        record.setCallTime(cmd.getCallTime() == null ? LocalDateTime.now() : cmd.getCallTime());
        record.setDeptId(cmd.getDeptId() != null ? cmd.getDeptId() : currentDeptId());
        record.setRemark(cmd.getRemark());
        fillAuditFields(record);
        callRecordRepository.insert(record);
        return record.getId();
    }

    /**
     * 修改通话记录。
     * 20261026-chenweihua：先读出旧记录再逐字段覆盖，没传的字段保持原值 ——
     * 直接拿入参整行覆盖会把前端没提交的字段清空，而表单通常只提交可见字段。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(CallRecordCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("通话记录 id 不能为空");
        }
        FeCrmCallRecord record = requireExists(cmd.getId());
        if (StringUtils.isNotBlank(cmd.getBizType())) {
            record.setBizType(cmd.getBizType());
        }
        if (cmd.getBizId() != null) {
            record.setBizId(cmd.getBizId());
        }
        if (cmd.getBizName() != null) {
            record.setBizName(cmd.getBizName());
        }
        if (StringUtils.isNotBlank(cmd.getCallerName())) {
            record.setCallerName(cmd.getCallerName());
        }
        if (StringUtils.isNotBlank(cmd.getCalleePhone())) {
            record.setCalleePhone(cmd.getCalleePhone());
        }
        if (StringUtils.isNotBlank(cmd.getDirection())) {
            record.setDirection(normalizeDirection(cmd.getDirection()));
        }
        if (cmd.getDuration() != null) {
            record.setDuration(cmd.getDuration());
        }
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            record.setStatus(normalizeStatus(cmd.getStatus()));
        }
        if (cmd.getRecordUrl() != null) {
            record.setRecordUrl(cmd.getRecordUrl());
        }
        if (cmd.getCallTime() != null) {
            record.setCallTime(cmd.getCallTime());
        }
        if (cmd.getDeptId() != null) {
            record.setDeptId(cmd.getDeptId());
        }
        if (cmd.getRemark() != null) {
            record.setRemark(cmd.getRemark());
        }
        record.setUpdateBy(currentUserId());
        callRecordRepository.update(record);
    }

    /** 逻辑删除通话记录 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        requireExists(id);
        callRecordRepository.deleteById(id);
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmCallRecord requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("通话记录 id 不能为空");
        }
        FeCrmCallRecord record = callRecordRepository.selectById(id);
        if (record == null) {
            throw new ServiceException("通话记录不存在或已删除");
        }
        // 20261106-chenweihua（审计 C-2）：列表收敛之后，按 id 的单条操作必须同样收口
        CrmScopeGuard.assertScope(record, "通话记录",
                FeCrmCallRecord::getId, FeCrmCallRecord::getCallerId, FeCrmCallRecord::getDeptId,
                null, null);
        return record;
    }

    /**
     * 列表数据权限收敛（契约 §2.2）：口径写进 ownerId，仓储把它落到 caller_id。
     *
     * <p>带 bizId 时豁免 —— 通话页签看的是「这个业务对象的全部通话」，归属不在当前人身上。
     */
    private CallRecordQuery applyOwnerScope(CallRecordQuery query) {
        CallRecordQuery effective = query == null ? new CallRecordQuery() : query;
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getOwnerId,
                effective::setOwnerId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true,
                effective.getBizId() != null);
        return effective;
    }

    /** 呼叫方向取值校验：留空取呼出 */
    private String normalizeDirection(String value) {
        if (StringUtils.isBlank(value)) {
            return CallRecordDirectionEnum.OUT.getCode();
        }
        CallRecordDirectionEnum direction = CallRecordDirectionEnum.ofCode(value);
        if (direction == null) {
            throw new ServiceException("呼叫方向取值非法：" + value);
        }
        return direction.getCode();
    }

    /** 接通状态取值校验：留空取已接通 */
    private String normalizeStatus(String value) {
        if (StringUtils.isBlank(value)) {
            return CallRecordStatusEnum.CONNECTED.getCode();
        }
        CallRecordStatusEnum status = CallRecordStatusEnum.ofCode(value);
        if (status == null) {
            throw new ServiceException("接通状态取值非法：" + value);
        }
        return status.getCode();
    }

    /** 落库前的审计字段 */
    private void fillAuditFields(FeCrmCallRecord record) {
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

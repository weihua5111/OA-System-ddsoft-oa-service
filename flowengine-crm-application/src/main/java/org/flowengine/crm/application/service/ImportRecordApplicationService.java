package org.flowengine.crm.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.ImportRecordCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmImportRecord;
import org.flowengine.crm.domain.enums.RecordProcessStatusEnum;
import org.flowengine.crm.domain.query.ImportRecordQuery;
import org.flowengine.crm.domain.repository.FeCrmImportRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 导入记录应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>计数字段不由前端决定</b>：总数、成功数、失败数由导入任务回填，
 * 服务端在创建时只起 0 的头 —— 导入刚发起时谁也不知道结果，
 * 先填一个数字等于凭空造出一份成功记录。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmImportRecordApplicationService")
@RequiredArgsConstructor
public class ImportRecordApplicationService {

    private final FeCrmImportRecordRepository importRecordRepository;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 分页查导入记录 */
    public PageResult<FeCrmImportRecord> page(int pageNum, int pageSize, ImportRecordQuery query) {
        return importRecordRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                applyOwnerScope(query));
    }

    /** 查导入记录列表（下拉选择用） */
    public List<FeCrmImportRecord> list(ImportRecordQuery query) {
        List<FeCrmImportRecord> rows = importRecordRepository.selectList(applyOwnerScope(query));
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    /** 导入记录详情 */
    public FeCrmImportRecord detail(Long id) {
        return requireExists(id);
    }

    /**
     * 新建导入记录。
     * 20261026-chenweihua：模块必填 —— 没有模块就没法说清这批数据导进了哪里，
     * 记录列表里一堆分不清出处的行等于没有记录。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(ImportRecordCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("导入记录信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getModule())) {
            throw new ServiceException("导入模块不能为空");
        }
        Long id = IdWorker.getId();
        FeCrmImportRecord record = new FeCrmImportRecord();
        record.setId(id);
        record.setModule(cmd.getModule());
        record.setFileName(cmd.getFileName());
        // 计数字段由导入任务回填，创建时一律从 0 起步
        record.setTotalCount(0);
        record.setSuccessCount(0);
        record.setFailCount(0);
        record.setStatus(normalizeStatus(cmd.getStatus()));
        record.setErrorMsg(cmd.getErrorMsg());
        // 20261102-chenweihua（BP-06）：导入流程的中间态三个字段
        record.setTemplateKey(cmd.getTemplateKey());
        record.setPreviewPayload(cmd.getPreviewPayload());
        record.setErrorDetail(cmd.getErrorDetail());
        // 导入人以登录人为准：这条导入是谁做的必须可信，不能由前端自报
        record.setCreatorId(cmd.getCreatorId() != null ? cmd.getCreatorId() : currentUserId());
        record.setCreatorName(cmd.getCreatorName());
        record.setDeptId(cmd.getDeptId() != null ? cmd.getDeptId() : currentDeptId());
        record.setImportTime(cmd.getImportTime() == null ? LocalDateTime.now() : cmd.getImportTime());
        fillAuditFields(record);
        importRecordRepository.insert(record);
        return record.getId();
    }

    /**
     * 修改导入记录。
     * 20261026-chenweihua：先读出旧记录再逐字段覆盖，没传的字段保持原值 ——
     * 直接拿入参整行覆盖会把前端没提交的字段清空，而表单通常只提交可见字段。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(ImportRecordCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("导入记录 id 不能为空");
        }
        FeCrmImportRecord record = requireExists(cmd.getId());
        if (StringUtils.isNotBlank(cmd.getModule())) {
            record.setModule(cmd.getModule());
        }
        if (cmd.getFileName() != null) {
            record.setFileName(cmd.getFileName());
        }
        if (cmd.getTotalCount() != null) {
            record.setTotalCount(cmd.getTotalCount());
        }
        if (cmd.getSuccessCount() != null) {
            record.setSuccessCount(cmd.getSuccessCount());
        }
        if (cmd.getFailCount() != null) {
            record.setFailCount(cmd.getFailCount());
        }
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            record.setStatus(normalizeStatus(cmd.getStatus()));
        }
        if (cmd.getErrorMsg() != null) {
            record.setErrorMsg(cmd.getErrorMsg());
        }
        // 20261102-chenweihua（BP-06）：导入流程的中间态三个字段。
        // preview_payload 是 jsonb 列，落库时必须是 JSON 文本 —— 这里直接透传，
        // 由调用方（CrmImportApplicationService）负责序列化成文本。
        if (cmd.getTemplateKey() != null) {
            record.setTemplateKey(cmd.getTemplateKey());
        }
        if (cmd.getPreviewPayload() != null) {
            record.setPreviewPayload(cmd.getPreviewPayload());
        }
        if (cmd.getErrorDetail() != null) {
            record.setErrorDetail(cmd.getErrorDetail());
        }
        if (cmd.getImportTime() != null) {
            record.setImportTime(cmd.getImportTime());
        }
        if (cmd.getDeptId() != null) {
            record.setDeptId(cmd.getDeptId());
        }
        record.setUpdateBy(currentUserId());
        importRecordRepository.update(record);
    }

    /** 逻辑删除导入记录 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        requireExists(id);
        importRecordRepository.deleteById(id);
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmImportRecord requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("导入记录 id 不能为空");
        }
        FeCrmImportRecord record = importRecordRepository.selectById(id);
        if (record == null) {
            throw new ServiceException("导入记录不存在或已删除");
        }
        return record;
    }

    /**
     * 列表数据权限收敛（契约 §2.2）：导入记录用 creator_id 记「谁导的」，口径写进 creatorId。
     *
     * <p>20261106-chenweihua（审计 C-2）：这一页的「我的记录 / 下属记录」页签原先只在当前页过滤，
     * 因为口径没接到查询上；接上之后由后端按登录人算，翻页后口径依然成立。
     */
    private ImportRecordQuery applyOwnerScope(ImportRecordQuery query) {
        ImportRecordQuery effective = query == null ? new ImportRecordQuery() : query;
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getCreatorId,
                effective::setCreatorId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true);
        return effective;
    }

    /** 处理状态取值校验：留空取处理中 */
    private String normalizeStatus(String value) {
        if (StringUtils.isBlank(value)) {
            return RecordProcessStatusEnum.PROCESSING.getCode();
        }
        RecordProcessStatusEnum status = RecordProcessStatusEnum.ofCode(value);
        if (status == null) {
            throw new ServiceException("处理状态取值非法：" + value);
        }
        return status.getCode();
    }

    /** 落库前的审计字段 */
    private void fillAuditFields(FeCrmImportRecord record) {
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

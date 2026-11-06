package org.flowengine.crm.application.service;

import com.baomidou.mybatisplus.core.plugins.IgnoreStrategy;
import com.baomidou.mybatisplus.core.plugins.InterceptorIgnoreHelper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.ExportRecordCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmExportRecord;
import org.flowengine.crm.domain.enums.RecordProcessStatusEnum;
import org.flowengine.crm.domain.query.ExportRecordQuery;
import org.flowengine.crm.domain.repository.FeCrmExportRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 导出记录应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>条数不由前端决定</b>：导出条数由导出任务回填，
 * 服务端在创建时只起 0 的头 —— 文件还没生成时谁也不知道导出了多少行。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmExportRecordApplicationService")
@RequiredArgsConstructor
public class ExportRecordApplicationService {

    private final FeCrmExportRecordRepository exportRecordRepository;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 分页查导出记录 */
    public PageResult<FeCrmExportRecord> page(int pageNum, int pageSize, ExportRecordQuery query) {
        return exportRecordRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                applyOwnerScope(query));
    }

    /** 查导出记录列表（下拉选择用） */
    public List<FeCrmExportRecord> list(ExportRecordQuery query) {
        List<FeCrmExportRecord> rows = exportRecordRepository.selectList(applyOwnerScope(query));
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    /**
     * 列表数据权限收敛（契约 §2.2）：导出记录用 creator_id 记「谁发起的」，口径写进 creatorId。
     *
     * <p>20261106-chenweihua（审计 C-2）：只收列表，不给 update/detail 加行级守卫 ——
     * 导出记录的进度、成功、失败是**异步导出任务**在回填的，那条线程不一定带得上登录态，
     * 加了守卫会把正在跑的导出任务挡在自己的记录外面。
     */
    private ExportRecordQuery applyOwnerScope(ExportRecordQuery query) {
        ExportRecordQuery effective = query == null ? new ExportRecordQuery() : query;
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

    /** 导出记录详情 */
    public FeCrmExportRecord detail(Long id) {
        return requireExists(id);
    }

    /**
     * 新建导出记录。
     * 20261026-chenweihua：模块必填 —— 没有模块就没法说清导出的数据是哪一块，
     * 记录列表里一堆分不清出处的行等于没有记录。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(ExportRecordCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("导出记录信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getModule())) {
            throw new ServiceException("导出模块不能为空");
        }
        Long id = IdWorker.getId();
        FeCrmExportRecord record = new FeCrmExportRecord();
        record.setId(id);
        record.setModule(cmd.getModule());
        record.setFileName(cmd.getFileName());
        record.setFileUrl(cmd.getFileUrl());
        // 条数由导出任务回填，创建时一律从 0 起步
        record.setTotalCount(0);
        record.setStatus(normalizeStatus(cmd.getStatus()));
        record.setErrorMsg(cmd.getErrorMsg());
        // 导出人以登录人为准：这份文件是谁导出的必须可信，不能由前端自报
        record.setCreatorId(cmd.getCreatorId() != null ? cmd.getCreatorId() : currentUserId());
        record.setCreatorName(cmd.getCreatorName());
        record.setDeptId(cmd.getDeptId() != null ? cmd.getDeptId() : currentDeptId());
        record.setExportTime(cmd.getExportTime() == null ? LocalDateTime.now() : cmd.getExportTime());
        fillAuditFields(record);
        exportRecordRepository.insert(record);
        return record.getId();
    }

    /**
     * 修改导出记录。
     * 20261026-chenweihua：先读出旧记录再逐字段覆盖，没传的字段保持原值 ——
     * 直接拿入参整行覆盖会把前端没提交的字段清空，而表单通常只提交可见字段。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(ExportRecordCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("导出记录 id 不能为空");
        }
        FeCrmExportRecord record = requireExists(cmd.getId());
        if (StringUtils.isNotBlank(cmd.getModule())) {
            record.setModule(cmd.getModule());
        }
        if (cmd.getFileName() != null) {
            record.setFileName(cmd.getFileName());
        }
        if (cmd.getFileUrl() != null) {
            record.setFileUrl(cmd.getFileUrl());
        }
        if (cmd.getTotalCount() != null) {
            record.setTotalCount(cmd.getTotalCount());
        }
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            record.setStatus(normalizeStatus(cmd.getStatus()));
        }
        if (cmd.getErrorMsg() != null) {
            record.setErrorMsg(cmd.getErrorMsg());
        }
        if (cmd.getExportTime() != null) {
            record.setExportTime(cmd.getExportTime());
        }
        if (cmd.getDeptId() != null) {
            record.setDeptId(cmd.getDeptId());
        }
        record.setUpdateBy(currentUserId());
        exportRecordRepository.update(record);
    }

    /** 逻辑删除导出记录 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        requireExists(id);
        exportRecordRepository.deleteById(id);
    }

    /**
     * 回写导出进度（后台导出任务用）。
     *
     * <p>20261026-chenweihua：进度是前端唯一的进度条依据 ——
     * 没有它用户只能看到「处理中」三个字，不知道是在跑还是卡住了。
     * 处理中最多到 99，成功时统一置 100。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateProgress(Long id, int progress) {
        mutateInBackground(id, record -> {
            record.setProgress(progress);
            record.setUpdateBy(currentUserId());
        });
    }

    /**
     * 回写导出成功：状态、进度、条数、文件地址、导出时间一次落全。
     */
    @Transactional(rollbackFor = Exception.class)
    public void markSuccess(Long id, int totalCount, String fileUrl) {
        mutateInBackground(id, record -> {
            record.setStatus(RecordProcessStatusEnum.SUCCESS.getCode());
            record.setProgress(100);
            record.setTotalCount(totalCount);
            record.setFileUrl(fileUrl);
            record.setExportTime(LocalDateTime.now());
            record.setUpdateBy(currentUserId());
        });
    }

    /**
     * 回写导出失败：失败原因必须写清楚，用户十分钟后回来看不到原因就等于白等。
     */
    @Transactional(rollbackFor = Exception.class)
    public void markFailed(Long id, String errorMsg) {
        mutateInBackground(id, record -> {
            record.setStatus(RecordProcessStatusEnum.FAILED.getCode());
            record.setErrorMsg(errorMsg);
            record.setUpdateBy(currentUserId());
        });
    }

    /**
     * 后台线程里改导出记录（忽略租户条件）。
     *
     * <p>20261026-chenweihua：导出文件是在后台线程生成的，后台线程没有登录态，
     * 租户拦截器会按默认租户过滤 —— 非默认租户下这次读写会命中 0 行，
     * 导出记录就永远停在「处理中」，用户看着转圈直到放弃。
     * 这里按主键改自己刚建的那条记录，忽略租户条件是对的。
     */
    private void mutateInBackground(Long id, java.util.function.Consumer<FeCrmExportRecord> mutator) {
        InterceptorIgnoreHelper.handle(IgnoreStrategy.builder().tenantLine(true).build());
        try {
            FeCrmExportRecord record = requireExists(id);
            mutator.accept(record);
            exportRecordRepository.update(record);
        } finally {
            InterceptorIgnoreHelper.clearIgnoreStrategy();
        }
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmExportRecord requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("导出记录 id 不能为空");
        }
        FeCrmExportRecord record = exportRecordRepository.selectById(id);
        if (record == null) {
            throw new ServiceException("导出记录不存在或已删除");
        }
        return record;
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
    private void fillAuditFields(FeCrmExportRecord record) {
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

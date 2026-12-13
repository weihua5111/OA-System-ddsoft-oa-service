package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmCostRecord;
import org.flowengine.pm.domain.repository.PmCostRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 费用记录应用服务（，B8 契约 05 §17）
 * <p>
 * 手工费用 amount 可正可负（负数即红冲）；source 固定 manual——工时归集（source=worklog）
 * 由 B6 审批链路写入，本服务只读不改不删，保证 AC 归集口径可追溯。
 * 费用属成本敏感数据：读写均需项目 budget:manage 权限。
 */
@Service
@RequiredArgsConstructor
public class PmCostApplicationService {

    private static final int MAX_PAGE_SIZE = 1000;
    private static final List<String> SUBJECTS = List.of("labor", "material", "outsource", "travel", "other");

    private final PmCostRecordRepository costRecordRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;

    public IPage<PmCostRecord> page(Integer pageNum, Integer pageSize, Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目不能为空");
        }
        // 契约「项目权限：管理预算」：费用分页对无 budget:manage 者返回 403 语义
        permission.require(projectId, "budget:manage");
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        // M4 pm P3：查询拼装下沉仓储适配器；此处按原口径重建 IPage（TableDataInfo 只取 rows/total，契约不变）
        PageResult<PmCostRecord> pr = costRecordRepository.selectPageByProject(pn, ps, projectId);
        Page<PmCostRecord> page = new Page<>(pn, ps);
        page.setTotal(pr.getTotal());
        page.setRecords(pr.getRows());
        return page;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmCostRecord cmd) {
        if (cmd.getProjectId() == null) {
            throw new ServiceException("项目不能为空");
        }
        if (cmd.getCostDate() == null) {
            throw new ServiceException("费用日期不能为空");
        }
        if (cmd.getAmount() == null) {
            throw new ServiceException("费用金额不能为空");
        }
        validateSubject(cmd.getSubject());
        permission.requireWritable(cmd.getProjectId());
        permission.require(cmd.getProjectId(), "budget:manage");
        PmCostRecord entity = new PmCostRecord();
        entity.setProjectId(cmd.getProjectId());
        entity.setCostDate(cmd.getCostDate());
        entity.setSubject(cmd.getSubject());
        entity.setAmount(cmd.getAmount());
        entity.setVoucherOssId(cmd.getVoucherOssId());
        entity.setRemark(cmd.getRemark());
        // 本服务只产手工单；sourceId 留空，worklog 来源由 B6 写入
        entity.setSource("manual");
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        costRecordRepository.insert(entity);
        activityRecorder.record(entity.getProjectId(), "cost", entity.getId(), "create",
                List.of(PmActivityRecorder.diff("amount", null, entity.getAmount())));
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(PmCostRecord cmd) {
        PmCostRecord existing = requireExisting(cmd.getId());
        requireManual(existing);
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "budget:manage");
        if (cmd.getSubject() != null) {
            validateSubject(cmd.getSubject());
        }
        // patch 只 set 允许改的字段：projectId/source/sourceId 归属与来源不可改
        PmCostRecord patch = new PmCostRecord();
        patch.setId(existing.getId());
        patch.setCostDate(cmd.getCostDate());
        patch.setSubject(cmd.getSubject());
        patch.setAmount(cmd.getAmount());
        patch.setVoucherOssId(cmd.getVoucherOssId());
        patch.setRemark(cmd.getRemark());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        if (costRecordRepository.updateById(patch) == 0) {
            throw new ServiceException("费用记录不存在或已被删除");
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "amount", existing.getAmount(),
                cmd.getAmount() != null ? cmd.getAmount() : existing.getAmount());
        PmActivityRecorder.addIfChanged(diffs, "costDate", existing.getCostDate(),
                cmd.getCostDate() != null ? cmd.getCostDate() : existing.getCostDate());
        PmActivityRecorder.addIfChanged(diffs, "subject", existing.getSubject(),
                cmd.getSubject() != null ? cmd.getSubject() : existing.getSubject());
        activityRecorder.record(existing.getProjectId(), "cost", existing.getId(), "update", diffs);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的费用记录");
        }
        List<PmCostRecord> records = costRecordRepository.selectByIds(ids);
        if (records.size() != ids.stream().distinct().count()) {
            throw new ServiceException("部分费用记录不存在或已被删除");
        }
        Map<Long, Boolean> checkedProjects = new HashMap<>();
        for (PmCostRecord r : records) {
            requireManual(r);
            if (checkedProjects.putIfAbsent(r.getProjectId(), Boolean.TRUE) == null) {
                permission.requireWritable(r.getProjectId());
                permission.require(r.getProjectId(), "budget:manage");
            }
        }
        costRecordRepository.deleteByIds(ids);
        for (PmCostRecord r : records) {
            activityRecorder.record(r.getProjectId(), "cost", r.getId(), "delete", null);
        }
    }

    /** 删除/修改仅 manual：工时归集单不可改删，纠错走工时红冲链路 */
    private void requireManual(PmCostRecord record) {
        if (!"manual".equals(record.getSource())) {
            throw new ServiceException("非手工费用记录不可修改/删除（来源：" + record.getSource() + "），请走红冲流程");
        }
    }

    private void validateSubject(String subject) {
        if (!SUBJECTS.contains(subject)) {
            throw new ServiceException("费用科目不合法，仅支持 labor/material/outsource/travel/other");
        }
    }

    private PmCostRecord requireExisting(Long id) {
        PmCostRecord record = id == null ? null : costRecordRepository.selectById(id);
        if (record == null) {
            throw new ServiceException("费用记录不存在或已被删除");
        }
        return record;
    }
}
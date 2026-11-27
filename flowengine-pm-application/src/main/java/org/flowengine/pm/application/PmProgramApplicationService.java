package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.domain.model.entity.PmProgram;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.repository.PmProgramRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 项目集应用服务（20261127-chenweihua）
 * <p>
 * 组合进度=子项目按预算加权（无预算退化工期天数），禁止简单平均。
 */
@Service
@RequiredArgsConstructor
public class PmProgramApplicationService {

    private final PmProgramRepository programRepository;
    private final PmProjectRepository projectRepository;

    public IPage<PmProgram> page(Integer pageNum, Integer pageSize, String name, String status) {
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 1000);
        LambdaQueryWrapper<PmProgram> w = new LambdaQueryWrapper<>();
        w.like(StringUtils.isNotBlank(name), PmProgram::getName, name);
        w.eq(StringUtils.isNotBlank(status), PmProgram::getStatus, status);
        w.orderByAsc(PmProgram::getSortNo).orderByDesc(PmProgram::getCreateTime);
        return programRepository.selectPage(new Page<>(pn, ps), w);
    }

    public List<Map<String, Object>> tree() {
        List<PmProgram> all = programRepository.selectList(new LambdaQueryWrapper<PmProgram>()
                .orderByAsc(PmProgram::getSortNo));
        // 20261127-chenweihua：树节点直接带项目数（含子组合，口径同 overview 的 projectCount）。
        // 一次查全部项目的所属组合再自底向上累加，避免前端为每个节点各调一次 overview。
        Map<Long, Integer> projectCounts = countProjectsByProgram(all);
        Map<Long, Map<String, Object>> nodes = new HashMap<>();
        for (PmProgram p : all) {
            Map<String, Object> n = new HashMap<>();
            n.put("id", String.valueOf(p.getId()));
            n.put("name", p.getName());
            n.put("programCode", p.getProgramCode());
            n.put("status", p.getStatus());
            n.put("ownerName", p.getOwnerName());
            n.put("parentId", p.getParentId() == null ? null : String.valueOf(p.getParentId()));
            n.put("projectCount", projectCounts.getOrDefault(p.getId(), 0));
            n.put("children", new ArrayList<Map<String, Object>>());
            nodes.put(p.getId(), n);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (PmProgram p : all) {
            Map<String, Object> node = nodes.get(p.getId());
            if (p.getParentId() != null && nodes.containsKey(p.getParentId())) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> children = (List<Map<String, Object>>) nodes.get(p.getParentId()).get("children");
                children.add(node);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

    /**
     * 20261127-chenweihua：按组合统计项目数（含子组合）。
     * 只取 program_id 一列，再逐条向祖先累加；组合层级≤3，另带环兜底防止脏数据死循环。
     */
    private Map<Long, Integer> countProjectsByProgram(List<PmProgram> all) {
        List<PmProject> projects = projectRepository.selectList(
                new LambdaQueryWrapper<PmProject>().select(PmProject::getProgramId));
        Map<Long, Integer> direct = new HashMap<>();
        for (PmProject p : projects) {
            if (p.getProgramId() != null) {
                direct.merge(p.getProgramId(), 1, Integer::sum);
            }
        }
        if (direct.isEmpty()) {
            return direct;
        }
        Map<Long, Long> parentOf = new HashMap<>();
        for (PmProgram p : all) {
            if (p.getParentId() != null) {
                parentOf.put(p.getId(), p.getParentId());
            }
        }
        Map<Long, Integer> totals = new HashMap<>();
        for (Map.Entry<Long, Integer> e : direct.entrySet()) {
            Set<Long> seen = new HashSet<>();
            Long cur = e.getKey();
            while (cur != null && seen.add(cur)) {
                totals.merge(cur, e.getValue(), Integer::sum);
                cur = parentOf.get(cur);
            }
        }
        return totals;
    }

    public PmProgram get(Long id) {
        PmProgram p = programRepository.selectById(id);
        if (p == null) {
            throw new ServiceException("项目集不存在或已被删除");
        }
        return p;
    }

    /** 组合汇总：加权进度/预算/实际/RAG 分布/子项目清单 */
    public Map<String, Object> overview(Long id) {
        get(id);
        List<Long> programIds = collectDescendants(id);
        LambdaQueryWrapper<PmProject> w = new LambdaQueryWrapper<>();
        w.in(PmProject::getProgramId, programIds);
        List<PmProject> projects = projectRepository.selectList(w);
        BigDecimal weightSum = BigDecimal.ZERO;
        BigDecimal weighted = BigDecimal.ZERO;
        BigDecimal budget = BigDecimal.ZERO;
        Map<String, Integer> rag = new HashMap<>(Map.of("red", 0, "yellow", 0, "green", 0));
        List<Map<String, Object>> items = new ArrayList<>();
        for (PmProject p : projects) {
            BigDecimal weight = p.getBudgetTotal() != null && p.getBudgetTotal().compareTo(BigDecimal.ZERO) > 0
                    ? p.getBudgetTotal() : fallbackWeight(p);
            weightSum = weightSum.add(weight);
            weighted = weighted.add(weight.multiply(BigDecimal.valueOf(p.getProgress() == null ? 0 : p.getProgress())));
            budget = budget.add(p.getBudgetTotal() == null ? BigDecimal.ZERO : p.getBudgetTotal());
            rag.merge(p.getHealth() == null ? "green" : p.getHealth(), 1, Integer::sum);
            Map<String, Object> item = new HashMap<>();
            item.put("id", String.valueOf(p.getId()));
            item.put("name", p.getName());
            item.put("status", p.getStatus());
            item.put("progress", p.getProgress());
            item.put("health", p.getHealth());
            item.put("managerName", p.getManagerName());
            item.put("plannedEnd", p.getPlannedEnd());
            items.add(item);
        }
        int progress = weightSum.compareTo(BigDecimal.ZERO) == 0 ? 0
                : weighted.divide(weightSum, 0, RoundingMode.HALF_UP).intValue();
        Map<String, Object> out = new HashMap<>();
        out.put("progress", progress);
        out.put("budgetTotal", budget);
        out.put("projectCount", projects.size());
        out.put("ragDistribution", rag);
        out.put("projects", items);
        return out;
    }

    private BigDecimal fallbackWeight(PmProject p) {
        if (p.getPlannedStart() != null && p.getPlannedEnd() != null) {
            return BigDecimal.valueOf(Math.max(ChronoUnit.DAYS.between(p.getPlannedStart(), p.getPlannedEnd()), 1));
        }
        return BigDecimal.ONE;
    }

    private List<Long> collectDescendants(Long id) {
        List<Long> out = new ArrayList<>();
        out.add(id);
        List<PmProgram> all = programRepository.selectList(new LambdaQueryWrapper<>());
        for (int depth = 0; depth < 3; depth++) {
            List<Long> next = new ArrayList<>();
            for (PmProgram p : all) {
                if (p.getParentId() != null && out.contains(p.getParentId()) && !out.contains(p.getId())) {
                    next.add(p.getId());
                }
            }
            if (next.isEmpty()) {
                break;
            }
            out.addAll(next);
        }
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmProgram entity) {
        if (StringUtils.isBlank(entity.getName())) {
            throw new ServiceException("项目集名称不能为空");
        }
        if (StringUtils.isBlank(entity.getProgramCode())) {
            entity.setProgramCode("PRO-" + System.currentTimeMillis() % 100000000);
        }
        LambdaQueryWrapper<PmProgram> w = new LambdaQueryWrapper<>();
        w.eq(PmProgram::getProgramCode, entity.getProgramCode());
        if (programRepository.selectCount(w) > 0) {
            throw new ServiceException("项目集编号已存在");
        }
        if (entity.getParentId() != null) {
            int depth = 1;
            Long cur = entity.getParentId();
            while (cur != null && depth <= 3) {
                PmProgram parent = programRepository.selectById(cur);
                if (parent == null) {
                    throw new ServiceException("上级项目集不存在");
                }
                cur = parent.getParentId();
                depth++;
            }
            if (depth > 3) {
                throw new ServiceException("项目集层级最多 3 层");
            }
        }
        entity.setStatus(entity.getStatus() == null ? "planning" : entity.getStatus());
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        programRepository.insert(entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmProgram entity) {
        PmProgram existing = get(entity.getId());
        PmProgram patch = new PmProgram();
        patch.setId(existing.getId());
        patch.setName(entity.getName());
        patch.setDescription(entity.getDescription());
        patch.setStatus(entity.getStatus());
        patch.setOwnerId(entity.getOwnerId());
        patch.setOwnerName(entity.getOwnerName());
        patch.setSortNo(entity.getSortNo());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = programRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            throw new ServiceException(entity.getVersion() != null ? "项目集已被其他人修改，请刷新后重试" : "项目集不存在或已被删除",
                    entity.getVersion() != null ? 409 : 500);
        }
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的项目集");
        }
        for (Long id : ids) {
            LambdaQueryWrapper<PmProject> w = new LambdaQueryWrapper<>();
            w.eq(PmProject::getProgramId, id);
            if (projectRepository.selectCount(w) > 0) {
                throw new ServiceException("项目集下仍有项目，请先移除或迁移项目");
            }
        }
        programRepository.deleteByIds(ids);
    }
}
package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.flowengine.community.domain.service.oa.OaProjectDomainService;
import org.flowengine.community.infrastructure.oa.mapper.OaProjectMapper;
import org.flowengine.community.infrastructure.oa.mapper.OaProjectMilestoneMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaProjectMilestonePO;
import org.flowengine.community.infrastructure.oa.persistence.OaProjectPO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import org.flowengine.common.core.utils.SnowflakeIdUtils;

/**
 * OA项目服务实现（Infrastructure Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaProjectDomainServiceImpl implements OaProjectDomainService {

    private final OaProjectMapper projectMapper;
    private final OaProjectMilestoneMapper milestoneMapper;
    private final OaCacheService cacheService;

    @Override
    @SuppressWarnings("unchecked")
    public IPage<Object> findProjectPage(String keyword, String status, int pageNo, int pageSize) {
        String cacheKey = String.format("project:list:%s:%s:%d:%d", keyword, status, pageNo, pageSize);
        var cached = cacheService.getProjectListFromL1(cacheKey);
        if (cached != null) return (IPage<Object>) cached;

        long start = System.currentTimeMillis();
        var page = projectMapper.selectProjectPage(new Page<>(pageNo, pageSize), keyword, status);
        log.info("Project list query, cost={}ms", System.currentTimeMillis() - start);

        cacheService.setProjectListToL1(cacheKey, page);
        return (IPage<Object>) (IPage<?>) page;
    }

    @Override
    public Object findProjectDetail(String id) {
        var cached = cacheService.getProjectDetailFromL1(id);
        if (cached != null) return cached;

        var project = projectMapper.selectProjectDetailById(SnowflakeIdUtils.parse(id));
        if (project != null) {
            cacheService.setProjectDetailToL1(id, project);
        }
        return project;
    }

    @Override
    public List<Object> findProjectStageList(String projectId) {
        return List.of();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findMilestoneList(String projectId) {
        long start = System.currentTimeMillis();
        List<OaProjectMilestonePO> list = milestoneMapper.selectList(
                new LambdaQueryWrapper<OaProjectMilestonePO>()
                        .eq(OaProjectMilestonePO::getProjectId, projectId)
                        .eq(OaProjectMilestonePO::getDelFlag, "0")
                        .orderByAsc(OaProjectMilestonePO::getSort)
        );
        log.info("Milestone list query, projectId={}, cost={}ms", projectId, System.currentTimeMillis() - start);
        return (List<Object>) (List<?>) list;
    }

    @Override
    @Transactional
    public String createMilestone(Map<String, Object> data, String userId) {
        OaProjectMilestonePO milestone = new OaProjectMilestonePO();
        milestone.setId(UUID.randomUUID().toString());
        milestone.setProjectId((String) data.get("projectId"));
        milestone.setMilestoneName((String) data.get("milestoneName"));
        milestone.setDescription((String) data.get("description"));
        if (data.containsKey("planDate") && data.get("planDate") != null) {
            milestone.setPlanDate(LocalDate.parse(data.get("planDate").toString()));
        }
        milestone.setProgress((Integer) data.getOrDefault("progress", 0));
        milestone.setSort((Integer) data.getOrDefault("sort", 0));
        milestone.setStatus((String) data.getOrDefault("status", "0"));
        milestone.setCreateBy(userId);
        milestone.setCreateTime(LocalDateTime.now());
        milestone.setUpdateBy(userId);
        milestone.setUpdateTime(LocalDateTime.now());
        milestone.setDelFlag("0");

        milestoneMapper.insert(milestone);
        cacheService.evictPattern("milestone:" + milestone.getProjectId());
        log.info("Milestone created id={}", milestone.getId());
        return milestone.getId();
    }

    @Override
    @Transactional
    public void updateMilestone(String id, Map<String, Object> data, String userId) {
        OaProjectMilestonePO existing = milestoneMapper.selectById(id);
        if (existing == null) throw new ServiceException("里程碑不存在");

        if (data.containsKey("milestoneName")) existing.setMilestoneName((String) data.get("milestoneName"));
        if (data.containsKey("description")) existing.setDescription((String) data.get("description"));
        if (data.containsKey("planDate") && data.get("planDate") != null) {
            existing.setPlanDate(LocalDate.parse(data.get("planDate").toString()));
        }
        if (data.containsKey("status")) existing.setStatus((String) data.get("status"));
        if (data.containsKey("progress")) existing.setProgress((Integer) data.get("progress"));
        if (data.containsKey("sort")) existing.setSort((Integer) data.get("sort"));

        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        milestoneMapper.updateById(existing);
        cacheService.evictPattern("milestone:" + existing.getProjectId());
        log.info("Milestone updated id={}", id);
    }

    @Override
    @Transactional
    public void deleteMilestone(String id, String userId) {
        OaProjectMilestonePO existing = milestoneMapper.selectById(id);
        if (existing == null) throw new ServiceException("里程碑不存在");

        existing.setDelFlag("1");
        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        milestoneMapper.updateById(existing);
        cacheService.evictPattern("milestone:" + existing.getProjectId());
        log.info("Milestone deleted id={}", id);
    }

    @Override
    @Transactional
    public void completeMilestone(String id, String userId) {
        OaProjectMilestonePO existing = milestoneMapper.selectById(id);
        if (existing == null) throw new ServiceException("里程碑不存在");

        existing.setStatus("1");
        existing.setActualDate(LocalDate.now());
        existing.setProgress(100);
        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        milestoneMapper.updateById(existing);
        cacheService.evictPattern("milestone:" + existing.getProjectId());
        log.info("Milestone completed id={}", id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> getKanbanData(String projectId) {
        long start = System.currentTimeMillis();

        Map<String, Object> kanban = new HashMap<>();
        List<OaProjectPO> projectList = projectMapper.selectList(
                new LambdaQueryWrapper<OaProjectPO>()
                        .eq(OaProjectPO::getDelFlag, "0")
                        .eq(projectId != null, OaProjectPO::getId, projectId)
        );

        Map<String, List<OaProjectPO>> grouped = projectList.stream()
                .collect(Collectors.groupingBy(p -> p.getStatus() != null ? p.getStatus() : "0"));

        kanban.put("columns", grouped.entrySet().stream().map(e -> {
            Map<String, Object> col = new HashMap<>();
            col.put("status", e.getKey());
            col.put("tasks", e.getValue());
            col.put("count", e.getValue().size());
            return col;
        }).toList());

        kanban.put("total", projectList.size());
        log.info("Kanban data query, projectId={}, cost={}ms", projectId, System.currentTimeMillis() - start);
        return kanban;
    }

    @Override
    public Map<String, Object> getProjectReport(String projectId, String startDate, String endDate) {
        long start = System.currentTimeMillis();

        Map<String, Object> report = new HashMap<>();

        long totalCount = projectMapper.selectCount(
                new LambdaQueryWrapper<OaProjectPO>().eq(OaProjectPO::getDelFlag, "0")
        );
        report.put("totalCount", totalCount);

        List<Map<String, Object>> statusStat = List.of(
                Map.of("status", "0", "label", "未开始", "count", projectMapper.selectCount(
                        new LambdaQueryWrapper<OaProjectPO>()
                                .eq(OaProjectPO::getDelFlag, "0")
                                .eq(OaProjectPO::getStatus, "0")
                )),
                Map.of("status", "1", "label", "进行中", "count", projectMapper.selectCount(
                        new LambdaQueryWrapper<OaProjectPO>()
                                .eq(OaProjectPO::getDelFlag, "0")
                                .eq(OaProjectPO::getStatus, "1")
                )),
                Map.of("status", "2", "label", "已超时", "count", projectMapper.selectCount(
                        new LambdaQueryWrapper<OaProjectPO>()
                                .eq(OaProjectPO::getDelFlag, "0")
                                .eq(OaProjectPO::getStatus, "2")
                )),
                Map.of("status", "3", "label", "已完成", "count", projectMapper.selectCount(
                        new LambdaQueryWrapper<OaProjectPO>()
                                .eq(OaProjectPO::getDelFlag, "0")
                                .eq(OaProjectPO::getStatus, "3")
                )),
                Map.of("status", "4", "label", "已暂停", "count", projectMapper.selectCount(
                        new LambdaQueryWrapper<OaProjectPO>()
                                .eq(OaProjectPO::getDelFlag, "0")
                                .eq(OaProjectPO::getStatus, "4")
                ))
        );
        report.put("statusStat", statusStat);

        @SuppressWarnings("unchecked")
        List<OaProjectMilestonePO> milestones = milestoneMapper.selectList(
                new LambdaQueryWrapper<OaProjectMilestonePO>()
                        .eq(OaProjectMilestonePO::getDelFlag, "0")
                        .eq(projectId != null, OaProjectMilestonePO::getProjectId, projectId)
                        .orderByAsc(OaProjectMilestonePO::getSort)
        );
        report.put("milestoneProgress", milestones);

        log.info("Project report generated, projectId={}, cost={}ms", projectId, System.currentTimeMillis() - start);
        return report;
    }
}

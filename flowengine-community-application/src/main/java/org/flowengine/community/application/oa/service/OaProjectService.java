package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.domain.service.oa.OaProjectDomainService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * OA项目服务 - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaProjectService {

    private final OaProjectDomainService domainService;

    public IPage<Object> findProjectPage(String keyword, String status, int pageNo, int pageSize) {
        return domainService.findProjectPage(keyword, status, pageNo, pageSize);
    }

    public Object findProjectDetail(String id) {
        return domainService.findProjectDetail(id);
    }

    public List<Object> findProjectStageList(String projectId) {
        return domainService.findProjectStageList(projectId);
    }

    public List<Object> findMilestoneList(String projectId) {
        return domainService.findMilestoneList(projectId);
    }

    public String createMilestone(Map<String, Object> data, String userId) {
        return domainService.createMilestone(data, userId);
    }

    public void updateMilestone(String id, Map<String, Object> data, String userId) {
        data.put("id", id);
        domainService.updateMilestone(id, data, userId);
    }

    public void deleteMilestone(String id, String userId) {
        domainService.deleteMilestone(id, userId);
    }

    public void completeMilestone(String id, String userId) {
        domainService.completeMilestone(id, userId);
    }

    public Map<String, Object> getKanbanData(String projectId) {
        return domainService.getKanbanData(projectId);
    }

    public Map<String, Object> getProjectReport(String projectId, String startDate, String endDate) {
        return domainService.getProjectReport(projectId, startDate, endDate);
    }
}

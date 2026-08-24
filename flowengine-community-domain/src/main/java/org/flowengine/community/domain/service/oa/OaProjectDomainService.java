package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.util.List;
import java.util.Map;

/**
 * OA项目服务接口（Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaProjectDomainService {

    IPage<Object> findProjectPage(String keyword, String status, int pageNo, int pageSize);

    Object findProjectDetail(String id);

    List<Object> findProjectStageList(String projectId);

    List<Object> findMilestoneList(String projectId);

    String createMilestone(Map<String, Object> data, String userId);

    void updateMilestone(String id, Map<String, Object> data, String userId);

    void deleteMilestone(String id, String userId);

    void completeMilestone(String id, String userId);

    Map<String, Object> getKanbanData(String projectId);

    Map<String, Object> getProjectReport(String projectId, String startDate, String endDate);
}

package org.flowengine.community.application.oa.service;

import java.util.List;
import java.util.Map;

/**
 * OA任务参与人服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskTeamWorkerService {

    List<Map<String, Object>> findTeamWorkerList(String taskId);

    void addWorker(Map<String, Object> data, String userId);

    void removeWorker(String workerId, String taskId, String userId);

    void updateWorkerRole(String workerId, Integer roleType, String userId);
}

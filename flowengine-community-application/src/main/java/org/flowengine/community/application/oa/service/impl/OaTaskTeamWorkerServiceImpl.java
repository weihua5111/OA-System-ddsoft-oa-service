package org.flowengine.community.application.oa.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.service.OaTaskTeamWorkerService;
import org.flowengine.community.domain.repository.oa.TaskTeamWorkerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * OA任务参与人服务实现
 */
@Service
@RequiredArgsConstructor
public class OaTaskTeamWorkerServiceImpl implements OaTaskTeamWorkerService {

    private final TaskTeamWorkerRepository workerRepository;

    @Override
    public List<Map<String, Object>> findTeamWorkerList(String taskId) {
        return workerRepository.selectListByTask(taskId);
    }

    @Override
    @Transactional
    public void addWorker(Map<String, Object> data, String userId) {
        data.put("id", UUID.randomUUID().toString());
        data.put("createBy", userId);
        data.put("createTime", LocalDateTime.now());
        data.put("joinTime", LocalDateTime.now());
        workerRepository.insert(data);
    }

    @Override
    @Transactional
    public void removeWorker(String workerId, String taskId, String userId) {
        workerRepository.deleteById(workerId);
    }

    @Override
    @Transactional
    public void updateWorkerRole(String workerId, Integer roleType, String userId) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", workerId);
        data.put("roleType", roleType);
        data.put("updateBy", userId);
        data.put("updateTime", LocalDateTime.now());
        workerRepository.updateById(data);
    }
}

package org.flowengine.community.application.oa.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.service.OaTaskLogService;
import org.flowengine.community.domain.repository.oa.TaskLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * OA任务日志服务实现
 *
 * <p>注意：类名与 {@code org.flowengine.oaproject.task.application.service.impl.OaTaskLogServiceImpl} 相同，
 * 为避免 Spring 默认 bean 名（oaTaskLogServiceImpl）冲突，此处显式指定 bean 名。
 */
@Service("communityOaTaskLogServiceImpl")
@RequiredArgsConstructor
public class OaTaskLogServiceImpl implements OaTaskLogService {

    private final TaskLogRepository logRepository;

    @Override
    public List<Map<String, Object>> findLogList(String taskId) {
        return logRepository.selectListByTask(taskId);
    }

    @Override
    @Transactional
    public void createLog(Map<String, Object> data, String userId) {
        data.put("id", UUID.randomUUID().toString());
        data.put("createBy", userId);
        data.put("createTime", java.time.LocalDateTime.now());
        logRepository.insert(data);
    }

    @Override
    @Transactional
    public void deleteLog(String id, String userId) {
        logRepository.deleteById(id);
    }
}

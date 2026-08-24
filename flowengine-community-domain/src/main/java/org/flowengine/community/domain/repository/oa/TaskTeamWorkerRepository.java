package org.flowengine.community.domain.repository.oa;

import java.util.List;
import java.util.Optional;

/**
 * 任务参与人仓储接口
 */
public interface TaskTeamWorkerRepository {

    List<java.util.Map<String, Object>> selectListByTask(String taskId);

    Optional<java.util.Map<String, Object>> findById(String id);

    void insert(java.util.Map<String, Object> data);

    void updateById(java.util.Map<String, Object> data);

    void deleteById(String id);
}

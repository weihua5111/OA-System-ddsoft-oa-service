package org.flowengine.community.domain.repository.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 任务汇报仓储接口
 */
public interface TaskReportRepository {

    IPage<Map<String, Object>> selectPageByTask(Page<?> page, String taskId);

    List<Map<String, Object>> selectListByTask(String taskId);

    Optional<Map<String, Object>> findById(String id);

    IPage<Map<String, Object>> selectPageByUser(Page<?> page, String userId,
            java.time.LocalDateTime beginDate, java.time.LocalDateTime endDate);

    void insert(Map<String, Object> data);

    void updateById(Map<String, Object> data);

    void deleteById(String id);

    void incrementLike(String id);

    int countByTask(String taskId);

    Optional<Map<String, Object>> findLatestByTask(String taskId);
}
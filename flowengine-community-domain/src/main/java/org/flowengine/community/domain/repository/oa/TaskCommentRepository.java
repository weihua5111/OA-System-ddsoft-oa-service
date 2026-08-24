package org.flowengine.community.domain.repository.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import java.util.Optional;

/**
 * 任务评论仓储接口
 */
public interface TaskCommentRepository {

    IPage<java.util.Map<String, Object>> selectPageByTask(Page<?> page, String taskId);

    List<java.util.Map<String, Object>> selectListByTask(String taskId);

    List<java.util.Map<String, Object>> selectTopLevelByTask(String taskId);

    List<java.util.Map<String, Object>> selectRepliesByParentId(String parentId);

    Optional<java.util.Map<String, Object>> findById(String id);

    void insert(java.util.Map<String, Object> data);

    void updateById(java.util.Map<String, Object> data);

    void deleteById(String id);

    void incrementLike(String id);

    void decrementLike(String id);
}

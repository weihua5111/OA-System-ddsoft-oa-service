package org.flowengine.community.domain.repository.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import java.util.Optional;

/**
 * 任务附件仓储接口
 */
public interface TaskAttachmentRepository {

    IPage<java.util.Map<String, Object>> selectPageByTask(Page<?> page, String taskId);

    List<java.util.Map<String, Object>> selectListByTask(String taskId);

    Optional<java.util.Map<String, Object>> findById(String id);

    void insert(java.util.Map<String, Object> data);

    void updateById(java.util.Map<String, Object> data);

    void deleteById(String id);

    int countByTask(String taskId);
}

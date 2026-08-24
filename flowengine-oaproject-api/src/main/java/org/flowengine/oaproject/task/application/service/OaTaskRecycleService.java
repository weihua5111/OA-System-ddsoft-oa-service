package org.flowengine.oaproject.task.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.oaproject.task.application.dto.OaTaskRecycleVO;

/**
 * 任务回收站服务（B-P1-03：软删列表/恢复/彻底删除）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskRecycleService {

    /**
     * 分页查询回收站任务。
     *
     * @param keyword 关键词（标题/任务ID，可空）
     * @param deptId  部门ID（可空）
     */
    IPage<OaTaskRecycleVO> listRecycle(String keyword, Long deptId, long pageNo, long pageSize);

    /**
     * 从回收站恢复任务（连带恢复直接软删子任务）。
     */
    void restore(Long id);

    /**
     * 彻底删除回收站中的任务（连带清理软删子任务与关联资源）。
     */
    void deleteForever(Long id);
}
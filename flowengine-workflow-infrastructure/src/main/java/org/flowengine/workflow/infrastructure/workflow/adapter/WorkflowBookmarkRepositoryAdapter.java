package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.WorkflowBookmark;
import org.flowengine.workflow.domain.repository.WorkflowBookmarkRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowBookmarkMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowBookmarkPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 书签仓储适配器（DDD Infrastructure 层）
 * <p>
 * 负责 WorkflowBookmarkPO 与领域模型 WorkflowBookmark 的逐字段互转，
 * 通过 WorkflowBookmarkMapper 操作 fe_workflow_bookmark 表。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class WorkflowBookmarkRepositoryAdapter implements WorkflowBookmarkRepository {

    private final WorkflowBookmarkMapper bookmarkMapper;

    @Override
    public List<WorkflowBookmark> selectByUserId(Long userId) {
        return bookmarkMapper.selectByUserId(userId).stream()
                .map(WorkflowBookmarkRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public WorkflowBookmark selectById(Long id) {
        return toDomain(bookmarkMapper.selectById(id));
    }

    @Override
    public int insert(WorkflowBookmark bookmark) {
        return bookmarkMapper.insert(toPO(bookmark));
    }

    @Override
    public int updateById(WorkflowBookmark bookmark) {
        return bookmarkMapper.updateById(toPO(bookmark));
    }

    @Override
    public int countByUserAndTarget(Long userId, String instId, String procId) {
        return bookmarkMapper.countByUserAndTarget(userId, instId, procId);
    }

    private static WorkflowBookmark toDomain(WorkflowBookmarkPO po) {
        if (po == null) {
            return null;
        }
        WorkflowBookmark bookmark = new WorkflowBookmark();
        bookmark.setId(po.getId());
        bookmark.setInstId(po.getInstId());
        bookmark.setProcId(po.getProcId());
        bookmark.setUserId(po.getUserId());
        bookmark.setBookmarkName(po.getBookmarkName());
        bookmark.setBookmarkUrl(po.getBookmarkUrl());
        bookmark.setBookmarkType(po.getBookmarkType());
        bookmark.setDescription(po.getDescription());
        bookmark.setDelFlag(po.getDelFlag());
        bookmark.setCreateTime(po.getCreateTime());
        bookmark.setUpdateTime(po.getUpdateTime());
        return bookmark;
    }

    private static WorkflowBookmarkPO toPO(WorkflowBookmark bookmark) {
        if (bookmark == null) {
            return null;
        }
        WorkflowBookmarkPO po = new WorkflowBookmarkPO();
        po.setId(bookmark.getId());
        po.setInstId(bookmark.getInstId());
        po.setProcId(bookmark.getProcId());
        po.setUserId(bookmark.getUserId());
        po.setBookmarkName(bookmark.getBookmarkName());
        po.setBookmarkUrl(bookmark.getBookmarkUrl());
        po.setBookmarkType(bookmark.getBookmarkType());
        po.setDescription(bookmark.getDescription());
        po.setDelFlag(bookmark.getDelFlag());
        po.setCreateTime(bookmark.getCreateTime());
        po.setUpdateTime(bookmark.getUpdateTime());
        return po;
    }
}

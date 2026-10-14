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

    /**
     * 20261014-A0-2 第 6 批：按实例ID + 用户ID查询书签（自定义 SQL 原样转发）。
     */
    @Override
    public List<WorkflowBookmark> selectByInstIdAndUserId(String instId, Long userId) {
        List<WorkflowBookmarkPO> poList = bookmarkMapper.selectByInstIdAndUserId(instId, userId);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(WorkflowBookmarkRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 20261014-A0-2 第 6 批：按主键删除书签（MyBatis-Plus deleteById 语义）。
     */
    @Override
    public int deleteById(Long id) {
        return bookmarkMapper.deleteById(id);
    }

    /**
     * 20261014-A0-2 第 6 批：新增书签并返回带回填主键的实例。
     * MP ASSIGN_ID 会把生成的主键回填到 PO 上，转回领域模型带给调用方。
     */
    @Override
    public WorkflowBookmark insertAndReturn(WorkflowBookmark bookmark) {
        WorkflowBookmarkPO po = toPO(bookmark);
        bookmarkMapper.insert(po);
        return toDomain(po);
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

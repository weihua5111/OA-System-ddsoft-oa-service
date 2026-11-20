package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.repository.TagRelRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtTagRelPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtTagRelMapper;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * 20261116-chenweihua：任务-标签关联仓储实现（ct 重构 T0-05）
 * ct_tag_rel 无 del_flag，解绑为物理删除。
 */
@Repository
@RequiredArgsConstructor
public class TagRelRepositoryImpl implements TagRelRepository {

    private final CtTagRelMapper mapper;

    @Override
    public void bind(Long taskId, Collection<Long> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        List<Long> existing = tagIdsOfTask(taskId);
        for (Long tagId : tagIds.stream().distinct().toList()) {
            if (existing.contains(tagId)) {
                continue;
            }
            CtTagRelPO po = new CtTagRelPO();
            po.setTaskId(taskId);
            po.setTagId(tagId);
            mapper.insert(po);
        }
    }

    @Override
    public List<Long> tagIdsOfTask(Long taskId) {
        LambdaQueryWrapper<CtTagRelPO> w = new LambdaQueryWrapper<>();
        w.eq(CtTagRelPO::getTaskId, taskId);
        return mapper.selectList(w).stream().map(CtTagRelPO::getTagId).toList();
    }

    @Override
    public List<Long> taskIdsOfTag(Long tagId) {
        LambdaQueryWrapper<CtTagRelPO> w = new LambdaQueryWrapper<>();
        w.eq(CtTagRelPO::getTagId, tagId);
        return mapper.selectList(w).stream().map(CtTagRelPO::getTaskId).toList();
    }

    @Override
    public int unbindByTaskId(Long taskId) {
        LambdaQueryWrapper<CtTagRelPO> w = new LambdaQueryWrapper<>();
        w.eq(CtTagRelPO::getTaskId, taskId);
        return mapper.delete(w);
    }
}
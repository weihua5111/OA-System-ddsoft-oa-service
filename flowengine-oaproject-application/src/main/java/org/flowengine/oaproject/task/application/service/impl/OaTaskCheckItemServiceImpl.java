package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckItemCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckItemVO;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckProgressVO;
import org.flowengine.oaproject.task.application.service.OaTaskCheckItemService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskChecklistPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskChecklistMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 任务检查事项服务实现（补齐空壳桩，真实持久化到 collab_task_checklist）。
 *
 * <p>接口参数以 content 承载检查项标题，持久化字段为 title；
 * checked：0未勾 1已勾；sortOrder 用于排序。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
public class OaTaskCheckItemServiceImpl implements OaTaskCheckItemService {

    private final CollabTaskChecklistMapper checklistMapper;

    public OaTaskCheckItemServiceImpl(CollabTaskChecklistMapper checklistMapper) {
        this.checklistMapper = checklistMapper;
    }

    @Override
    public List<OaTaskCheckItemVO> getCheckList(Long taskId) {
        return queryByTask(taskId).stream()
                .map(po -> new OaTaskCheckItemVO(
                        po.getId(),
                        po.getTitle(),
                        po.getChecked() != null && po.getChecked() == 1))
                .collect(Collectors.toList());
    }

    @Override
    public OaTaskCheckProgressVO getCheckProgress(Long taskId) {
        List<CollabTaskChecklistPO> list = queryByTask(taskId);
        int total = list.size();
        int checked = (int) list.stream()
                .filter(po -> po.getChecked() != null && po.getChecked() == 1).count();
        int percent = total == 0 ? 0 : Math.round(checked * 100f / total);
        return new OaTaskCheckProgressVO(total, checked, percent);
    }

    @Override
    public Long addCheckItem(OaTaskCheckItemCreateDTO dto, Long userId) {
        CollabTaskChecklistPO po = new CollabTaskChecklistPO();
        po.setTaskId(dto.taskId());
        po.setTitle(dto.content());
        po.setChecked(0);
        int maxSort = queryByTask(dto.taskId()).stream()
                .map(CollabTaskChecklistPO::getSortOrder)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .max().orElse(0);
        po.setSortOrder(maxSort + 1);
        po.setCreateBy(userId);
        checklistMapper.insert(po);
        return po.getId();
    }

    @Override
    public void updateCheckItem(Long id, String content, Long userId) {
        CollabTaskChecklistPO po = checklistMapper.selectById(id);
        if (po == null) {
            throw new org.flowengine.common.core.exception.ServiceException("检查项不存在: id=" + id);
        }
        po.setTitle(content);
        checklistMapper.updateById(po);
    }

    @Override
    public void toggleCheckItem(Long id, boolean isChecked, Long userId, String userName) {
        CollabTaskChecklistPO po = checklistMapper.selectById(id);
        if (po == null) {
            throw new org.flowengine.common.core.exception.ServiceException("检查项不存在: id=" + id);
        }
        po.setChecked(isChecked ? 1 : 0);
        checklistMapper.updateById(po);
    }

    @Override
    public void deleteCheckItem(Long id, Long userId) {
        checklistMapper.deleteById(id);
    }

    @Override
    public void reorderCheckItems(List<OaTaskCheckItemCreateDTO> items, Long userId) {
        if (items == null || items.isEmpty()) {
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            Long id = items.get(i).taskId();
            CollabTaskChecklistPO po = checklistMapper.selectById(id);
            if (po != null) {
                po.setSortOrder(i);
                checklistMapper.updateById(po);
            }
        }
    }

    @Override
    public void batchAddCheckItems(Long taskId, List<String> contents, Long userId) {
        if (contents == null || contents.isEmpty()) {
            return;
        }
        int maxSort = queryByTask(taskId).stream()
                .map(CollabTaskChecklistPO::getSortOrder)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .max().orElse(0);
        for (String content : contents) {
            CollabTaskChecklistPO po = new CollabTaskChecklistPO();
            po.setTaskId(taskId);
            po.setTitle(content);
            po.setChecked(0);
            po.setSortOrder(++maxSort);
            po.setCreateBy(userId);
            checklistMapper.insert(po);
        }
    }

    private List<CollabTaskChecklistPO> queryByTask(Long taskId) {
        return checklistMapper.selectList(new LambdaQueryWrapper<CollabTaskChecklistPO>()
                .eq(CollabTaskChecklistPO::getTaskId, taskId)
                .orderByAsc(CollabTaskChecklistPO::getSortOrder)
                .orderByAsc(CollabTaskChecklistPO::getId));
    }
}
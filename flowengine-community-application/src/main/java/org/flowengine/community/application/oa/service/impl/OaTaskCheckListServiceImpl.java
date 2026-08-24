package org.flowengine.community.application.oa.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.service.OaTaskCheckListService;
import org.flowengine.community.domain.repository.oa.TaskCheckListRepository;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * OA任务检查项服务实现
 */
@Service
@RequiredArgsConstructor
public class OaTaskCheckListServiceImpl implements OaTaskCheckListService {

    private final TaskCheckListRepository checkListRepository;
    private final OaCacheService cacheService;

    @Override
    public List<Map<String, Object>> findCheckList(String taskId) {
        return checkListRepository.selectListByTask(taskId);
    }

    @Override
    public Map<String, Object> findCheckItemDetail(String id) {
        return checkListRepository.findById(id).orElse(null);
    }

    @Override
    @Transactional
    public String addCheckItem(Map<String, Object> data, String userId) {
        String id = UUID.randomUUID().toString();
        data.put("id", id);
        data.put("createBy", userId);
        data.put("createTime", LocalDateTime.now());
        data.put("delFlag", "0");
        data.put("completed", 0);

        checkListRepository.insert(data);

        Object taskId = data.get("taskId");
        if (taskId != null) {
            cacheService.evictTaskDetailCache(taskId.toString());
        }
        return id;
    }

    @Override
    @Transactional
    public void updateCheckItem(String id, String content, String userId) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("content", content);
        data.put("updateBy", userId);
        data.put("updateTime", LocalDateTime.now());
        checkListRepository.updateById(data);
    }

    @Override
    @Transactional
    public void toggleCheckItem(String id, boolean isChecked, String userId, String userName) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("completed", isChecked ? 1 : 0);
        data.put("completedTime", isChecked ? LocalDateTime.now() : null);
        data.put("updateBy", userId);
        data.put("updateTime", LocalDateTime.now());
        checkListRepository.updateById(data);
    }

    @Override
    public Map<String, Object> countProgress(String taskId) {
        List<Map<String, Object>> items = checkListRepository.selectListByTask(taskId);
        int total = items.size();
        long completed = items.stream().filter(i -> Objects.equals(i.get("completed"), 1)).count();
        Map<String, Object> result = new HashMap<>();
        result.put("total", total);
        result.put("completed", completed);
        result.put("progress", total > 0 ? (int) (completed * 100 / total) : 0);
        return result;
    }

    @Override
    @Transactional
    public void reorderCheckItems(List<Map<String, Object>> items, String userId) {
        for (Map<String, Object> item : items) {
            item.put("updateBy", userId);
            item.put("updateTime", LocalDateTime.now());
            checkListRepository.updateById(item);
        }
    }

    @Override
    @Transactional
    public void deleteCheckItem(String id, String userId) {
        var existing = checkListRepository.findById(id).orElse(null);
        checkListRepository.deleteById(id);

        if (existing != null && existing.get("taskId") != null) {
            cacheService.evictTaskDetailCache(existing.get("taskId").toString());
        }
    }
}

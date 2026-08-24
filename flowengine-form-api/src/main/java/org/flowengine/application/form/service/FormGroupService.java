package org.flowengine.application.form.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.form.dto.FormDesignGroupSaveDTO;
import org.flowengine.domain.model.form.aggregate.FormDesignGroup;
import org.flowengine.domain.model.form.repository.FormDesignRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 表单分组服务 - FormDesignGroup操作
 * 按业务域拆分，单一职责
 *
 * @author 陈伟华 Refactor
 */
@Service
@RequiredArgsConstructor
public class FormGroupService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormGroupService.class);

    private final FormDesignRepository repository;

    @Transactional
    public boolean saveGroup(FormDesignGroupSaveDTO dto, String userId, String userName) {
        FormDesignGroup group;
        if (dto.getId() != null && !dto.getId().isEmpty()) {
            Optional<FormDesignGroup> existing = repository.findGroupById(dto.getId());
            if (existing.isPresent()) {
                group = existing.get();
                group.setName(dto.getName());
                group.setSortNo(dto.getSortNo());
                group.setUpdateUserId(userId);
                group.setUpdateUserName(userName);
                group.setUpdateTime(LocalDateTime.now());
            } else {
                return false;
            }
        } else {
            group = FormDesignGroup.create(dto.getName(), dto.getSortNo(), dto.getParentId());
            group.setCreateUserId(userId);
            group.setCreateUserName(userName);
        }
        repository.saveGroup(group);
        return true;
    }

    public List<FormDesignGroup> findAllGroups(String name, String parentId) {
        FormDesignGroup query = new FormDesignGroup();
        query.setName(name);
        query.setParentId(parentId);
        return repository.findAllGroups(query);
    }

    public List<Map<String, Object>> findGroupTree() {
        return repository.findGroupTree().stream()
                .map(this::convertGroupToMap)
                .toList();
    }

    public List<Map<String, Object>> findGroupTreeIndex() {
        return repository.findGroupTreeIndex().stream()
                .map(this::convertGroupToMap)
                .toList();
    }

    public List<Map<String, Object>> findGroupTreeMyInterest(String userId) {
        return repository.findGroupTreeByUserId(userId).stream()
                .map(this::convertGroupToMap)
                .toList();
    }

    @Transactional
    public boolean deleteGroup(String... ids) {
        for (String id : ids) {
            var opt = repository.findGroupById(id);
            if (opt.isPresent()) {
                var group = opt.get();
                String parentChain = group.getParentIds() + "-" + group.getId();
                repository.deleteChildren(parentChain);
            }
            repository.deleteGroup(id);
        }
        return true;
    }

    private Map<String, Object> convertGroupToMap(FormDesignGroup group) {
        Map<String, Object> map = new java.util.HashMap<>();
        map.put("id", group.getId() != null ? group.getId() : "");
        map.put("name", group.getName() != null ? group.getName() : "");
        map.put("sortNo", group.getSortNo() != null ? group.getSortNo() : 0);
        map.put("parentId", group.getParentId() != null ? group.getParentId() : "0");
        Integer num = repository.countByFormGroup(group.getId());
        map.put("num", num != null ? num : 0);
        if (group.getChildren() != null && !group.getChildren().isEmpty()) {
            map.put("children", group.getChildren().stream()
                    .map(this::convertGroupToMap)
                    .toList());
        } else {
            map.put("children", null);
        }
        return map;
    }
}

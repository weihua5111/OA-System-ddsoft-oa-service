package org.flowengine.home.application.home.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.home.domain.model.home.entity.FeUserGroupPO;
import org.flowengine.home.domain.model.home.mapper.FeUserGroupMapper;
import org.flowengine.home.domain.model.home.mapper.FeUserGroupUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户分组服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserGroupService {

    private final FeUserGroupMapper userGroupMapper;
    private final FeUserGroupUserMapper groupUserMapper;

    public List<FeUserGroupPO> getGroupList(String userId) {
        return userGroupMapper.selectByUserId(userId);
    }

    public FeUserGroupPO getGroupById(Long groupId) {
        return userGroupMapper.selectById(groupId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createGroup(String userId, String groupName, Integer sortOrder) {
        FeUserGroupPO group = new FeUserGroupPO();
        group.setUserId(userId);
        group.setGroupName(groupName);
        group.setParentId("0");
        group.setSortOrder(sortOrder != null ? sortOrder : 0);
        group.setDelFlag("0");
        group.setCreateBy(userId);
        group.setCreateTime(LocalDateTime.now());
        group.setUpdateBy(userId);
        group.setUpdateTime(LocalDateTime.now());
        group.setTenantCode("");
        userGroupMapper.insertGroup(group);
        return group.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean updateGroup(Long groupId, String userId, String groupName, Integer sortOrder) {
        FeUserGroupPO group = userGroupMapper.selectById(groupId);
        if (group == null) {
            return false;
        }
        group.setGroupName(groupName);
        if (sortOrder != null) {
            group.setSortOrder(sortOrder);
        }
        group.setUpdateBy(userId);
        group.setUpdateTime(LocalDateTime.now());
        return userGroupMapper.updateGroup(group) > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean deleteGroup(Long groupId, String userId) {
        return userGroupMapper.deleteGroup(groupId, userId) > 0;
    }

    public Map<String, Object> getGroupUsers(Long groupId, String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> users = groupUserMapper.selectUsersByGroupId(groupId, offset, pageSize);
        int total = groupUserMapper.countByGroupId(groupId);
        Map<String, Object> result = new HashMap<>();
        result.put("list", users);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean addUserToGroup(Long groupId, String userId, String createBy) {
        return groupUserMapper.insertGroupUser(groupId, userId, createBy) > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean removeUserFromGroup(Long groupId, String userId) {
        return groupUserMapper.deleteGroupUser(groupId, userId) > 0;
    }

    public List<Map<String, Object>> getGroupListWithCount(String userId) {
        List<FeUserGroupPO> groups = userGroupMapper.selectByUserId(userId);
        return groups.stream().map(g -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", g.getId());
            map.put("groupName", g.getGroupName());
            map.put("sortOrder", g.getSortOrder());
            map.put("userCount", groupUserMapper.countByGroupId(g.getId()));
            return map;
        }).toList();
    }
}

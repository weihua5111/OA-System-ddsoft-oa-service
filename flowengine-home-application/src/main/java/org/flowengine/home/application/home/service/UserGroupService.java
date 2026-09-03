package org.flowengine.home.application.home.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.home.domain.model.home.aggregate.UserGroup;
import org.flowengine.home.domain.model.home.view.UserGroupMemberView;
import org.flowengine.home.domain.repository.UserGroupRepository;
import org.flowengine.home.domain.repository.UserGroupUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户分组服务（应用层）。
 *
 * <p>分组本体由 {@link UserGroupRepository} 负责，成员关系由 {@link UserGroupUserRepository} 负责。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserGroupService {

    private final UserGroupRepository userGroupRepository;
    private final UserGroupUserRepository groupUserRepository;

    /** 列出该用户全部有效分组 */
    public List<UserGroup> getGroupList(String userId) {
        return userGroupRepository.findByUserId(userId);
    }

    /** 按主键查分组 */
    public UserGroup getGroupById(Long groupId) {
        return userGroupRepository.findById(groupId);
    }

    /** 创建分组，返回主键 */
    @Transactional(rollbackFor = Exception.class)
    public Long createGroup(String userId, String groupName, Integer sortOrder) {
        LocalDateTime now = LocalDateTime.now();
        UserGroup group = UserGroup.builder()
            .userId(userId)
            .groupName(groupName)
            .parentId("0")
            .sortOrder(sortOrder != null ? sortOrder : 0)
            .delFlag("0")
            .createBy(userId)
            .createTime(now)
            .updateBy(userId)
            .updateTime(now)
            .tenantCode("")
            .build();
        return userGroupRepository.save(group).getId();
    }

    /** 更新分组名称/排序 */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateGroup(Long groupId, String userId, String groupName, Integer sortOrder) {
        UserGroup group = userGroupRepository.findById(groupId);
        if (group == null) {
            return false;
        }
        group.setGroupName(groupName);
        if (sortOrder != null) {
            group.setSortOrder(sortOrder);
        }
        return userGroupRepository.update(group, userId);
    }

    /** 逻辑删除分组 */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteGroup(Long groupId, String userId) {
        return userGroupRepository.delete(groupId, userId);
    }

    /** 分页查询分组成员视图 */
    public Map<String, Object> getGroupUsers(Long groupId, String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<UserGroupMemberView> users = groupUserRepository.selectByGroupId(groupId, offset, pageSize);
        int total = groupUserRepository.countByGroupId(groupId);
        Map<String, Object> result = new HashMap<>();
        result.put("list", users);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    /** 加入分组（幂等） */
    @Transactional(rollbackFor = Exception.class)
    public boolean addUserToGroup(Long groupId, String userId, String createBy) {
        return groupUserRepository.add(groupId, userId, createBy);
    }

    /** 从分组移除 */
    @Transactional(rollbackFor = Exception.class)
    public boolean removeUserFromGroup(Long groupId, String userId) {
        return groupUserRepository.remove(groupId, userId);
    }

    /** 列出该用户分组及其成员数（用于选择器展示） */
    public List<Map<String, Object>> getGroupListWithCount(String userId) {
        List<UserGroup> groups = userGroupRepository.findByUserId(userId);
        List<Map<String, Object>> result = new ArrayList<>(groups.size());
        for (UserGroup g : groups) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", g.getId());
            map.put("groupName", g.getGroupName());
            map.put("sortOrder", g.getSortOrder());
            map.put("userCount", groupUserRepository.countByGroupId(g.getId()));
            result.add(map);
        }
        return result;
    }
}

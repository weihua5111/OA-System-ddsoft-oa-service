package org.flowengine.home.application.home.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.dept.aggregate.Dept;
import org.flowengine.domain.model.user.aggregate.User;
import org.flowengine.domain.repository.dept.DeptRepository;
import org.flowengine.domain.repository.user.UserRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户选择器服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserSelectorService {

    private final UserRepository userRepository;
    private final DeptRepository deptRepository;
    private final UserGroupService userGroupService;
    private final UserFavoriteService userFavoriteService;
    private final UserOftenService userOftenService;

    public List<Map<String, Object>> getDeptTree(String userId) {
        List<Map<String, Object>> tree = new ArrayList<>();

        List<Map<String, Object>> groups = userGroupService.getGroupListWithCount(userId);
        if (!groups.isEmpty()) {
            Map<String, Object> grpNode = new LinkedHashMap<>();
            grpNode.put("key", "$grp");
            grpNode.put("title", "收藏分组");
            grpNode.put("children", groups.stream().map(g -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("key", "$grp:" + g.get("id"));
                item.put("title", g.get("groupName"));
                item.put("count", g.get("userCount"));
                return item;
            }).toList());
            tree.add(grpNode);
        }

        Map<String, Object> oftenNode = new LinkedHashMap<>();
        oftenNode.put("key", "$often");
        oftenNode.put("title", "常用联系人");
        oftenNode.put("count", userOftenService.getOftenCount(userId));
        tree.add(oftenNode);

        Map<String, Object> deptNode = new LinkedHashMap<>();
        deptNode.put("key", "$dept");
        deptNode.put("title", "部门");
        deptNode.put("children", getAllDepts());
        tree.add(deptNode);

        return tree;
    }

    private List<Map<String, Object>> getAllDepts() {
        List<Map<String, Object>> depts = new ArrayList<>();
        try {
            Set<Long> deptIds = userRepository.findAllByStatus("0")
                .stream()
                .map(User::getDeptId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

            for (Long deptId : deptIds) {
                Map<String, Object> dept = new LinkedHashMap<>();
                dept.put("key", "$dept:" + deptId);
                dept.put("title", getDeptName(deptId));
                depts.add(dept);
            }
        } catch (Exception e) {
            log.error("[Selector] 获取部门列表失败", e);
        }
        return depts;
    }

    private String getDeptName(Long deptId) {
        if (deptId == null) {
            return "";
        }
        try {
            return deptRepository.findById(deptId)
                .map(Dept::getDeptName)
                .orElse("");
        } catch (Exception e) {
            log.trace("获取部门名称失败: deptId={}", deptId);
            return "";
        }
    }

    public Map<String, Object> getUserList(String userId, String type, String keyword, int pageNo, int pageSize) {
        if (type.startsWith("$often")) {
            return userOftenService.getOftenUsers(userId, keyword, pageNo, pageSize);
        } else if (type.startsWith("$fav")) {
            return userFavoriteService.getFavorites(userId, keyword, pageNo, pageSize);
        } else if (type.startsWith("$grp:")) {
            Long groupId = Long.parseLong(type.substring(5));
            return userGroupService.getGroupUsers(groupId, keyword, pageNo, pageSize);
        } else if (type.startsWith("$dept:")) {
            Long deptId = Long.parseLong(type.substring(6));
            return getDeptUsers(deptId, keyword, pageNo, pageSize);
        }
        return searchUsers(keyword, pageNo, pageSize);
    }

    private Map<String, Object> getDeptUsers(Long deptId, String keyword, int pageNo, int pageSize) {
        List<Map<String, Object>> users = new ArrayList<>();
        List<User> userList = userRepository.findByDeptId(deptId)
            .stream()
            .filter(User::isAvailable)
            .toList();

        if (keyword != null && !keyword.isEmpty()) {
            String kw = keyword.toLowerCase();
            userList = userList.stream()
                .filter(u -> (u.getUserName() != null && u.getUserName().toLowerCase().contains(kw))
                    || (u.getNickName() != null && u.getNickName().toLowerCase().contains(kw)))
                .toList();
        }

        int total = userList.size();
        int fromIndex = (pageNo - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, total);
        if (fromIndex < total) {
            userList = userList.subList(fromIndex, toIndex);
        } else {
            userList = List.of();
        }

        for (User u : userList) {
            users.add(Map.of(
                "userId", u.getId(),
                "userName", u.getUserName() != null ? u.getUserName() : "",
                "nickName", u.getNickName() != null ? u.getNickName() : "",
                "deptId", u.getDeptId() != null ? u.getDeptId() : 0L,
                "deptName", getDeptName(u.getDeptId()),
                "avatar", u.getAvatar() != null ? u.getAvatar() : "",
                "type", "dept"
            ));
        }

        Map<String, Object> result = new HashMap<>();
        result.put("list", users);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        result.put("total", total);
        return result;
    }

    private Map<String, Object> searchUsers(String keyword, int pageNo, int pageSize) {
        List<Map<String, Object>> users = new ArrayList<>();
        List<User> allUsers = userRepository.findAllByStatus("0");

        if (keyword != null && !keyword.isEmpty()) {
            String kw = keyword.toLowerCase();
            allUsers = allUsers.stream()
                .filter(u -> (u.getUserName() != null && u.getUserName().toLowerCase().contains(kw))
                    || (u.getNickName() != null && u.getNickName().toLowerCase().contains(kw))
                    || (u.getPhonenumber() != null && u.getPhonenumber().contains(kw)))
                .toList();
        }

        int total = allUsers.size();
        int fromIndex = (pageNo - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, total);
        List<User> pageUsers = fromIndex >= total ? List.of() : allUsers.subList(fromIndex, toIndex);

        for (User u : pageUsers) {
            users.add(Map.of(
                "userId", u.getId(),
                "userName", u.getUserName() != null ? u.getUserName() : "",
                "nickName", u.getNickName() != null ? u.getNickName() : "",
                "phonenumber", u.getPhonenumber() != null ? u.getPhonenumber() : "",
                "avatar", u.getAvatar() != null ? u.getAvatar() : "",
                "deptId", u.getDeptId() != null ? u.getDeptId() : 0L,
                "deptName", getDeptName(u.getDeptId()),
                "type", "user"
            ));
        }

        Map<String, Object> result = new HashMap<>();
        result.put("list", users);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        result.put("total", total);
        return result;
    }

    public Map<String, Object> getOnlineStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalOnline", 0);
        stats.put("totalUsers", 0);
        stats.put("onlineRate", "0%");
        return stats;
    }
}

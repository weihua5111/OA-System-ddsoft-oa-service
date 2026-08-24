package org.flowengine.community.domain.service.knowledge;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.infrastructure.community.persistence.KnowledgeColumnUserPO;
import org.flowengine.community.infrastructure.knowledge.mapper.KnowledgeColumnUserMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 知识栏目用户权限服务实现（Infrastructure Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeColumnUserServiceImpl implements KnowledgeColumnUserService {

    private final KnowledgeColumnUserMapper columnUserMapper;

    @Override
    public List<Map<String, Object>> findUsersByColumnId(String columnId) {
        return columnUserMapper.selectUsersByColumnId(columnId);
    }

    @Override
    public void deleteByColumnId(String columnId) {
        columnUserMapper.deleteByColumnId(columnId);
    }

    @Override
    public void batchSave(List<Map<String, Object>> users) {
        if (users == null || users.isEmpty()) return;
        List<KnowledgeColumnUserPO> poList = new ArrayList<>();
        for (Map<String, Object> u : users) {
            KnowledgeColumnUserPO po = new KnowledgeColumnUserPO();
            po.setId(toLong(u.get("id")));
            po.setColumnId((String) u.get("columnId"));
            po.setUserId((String) u.get("userId"));
            po.setUserName((String) u.get("userName"));
            po.setType((Integer) u.get("type"));
            po.setRemark((String) u.get("remark"));
            po.setCreateBy((String) u.get("createBy"));
            po.setCreateTime((java.time.LocalDateTime) u.get("createTime"));
            po.setUpdateBy((String) u.get("updateBy"));
            po.setUpdateTime((java.time.LocalDateTime) u.get("updateTime"));
            po.setDelFlag((String) u.get("delFlag"));
            poList.add(po);
        }
        columnUserMapper.batchInsert(poList);
    }

    @Override
    public boolean hasPermission(String columnId, String userId, Integer type) {
        return columnUserMapper.checkUserPermission(columnId, userId, type) > 0;
    }

    @Override
    public List<String> findColumnIdsByUserId(String userId) {
        return columnUserMapper.selectColumnIdsByUserId(userId);
    }

    private static Long toLong(Object value) {
        if (value == null) return null;
        if (value instanceof Long) return (Long) value;
        if (value instanceof Number) return ((Number) value).longValue();
        return Long.parseLong(value.toString());
    }
}

package org.flowengine.oaproject.task.infrastructure.ct.gateway;

import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.repository.UserNameGateway;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtUserMapper;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * 20261116-chenweihua：用户姓名网关实现（ct 重构 T0-06）
 */
@Component
@RequiredArgsConstructor
public class UserNameGatewayImpl implements UserNameGateway {

    private final CtUserMapper mapper;

    @Override
    public Map<Long, String> namesOf(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> result = new HashMap<>();
        for (Map<String, Object> row : mapper.selectNames(userIds.stream().distinct().toList())) {
            Object uid = row.get("user_id");
            Object name = row.get("nick_name");
            if (uid instanceof Number n && name != null && !name.toString().isBlank()) {
                result.put(n.longValue(), name.toString());
            }
        }
        return result;
    }
}
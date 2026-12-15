package org.flowengine.im.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImUserBlacklist;
import org.flowengine.im.domain.repository.ImUserBlacklistRepository;
import org.flowengine.im.infrastructure.mapper.ImUserBlacklistMapper;
import org.flowengine.im.infrastructure.persistence.converter.ImUserBlacklistConverter;
import org.flowengine.im.infrastructure.persistence.po.ImUserBlacklistPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * IM 用户黑名单Repository实现。
 * 20261206-chenweihua
 */
@Repository
@RequiredArgsConstructor
public class ImUserBlacklistRepositoryImpl implements ImUserBlacklistRepository {

    private final ImUserBlacklistMapper mapper;

    @Override
    public void add(String userId, String blockedUserId, String tenantId) {
        // 主键在这里生成，SQL 用 ON CONFLICT 兜底重复/并发拉黑（幂等）
        mapper.insertIgnore(UUID.randomUUID().toString().replace("-", ""), userId, blockedUserId, tenantId);
    }

    @Override
    public void remove(String userId, String blockedUserId) {
        mapper.delete(new LambdaQueryWrapper<ImUserBlacklistPO>()
                .eq(ImUserBlacklistPO::getUserId, userId)
                .eq(ImUserBlacklistPO::getBlockedUserId, blockedUserId));
    }

    @Override
    public boolean exists(String userId, String blockedUserId) {
        // 命中唯一索引 (user_id, blocked_user_id)，count 不回表读数据行
        return mapper.selectCount(new LambdaQueryWrapper<ImUserBlacklistPO>()
                .eq(ImUserBlacklistPO::getUserId, userId)
                .eq(ImUserBlacklistPO::getBlockedUserId, blockedUserId)) > 0;
    }

    @Override
    public List<ImUserBlacklist> findByUserId(String userId) {
        return mapper.selectList(new LambdaQueryWrapper<ImUserBlacklistPO>()
                        .eq(ImUserBlacklistPO::getUserId, userId)
                        .orderByDesc(ImUserBlacklistPO::getCreateTime))
                .stream()
                .map(ImUserBlacklistConverter::toDomain)
                .collect(Collectors.toList());
    }
}

package org.flowengine.home.infrastructure.home.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.home.domain.model.home.view.UserOftenSummary;
import org.flowengine.home.domain.repository.UserOftenRepository;
import org.flowengine.home.infrastructure.home.mapper.FeUserOftenMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 常用联系人仓储实现（基础设施层）。
 */
@Repository
@RequiredArgsConstructor
public class UserOftenRepositoryImpl implements UserOftenRepository {

    private final FeUserOftenMapper mapper;

    @Override
    public List<UserOftenSummary> selectByUserId(String userId, String keyword, int offset, int limit) {
        return mapper.selectOftenByUserId(userId, keyword, offset, limit);
    }

    @Override
    public int countByUserId(String userId) {
        return mapper.countByUserId(userId);
    }

    @Override
    public List<String> selectAllIdsByUserId(String userId) {
        return mapper.selectAllIdsByUserId(userId);
    }

    @Override
    public boolean exists(String userId, String oftenUserId) {
        return mapper.checkOftenExists(userId, oftenUserId) > 0;
    }

    @Override
    public boolean touchUseCount(String userId, String oftenUserId, LocalDateTime lastUseTime) {
        return mapper.updateUseCount(userId, oftenUserId, lastUseTime) > 0;
    }

    @Override
    public boolean add(String userId, String oftenUserId, String oftenUserName, String createBy) {
        return mapper.insertOften(userId, oftenUserId, oftenUserName, createBy) >= 0;
    }

    @Override
    public boolean remove(String userId, String oftenUserId) {
        return mapper.deleteOften(userId, oftenUserId) > 0;
    }

    @Override
    public boolean clear(String userId) {
        return mapper.clearOften(userId) > 0;
    }

    @Override
    public int replaceAll(String userId, List<String> userIds, String createBy) {
        // 先清空再批量 upsert；insert 阶段按 (userId, oftenUserId) 幂等
        mapper.clearOften(userId);
        if (userIds == null || userIds.isEmpty()) {
            return 0;
        }
        return mapper.batchInsertOften(userId, userIds, createBy);
    }
}

package org.flowengine.community.infrastructure.community.repository;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.CommunityActivityRepository;
import org.flowengine.community.domain.model.community.aggregate.CommunityActivity;
import org.flowengine.community.domain.model.community.aggregate.CommunityActivityRegistration;
import org.flowengine.community.infrastructure.community.mapper.CommunityActivityMapper;
import org.flowengine.community.infrastructure.community.mapper.CommunityActivityRegistrationMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityActivityRepository 的 infrastructure 实现。 */
@Repository
@RequiredArgsConstructor
public class CommunityActivityRepositoryImpl implements CommunityActivityRepository {

    private final org.flowengine.community.infrastructure.community.mapper.CommunityActivityMapper activityMapper;
    private final org.flowengine.community.infrastructure.community.mapper.CommunityActivityRegistrationMapper registrationMapper;

    @Override
    public List<Map<String, Object>> selectActivityList(String keyword, String status, int offset, int limit) {
        return activityMapper.selectActivityList(keyword, status, offset, limit);
    }

    @Override
    public int selectActivityListCount(String keyword, String status) {
        return activityMapper.selectActivityListCount(keyword, status);
    }

    @Override
    public List<Map<String, Object>> selectByUserId(String userId, int offset, int limit) {
        return activityMapper.selectByUserId(userId, offset, limit);
    }

    @Override
    public int selectCountByUserId(String userId) {
        return activityMapper.selectCountByUserId(userId);
    }

    @Override
    public int incrementParticipants(String activityId) {
        return activityMapper.incrementParticipants(activityId);
    }

    @Override
    public List<CommunityActivityRegistration> selectByActivityId(Long activityId) {
        return registrationMapper.selectByActivityId(activityId).stream().map(x -> BeanUtil.copyProperties(x, CommunityActivityRegistration.class)).toList();
    }

    @Override
    public List<CommunityActivityRegistration> selectByUserId(String userId) {
        return registrationMapper.selectByUserId(userId).stream().map(x -> BeanUtil.copyProperties(x, CommunityActivityRegistration.class)).toList();
    }

    @Override
    public CommunityActivityRegistration selectByActivityIdAndUserId(Long activityId, String userId) {
        return BeanUtil.copyProperties(registrationMapper.selectByActivityIdAndUserId(activityId, userId), CommunityActivityRegistration.class);
    }

    @Override
    public int countByActivityId(Long activityId) {
        return registrationMapper.countByActivityId(activityId);
    }

    // ===== 实体级通用持久化能力实现 =====
    @Override
    public CommunityActivity selectActivityById(Long id) {
        return BeanUtil.copyProperties(activityMapper.selectById(id), CommunityActivity.class);
    }

    @Override
    public int insertActivity(CommunityActivity entity) {
        return activityMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.CommunityActivityPO.class));
    }

    @Override
    public int insertRegistration(CommunityActivityRegistration entity) {
        return registrationMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.CommunityActivityRegistrationPO.class));
    }

}

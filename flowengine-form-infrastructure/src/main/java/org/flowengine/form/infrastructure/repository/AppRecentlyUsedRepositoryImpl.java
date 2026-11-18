package org.flowengine.form.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.form.domain.model.aggregate.AppRecentlyUsed;
import org.flowengine.form.domain.repository.AppRecentlyUsedRepository;
import org.flowengine.form.infrastructure.mapper.AppRecentlyUsedMapper;
import org.flowengine.infrastructure.form.persistence.AppRecentlyUsedPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 最近使用应用仓储实现
 *
 * @author 陈伟华
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AppRecentlyUsedRepositoryImpl implements AppRecentlyUsedRepository {

    private final AppRecentlyUsedMapper appRecentlyUsedMapper;

    @Override
    public List<String> findByUserId(String userId) {
        return appRecentlyUsedMapper.selectByUserId(userId).stream()
                .map(AppRecentlyUsedPO::getAppId)
                .collect(java.util.stream.Collectors.toList());
    }

    @Override
    public Object findByUserIdAndAppId(String userId, String appId) {
        return appRecentlyUsedMapper.selectByUserIdAndAppId(userId, appId);
    }

    @Override
    public int updateClickNums(String userId, String appId, Integer clickNums) {
        return appRecentlyUsedMapper.updateClickNums(userId, appId, clickNums);
    }

    @Override
    public int deleteByUserId(String userId) {
        return appRecentlyUsedMapper.deleteByUserId(userId);
    }

    @Override
    public void insert(String appId, String userId, String source) {
        AppRecentlyUsedPO po = new AppRecentlyUsedPO();
        po.setId(java.util.UUID.randomUUID().toString());
        po.setAppId(appId);
        po.setUserId(userId);
        po.setSource(source);
        po.setClickNums(1);
        po.setCreateTime(java.time.LocalDateTime.now());
        po.setUpdateTime(java.time.LocalDateTime.now());
        appRecentlyUsedMapper.insert(po);
    }

    @Override
    public void recordClick(String userId, String appId, String source) {
        // 20261118-chenweihua：id 只在首次插入时用到，冲突分支走 click_nums+1，
        // 由数据库 ON CONFLICT 原子完成，不做「先查再插/改」避免并发丢计数
        appRecentlyUsedMapper.upsertClick(java.util.UUID.randomUUID().toString(),
                userId, appId, source == null ? "" : source);
    }
}

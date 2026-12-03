package org.flowengine.filemanager.infrastructure.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.UserBrowse;
import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.repository.UserBrowseRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeUserBrowseMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeUserBrowsePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** UserBrowseRepository 的 infrastructure 实现。 */
@Repository
@RequiredArgsConstructor
public class UserBrowseRepositoryImpl implements UserBrowseRepository {

    private final org.flowengine.filemanager.infrastructure.filemanager.mapper.FeUserBrowseMapper browseMapper;

    @Override
    public int insert(UserBrowse po) {
        return browseMapper.insert(BeanUtil.copyProperties(po, FeUserBrowsePO.class));
    }

    @Override
    public int updateById(UserBrowse po) {
        return browseMapper.updateById(BeanUtil.copyProperties(po, FeUserBrowsePO.class));
    }

    @Override
    public int deleteById(Long id) {
        return browseMapper.deleteById(id);
    }

    @Override
    public UserBrowse selectById(Long id) {
        return BeanUtil.copyProperties(browseMapper.selectById(id), UserBrowse.class);
    }

    @Override
    public List<Map<String, Object>> selectBrowseHistory(String userId, String browseType, int offset, int limit) {
        return browseMapper.selectBrowseHistory(userId, browseType, offset, limit);
    }

    @Override
    public int countBrowseHistory(String userId) {
        return browseMapper.countBrowseHistory(userId);
    }

    @Override
    public int countBrowseHistoryByType(String userId, String browseType) {
        return browseMapper.countBrowseHistoryByType(userId, browseType);
    }

    @Override
    public int deleteByUserId(String userId) {
        return browseMapper.deleteByUserId(userId);
    }

    @Override
    public int deleteByUserIdAndType(String userId, String browseType) {
        return browseMapper.deleteByUserIdAndType(userId, browseType);
    }

    @Override
    public int deleteByUserIdAndBeforeTime(String userId, LocalDateTime beforeTime) {
        return browseMapper.deleteByUserIdAndBeforeTime(userId, beforeTime);
    }

    @Override
    public List<Map<String, Object>> selectRecentBrowseDistinct(String userId, int limit) {
        return browseMapper.selectRecentBrowseDistinct(userId, limit);
    }

    @Override
    public int countByBrowseId(String userId, Long browseId) {
        return browseMapper.countByBrowseId(userId, browseId);
    }

    @Override
    public List<Map<String, Object>> selectBrowseStatsByType(String userId) {
        return browseMapper.selectBrowseStatsByType(userId);
    }

    @Override
    public int insertBatch(List<UserBrowse> list) {
        return browseMapper.insertBatch(list.stream().map(x -> BeanUtil.copyProperties(x, FeUserBrowsePO.class)).toList());
    }
}

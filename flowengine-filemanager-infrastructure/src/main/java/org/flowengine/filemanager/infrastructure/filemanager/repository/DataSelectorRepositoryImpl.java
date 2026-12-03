package org.flowengine.filemanager.infrastructure.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.DataSelectorLog;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.DataSelectorUser;
import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.repository.DataSelectorRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeDataSelectorLogsMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeDataSelectorUserMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeDataSelectorLogsPO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeDataSelectorUserPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** DataSelectorRepository 的 infrastructure 实现。 */
@Repository
@RequiredArgsConstructor
public class DataSelectorRepositoryImpl implements DataSelectorRepository {

    private final org.flowengine.filemanager.infrastructure.filemanager.mapper.FeDataSelectorLogsMapper logsMapper;
    private final org.flowengine.filemanager.infrastructure.filemanager.mapper.FeDataSelectorUserMapper userMapper;

    @Override
    public DataSelectorLog selectById(Long id) {
        return BeanUtil.copyProperties(logsMapper.selectById(id), DataSelectorLog.class);
    }

    @Override
    public List<DataSelectorLog> selectLogsList(Long selectorId, String queryUserId, String keyword, LocalDateTime startTime, LocalDateTime endTime, int offset, int limit) {
        return logsMapper.selectLogsList(selectorId, queryUserId, keyword, startTime, endTime, offset, limit).stream().map(x -> BeanUtil.copyProperties(x, DataSelectorLog.class)).toList();
    }

    @Override
    public Integer selectLogsListCount(Long selectorId, String queryUserId, String keyword, LocalDateTime startTime, LocalDateTime endTime) {
        return logsMapper.selectLogsListCount(selectorId, queryUserId, keyword, startTime, endTime);
    }

    @Override
    public int insert(DataSelectorLog po) {
        return logsMapper.insert(BeanUtil.copyProperties(po, FeDataSelectorLogsPO.class));
    }

    @Override
    public int updateById(DataSelectorLog po) {
        return logsMapper.updateById(BeanUtil.copyProperties(po, FeDataSelectorLogsPO.class));
    }

    @Override
    public int deleteLogById(Long id) {
        return logsMapper.deleteById(id);
    }

    @Override
    public int deleteLogsBySelectorId(Long selectorId) {
        return logsMapper.deleteBySelectorId(selectorId);
    }

    @Override
    public int deleteOldLogs(int days) {
        return logsMapper.deleteOldLogs(days);
    }

    @Override
    public DataSelectorUser selectUserById(Long id) {
        return BeanUtil.copyProperties(userMapper.selectById(id), DataSelectorUser.class);
    }

    @Override
    public List<DataSelectorUser> selectBySelectorId(Long selectorId) {
        return userMapper.selectBySelectorId(selectorId).stream().map(x -> BeanUtil.copyProperties(x, DataSelectorUser.class)).toList();
    }

    @Override
    public DataSelectorUser selectBySelectorAndUser(Long selectorId, String userId) {
        return BeanUtil.copyProperties(userMapper.selectBySelectorAndUser(selectorId, userId), DataSelectorUser.class);
    }

    @Override
    public List<Long> selectSelectorsByUserId(String userId) {
        return userMapper.selectSelectorsByUserId(userId);
    }

    @Override
    public int insert(DataSelectorUser po) {
        return userMapper.insert(BeanUtil.copyProperties(po, FeDataSelectorUserPO.class));
    }

    @Override
    public int batchInsert(List<DataSelectorUser> list) {
        return userMapper.batchInsert(list.stream().map(x -> BeanUtil.copyProperties(x, FeDataSelectorUserPO.class)).toList());
    }

    @Override
    public int updateById(DataSelectorUser po) {
        return userMapper.updateById(BeanUtil.copyProperties(po, FeDataSelectorUserPO.class));
    }

    @Override
    public int deleteUserById(Long id) {
        return userMapper.deleteById(id);
    }

    @Override
    public int deleteUsersBySelectorId(Long selectorId) {
        return userMapper.deleteBySelectorId(selectorId);
    }

    @Override
    public int deleteBySelectorAndUser(Long selectorId, String userId) {
        return userMapper.deleteBySelectorAndUser(selectorId, userId);
    }
}

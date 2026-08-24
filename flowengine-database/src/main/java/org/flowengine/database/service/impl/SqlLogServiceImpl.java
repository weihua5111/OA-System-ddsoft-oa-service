package org.flowengine.database.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.database.domain.entity.SqlExecuteLog;
import org.flowengine.database.mapper.SqlLogMapper;
import org.flowengine.database.service.ISqlLogService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * SQL执行日志服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SqlLogServiceImpl extends ServiceImpl<SqlLogMapper, SqlExecuteLog>
        implements ISqlLogService {

    @Override
    public boolean saveLog(SqlExecuteLog log) {
        return save(log);
    }

    @Override
    public List<SqlExecuteLog> getByConnectionId(Long connectionId, Integer limit) {
        int actualLimit = limit != null ? limit : 50;
        return baseMapper.selectByConnectionId(connectionId, actualLimit);
    }

    @Override
    public List<SqlExecuteLog> getByUserId(Long userId, Integer limit) {
        int actualLimit = limit != null ? limit : 50;
        return baseMapper.selectByUserId(userId, actualLimit);
    }

    @Override
    public List<SqlExecuteLog> getRecent(Integer limit) {
        int actualLimit = limit != null ? limit : 50;
        return baseMapper.selectRecent(actualLimit);
    }

    @Override
    public List<SqlExecuteLog> getFailed(Integer limit) {
        int actualLimit = limit != null ? limit : 50;
        return baseMapper.selectFailed(actualLimit);
    }

    @Override
    public Long countByConnectionId(Long connectionId, Integer days) {
        int actualDays = days != null ? days : 30;
        return baseMapper.countByConnectionIdAndDays(connectionId, actualDays);
    }

    @Override
    public int cleanExpired(Long connectionId, Integer days) {
        int actualDays = days != null ? days : 90;
        return baseMapper.deleteExpired(connectionId, actualDays);
    }
}

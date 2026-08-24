package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeDataSelectorLogsMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeDataSelectorUserMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeDataSelectorLogsPO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeDataSelectorUserPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 20260603-数据选择器日志和用户管理服务
 * 对应j系统 HaoFileDataSelectorLogsService, HaoFileDataSelectorUserService
 */
@Slf4j
@Service
public class FeDataSelectorLogService {

    private final FeDataSelectorLogsMapper logsMapper;
    private final FeDataSelectorUserMapper userMapper;

    public FeDataSelectorLogService(FeDataSelectorLogsMapper logsMapper,
                                    FeDataSelectorUserMapper userMapper) {
        this.logsMapper = logsMapper;
        this.userMapper = userMapper;
    }

    // ==================== 日志操作 ====================

    /**
     * 20260603-记录查询日志
     * 对应j系统 HaoFileDataSelectorLogsService.add()
     */
    @Transactional(rollbackFor = Exception.class)
    public FeDataSelectorLogsPO addLog(String queryUserId, String queryUserName, String queryKeyword,
                                        String queryResult, Long selectorId, String selectorName, String createBy) {
        FeDataSelectorLogsPO po = new FeDataSelectorLogsPO();
        po.setQueryUserId(queryUserId);
        po.setQueryUserName(queryUserName);
        po.setQueryTime(LocalDateTime.now());
        po.setQueryKeyword(queryKeyword);
        po.setQueryResult(queryResult);
        po.setOrderId(selectorId);
        po.setSelectorName(selectorName);
        po.setCreateBy(createBy);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(createBy);
        po.setUpdateTime(LocalDateTime.now());
        po.setDelFlag("0");
        po.setTenantCode("0");

        logsMapper.insert(po);
        log.info("[DataSelectorLog] 记录日志成功: selectorId={}, userId={}, keyword={}", selectorId, queryUserId, queryKeyword);
        return po;
    }

    /**
     * 20260603-查询日志列表
     */
    public Map<String, Object> getLogsList(Long selectorId, String queryUserId, String keyword,
                                            String startDate, String endDate, int pageNo, int pageSize) {
        LocalDateTime startTime = startDate != null ? LocalDateTime.parse(startDate + " 00:00:00") : null;
        LocalDateTime endTime = endDate != null ? LocalDateTime.parse(endDate + " 23:59:59") : null;
        int offset = (pageNo - 1) * pageSize;

        List<FeDataSelectorLogsPO> list = logsMapper.selectLogsList(selectorId, queryUserId, keyword, startTime, endTime, offset, pageSize);
        int total = logsMapper.selectLogsListCount(selectorId, queryUserId, keyword, startTime, endTime);

        Map<String, Object> result = new java.util.HashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    /**
     * 20260603-删除日志
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteLog(Long logId) {
        int result = logsMapper.deleteById(logId);
        return result > 0;
    }

    /**
     * 20260603-删除选择器的所有日志
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteLogsBySelector(Long selectorId) {
        int result = logsMapper.deleteBySelectorId(selectorId);
        log.info("[DataSelectorLog] 删除选择器日志: selectorId={}, count={}", selectorId, result);
        return result;
    }

    /**
     * 20260603-清理过期日志
     */
    @Transactional(rollbackFor = Exception.class)
    public int cleanOldLogs(int days) {
        int result = logsMapper.deleteOldLogs(days);
        log.info("[DataSelectorLog] 清理过期日志: days={}, count={}", days, result);
        return result;
    }

    // ==================== 用户授权操作 ====================

    /**
     * 20260603-添加数据选择器授权用户
     */
    @Transactional(rollbackFor = Exception.class)
    public FeDataSelectorUserPO addUser(Long selectorId, String userId, String userName,
                                         String deptId, String deptName, String autoAssign, String createBy) {
        // 检查是否已存在
        FeDataSelectorUserPO exist = userMapper.selectBySelectorAndUser(selectorId, userId);
        if (exist != null) {
            log.warn("[DataSelectorUser] 用户已授权: selectorId={}, userId={}", selectorId, userId);
            return exist;
        }

        FeDataSelectorUserPO po = new FeDataSelectorUserPO();
        po.setSelectorId(selectorId);
        po.setUserId(userId);
        po.setUserName(userName);
        po.setDeptId(deptId);
        po.setDeptName(deptName);
        po.setAutoAssign(autoAssign != null ? autoAssign : "0");
        po.setCreateBy(createBy);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(createBy);
        po.setUpdateTime(LocalDateTime.now());
        po.setDelFlag("0");
        po.setTenantCode("0");

        userMapper.insert(po);
        log.info("[DataSelectorUser] 添加授权用户: selectorId={}, userId={}", selectorId, userId);
        return po;
    }

    /**
     * 20260603-批量添加授权用户
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchAddUsers(Long selectorId, List<FeDataSelectorUserPO> users, String createBy) {
        if (users == null || users.isEmpty()) {
            return 0;
        }

        for (FeDataSelectorUserPO user : users) {
            user.setSelectorId(selectorId);
            user.setCreateBy(createBy);
            user.setCreateTime(LocalDateTime.now());
            user.setUpdateBy(createBy);
            user.setUpdateTime(LocalDateTime.now());
            user.setDelFlag("0");
            user.setTenantCode("0");
            user.setAutoAssign(user.getAutoAssign() != null ? user.getAutoAssign() : "0");
        }

        userMapper.batchInsert(users);
        log.info("[DataSelectorUser] 批量添加授权用户: selectorId={}, count={}", selectorId, users.size());
        return users.size();
    }

    /**
     * 20260603-查询选择器的授权用户列表
     */
    public List<FeDataSelectorUserPO> getUsersBySelector(Long selectorId) {
        return userMapper.selectBySelectorId(selectorId);
    }

    /**
     * 20260603-查询用户有权限的选择器ID列表
     */
    public List<Long> getSelectorsByUser(String userId) {
        return userMapper.selectSelectorsByUserId(userId);
    }

    /**
     * 20260603-检查用户是否有权限访问选择器
     */
    public boolean hasPermission(Long selectorId, String userId) {
        FeDataSelectorUserPO po = userMapper.selectBySelectorAndUser(selectorId, userId);
        return po != null;
    }

    /**
     * 20260603-删除授权用户
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUser(Long userRelId) {
        int result = userMapper.deleteById(userRelId);
        return result > 0;
    }

    /**
     * 20260603-删除选择器的所有授权用户
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteUsersBySelector(Long selectorId) {
        int result = userMapper.deleteBySelectorId(selectorId);
        log.info("[DataSelectorUser] 删除选择器授权用户: selectorId={}, count={}", selectorId, result);
        return result;
    }

    /**
     * 20260603-根据选择器ID和用户ID删除授权
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUserBySelectorAndUser(Long selectorId, String userId) {
        int result = userMapper.deleteBySelectorAndUser(selectorId, userId);
        return result > 0;
    }
}

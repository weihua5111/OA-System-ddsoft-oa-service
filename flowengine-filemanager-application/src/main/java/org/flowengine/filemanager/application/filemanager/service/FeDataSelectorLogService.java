package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.filemanager.domain.model.filemanager.repository.DataSelectorRepository;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.DataSelectorLog;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.DataSelectorUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 对应j系统 HaoFileDataSelectorLogsService, HaoFileDataSelectorUserService
 */
@Slf4j
@Service
public class FeDataSelectorLogService {

    private final DataSelectorRepository dataSelectorRepository;

    public FeDataSelectorLogService(DataSelectorRepository dataSelectorRepository) {
        this.dataSelectorRepository = dataSelectorRepository;
    }

    // ==================== 日志操作 ====================

    /**
     * 对应j系统 HaoFileDataSelectorLogsService.add()
     */
    @Transactional(rollbackFor = Exception.class)
    public DataSelectorLog addLog(String queryUserId, String queryUserName, String queryKeyword,
                                        String queryResult, Long selectorId, String selectorName, String createBy) {
        DataSelectorLog po = new DataSelectorLog();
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

        dataSelectorRepository.insert(po);
        log.info("[DataSelectorLog] 记录日志成功: selectorId={}, userId={}, keyword={}", selectorId, queryUserId, queryKeyword);
        return po;
    }

    /**
     */
    public Map<String, Object> getLogsList(Long selectorId, String queryUserId, String keyword,
                                            String startDate, String endDate, int pageNo, int pageSize) {
        LocalDateTime startTime = startDate != null ? LocalDateTime.parse(startDate + " 00:00:00") : null;
        LocalDateTime endTime = endDate != null ? LocalDateTime.parse(endDate + " 23:59:59") : null;
        int offset = (pageNo - 1) * pageSize;

        List<DataSelectorLog> list = dataSelectorRepository.selectLogsList(selectorId, queryUserId, keyword, startTime, endTime, offset, pageSize);
        int total = dataSelectorRepository.selectLogsListCount(selectorId, queryUserId, keyword, startTime, endTime);

        Map<String, Object> result = new java.util.HashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteLog(Long logId) {
        int result = dataSelectorRepository.deleteLogById(logId);
        return result > 0;
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteLogsBySelector(Long selectorId) {
        int result = dataSelectorRepository.deleteLogsBySelectorId(selectorId);
        log.info("[DataSelectorLog] 删除选择器日志: selectorId={}, count={}", selectorId, result);
        return result;
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public int cleanOldLogs(int days) {
        int result = dataSelectorRepository.deleteOldLogs(days);
        log.info("[DataSelectorLog] 清理过期日志: days={}, count={}", days, result);
        return result;
    }

    // ==================== 用户授权操作 ====================

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public DataSelectorUser addUser(Long selectorId, String userId, String userName,
                                         String deptId, String deptName, String autoAssign, String createBy) {
        // 检查是否已存在
        DataSelectorUser exist = dataSelectorRepository.selectBySelectorAndUser(selectorId, userId);
        if (exist != null) {
            log.warn("[DataSelectorUser] 用户已授权: selectorId={}, userId={}", selectorId, userId);
            return exist;
        }

        DataSelectorUser po = new DataSelectorUser();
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

        dataSelectorRepository.insert(po);
        log.info("[DataSelectorUser] 添加授权用户: selectorId={}, userId={}", selectorId, userId);
        return po;
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchAddUsers(Long selectorId, List<DataSelectorUser> users, String createBy) {
        if (users == null || users.isEmpty()) {
            return 0;
        }

        for (DataSelectorUser user : users) {
            user.setSelectorId(selectorId);
            user.setCreateBy(createBy);
            user.setCreateTime(LocalDateTime.now());
            user.setUpdateBy(createBy);
            user.setUpdateTime(LocalDateTime.now());
            user.setDelFlag("0");
            user.setTenantCode("0");
            user.setAutoAssign(user.getAutoAssign() != null ? user.getAutoAssign() : "0");
        }

        dataSelectorRepository.batchInsert(users);
        log.info("[DataSelectorUser] 批量添加授权用户: selectorId={}, count={}", selectorId, users.size());
        return users.size();
    }

    /**
     */
    public List<DataSelectorUser> getUsersBySelector(Long selectorId) {
        return dataSelectorRepository.selectBySelectorId(selectorId);
    }

    /**
     */
    public List<Long> getSelectorsByUser(String userId) {
        return dataSelectorRepository.selectSelectorsByUserId(userId);
    }

    /**
     */
    public boolean hasPermission(Long selectorId, String userId) {
        DataSelectorUser po = dataSelectorRepository.selectBySelectorAndUser(selectorId, userId);
        return po != null;
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUser(Long userRelId) {
        int result = dataSelectorRepository.deleteUserById(userRelId);
        return result > 0;
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteUsersBySelector(Long selectorId) {
        int result = dataSelectorRepository.deleteUsersBySelectorId(selectorId);
        log.info("[DataSelectorUser] 删除选择器授权用户: selectorId={}, count={}", selectorId, result);
        return result;
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUserBySelectorAndUser(Long selectorId, String userId) {
        int result = dataSelectorRepository.deleteBySelectorAndUser(selectorId, userId);
        return result > 0;
    }
}

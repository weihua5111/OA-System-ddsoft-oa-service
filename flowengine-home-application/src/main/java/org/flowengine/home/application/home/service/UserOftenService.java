package org.flowengine.home.application.home.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.home.domain.model.home.view.UserOftenSummary;
import org.flowengine.home.domain.repository.UserOftenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户常用联系人服务（应用层）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserOftenService {

    private final UserOftenRepository oftenRepository;

    /** 分页查询用户常用联系人视图 */
    public Map<String, Object> getOftenUsers(String userId, String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<UserOftenSummary> list = oftenRepository.selectByUserId(userId, keyword, offset, pageSize);
        int total = oftenRepository.countByUserId(userId);
        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    /**
     * 添加常用：仓储层 ON CONFLICT 自动 use_count+1，无需应用层二次刷新。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addOftenUser(String userId, String oftenUserId, String oftenUserName, String createBy) {
        if (oftenRepository.exists(userId, oftenUserId)) {
            return oftenRepository.touchUseCount(userId, oftenUserId, LocalDateTime.now());
        }
        return oftenRepository.add(userId, oftenUserId, oftenUserName, createBy);
    }

    /** 移除单个常用 */
    @Transactional(rollbackFor = Exception.class)
    public boolean removeOftenUser(String userId, String oftenUserId) {
        return oftenRepository.remove(userId, oftenUserId);
    }

    /** 整体替换用户的常用名单（清空再批量） */
    @Transactional(rollbackFor = Exception.class)
    public boolean setOftenUsers(String userId, List<String> userIds, String createBy) {
        // 即便空名单也需要把现有 del_flag='1'；返回 true 仅表示 SQL 正常完成
        return oftenRepository.replaceAll(userId, userIds, createBy) >= 0;
    }

    /** 常用联系人总数 */
    public int getOftenCount(String userId) {
        return oftenRepository.countByUserId(userId);
    }

    /** 20261201-chenweihua：取全部有效常用 ID（字符串形态，与缓存值归一化口径一致） */
    public List<String> getAllUserIds(String userId) {
        return oftenRepository.selectAllIdsByUserId(userId);
    }
}

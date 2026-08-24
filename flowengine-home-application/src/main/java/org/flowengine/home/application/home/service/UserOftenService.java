package org.flowengine.home.application.home.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.home.domain.model.home.mapper.FeUserOftenMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户常用联系人服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserOftenService {

    private final FeUserOftenMapper oftenMapper;

    public Map<String, Object> getOftenUsers(String userId, String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = oftenMapper.selectOftenByUserId(userId, keyword, offset, pageSize);
        int total = oftenMapper.countByUserId(userId);
        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean addOftenUser(String userId, String oftenUserId, String oftenUserName, String createBy) {
        int exists = oftenMapper.checkOftenExists(userId, oftenUserId);
        if (exists > 0) {
            oftenMapper.updateUseCount(userId, oftenUserId, LocalDateTime.now());
            return true;
        }
        return oftenMapper.insertOften(userId, oftenUserId, oftenUserName, createBy) > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean removeOftenUser(String userId, String oftenUserId) {
        return oftenMapper.deleteOften(userId, oftenUserId) > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean setOftenUsers(String userId, List<String> userIds, String createBy) {
        if (userIds == null || userIds.isEmpty()) {
            oftenMapper.clearOften(userId);
            return true;
        }
        oftenMapper.clearOften(userId);
        return oftenMapper.batchInsertOften(userId, userIds, createBy) > 0;
    }

    public int getOftenCount(String userId) {
        return oftenMapper.countByUserId(userId);
    }
}

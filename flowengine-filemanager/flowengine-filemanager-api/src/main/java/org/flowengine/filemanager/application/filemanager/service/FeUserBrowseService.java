package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeUserBrowseMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeUserBrowsePO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260603-用户浏览足迹服务
 */
@Slf4j
@Service
public class FeUserBrowseService {

    private final FeUserBrowseMapper browseMapper;

    public FeUserBrowseService(FeUserBrowseMapper browseMapper) {
        this.browseMapper = browseMapper;
    }

    /**
     * 20260603-记录浏览足迹
     *
     * @param userId       用户ID
     * @param browseType   浏览类型: file/folder/library
     * @param browseId     被浏览对象ID
     * @param ipAddress    IP地址
     * @param deviceType   设备类型: pc/mobile/tablet
     * @param userAgent    浏览器UserAgent
     * @return 浏览记录ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long recordBrowse(String userId, String browseType, Long browseId,
                            String ipAddress, String deviceType, String userAgent) {
        FeUserBrowsePO po = new FeUserBrowsePO();
        po.setUserId(userId);
        po.setBrowseType(browseType);
        po.setBrowseId(browseId);
        po.setBrowseTime(LocalDateTime.now());
        po.setIpAddress(ipAddress);
        po.setDeviceType(deviceType != null ? deviceType : FeUserBrowsePO.DEVICE_TYPE_PC);
        po.setUserAgent(userAgent);
        po.setBrowseDuration(0);
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        po.setDelFlag("0");

        browseMapper.insert(po);
        log.info("[浏览足迹] 记录成功: userId={}, browseType={}, browseId={}", userId, browseType, browseId);
        return po.getId();
    }

    /**
     * 20260603-记录文件浏览足迹（自动识别设备类型）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long recordFileBrowse(String userId, Long fileId, String ipAddress, String userAgent) {
        String deviceType = detectDeviceType(userAgent);
        return recordBrowse(userId, FeUserBrowsePO.BROWSE_TYPE_FILE, fileId, ipAddress, deviceType, userAgent);
    }

    /**
     * 20260603-记录文件夹浏览足迹
     */
    @Transactional(rollbackFor = Exception.class)
    public Long recordFolderBrowse(String userId, Long folderId, String ipAddress, String userAgent) {
        String deviceType = detectDeviceType(userAgent);
        return recordBrowse(userId, FeUserBrowsePO.BROWSE_TYPE_FOLDER, folderId, ipAddress, deviceType, userAgent);
    }

    /**
     * 20260603-记录知识库浏览足迹
     */
    @Transactional(rollbackFor = Exception.class)
    public Long recordLibraryBrowse(String userId, Long libraryId, String ipAddress, String userAgent) {
        String deviceType = detectDeviceType(userAgent);
        return recordBrowse(userId, FeUserBrowsePO.BROWSE_TYPE_LIBRARY, libraryId, ipAddress, deviceType, userAgent);
    }

    /**
     * 20260603-获取浏览历史（分页）
     *
     * @param userId    用户ID
     * @param browseType 浏览类型（可选）
     * @param pageNo    页码
     * @param pageSize  每页条数
     * @return 分页结果
     */
    public Map<String, Object> getBrowseHistory(String userId, String browseType, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = browseMapper.selectBrowseHistory(userId, browseType, offset, pageSize);
        int total = browseType != null && !browseType.isEmpty()
                ? browseMapper.countBrowseHistoryByType(userId, browseType)
                : browseMapper.countBrowseHistory(userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260603-获取最近浏览记录（去重）
     */
    public List<Map<String, Object>> getRecentBrowse(String userId, int limit) {
        return browseMapper.selectRecentBrowseDistinct(userId, limit);
    }

    /**
     * 20260603-清除用户所有浏览历史
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean clearBrowseHistory(String userId) {
        browseMapper.deleteByUserId(userId);
        log.info("[浏览足迹] 清除成功: userId={}", userId);
        return true;
    }

    /**
     * 20260603-清除用户指定类型的浏览历史
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean clearBrowseHistoryByType(String userId, String browseType) {
        browseMapper.deleteByUserIdAndType(userId, browseType);
        log.info("[浏览足迹] 清除成功: userId={}, browseType={}", userId, browseType);
        return true;
    }

    /**
     * 20260603-清除用户指定天数之前的浏览历史
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean clearOldBrowseHistory(String userId, int days) {
        LocalDateTime beforeTime = LocalDateTime.now().minusDays(days);
        browseMapper.deleteByUserIdAndBeforeTime(userId, beforeTime);
        log.info("[浏览足迹] 清除旧记录成功: userId={}, beforeTime={}", userId, beforeTime);
        return true;
    }

    /**
     * 20260603-获取浏览统计（按类型）
     */
    public Map<String, Object> getBrowseStats(String userId) {
        List<Map<String, Object>> stats = browseMapper.selectBrowseStatsByType(userId);
        Map<String, Object> result = new HashMap<>();
        result.put("stats", stats);
        for (Map<String, Object> stat : stats) {
            result.put((String) stat.get("browseType"), stat.get("count"));
        }
        return result;
    }

    /**
     * 20260603-更新浏览时长
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateBrowseDuration(Long browseId, Integer duration, String userId) {
        FeUserBrowsePO po = browseMapper.selectById(browseId);
        if (po != null && userId.equals(po.getUserId())) {
            po.setBrowseDuration(duration);
            po.setUpdateTime(LocalDateTime.now());
            po.setUpdateBy(userId);
            browseMapper.updateById(po);
            return true;
        }
        return false;
    }

    /**
     * 20260603-根据UserAgent检测设备类型
     */
    private String detectDeviceType(String userAgent) {
        if (userAgent == null || userAgent.isEmpty()) {
            return FeUserBrowsePO.DEVICE_TYPE_PC;
        }
        String ua = userAgent.toLowerCase();
        if (ua.contains("mobile") || ua.contains("android") || ua.contains("iphone")) {
            if (ua.contains("ipad") || ua.contains("tablet")) {
                return FeUserBrowsePO.DEVICE_TYPE_TABLET;
            }
            return FeUserBrowsePO.DEVICE_TYPE_MOBILE;
        }
        return FeUserBrowsePO.DEVICE_TYPE_PC;
    }

    /**
     * 20260603-获取单条浏览记录
     */
    public FeUserBrowsePO getBrowseById(Long id) {
        return browseMapper.selectById(id);
    }
}

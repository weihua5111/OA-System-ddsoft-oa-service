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
 */
@Slf4j
@Service
public class FeUserBrowseService {

    private final FeUserBrowseMapper browseMapper;

    public FeUserBrowseService(FeUserBrowseMapper browseMapper) {
        this.browseMapper = browseMapper;
    }

    /**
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
     */
    @Transactional(rollbackFor = Exception.class)
    public Long recordFileBrowse(String userId, Long fileId, String ipAddress, String userAgent) {
        String deviceType = detectDeviceType(userAgent);
        return recordBrowse(userId, FeUserBrowsePO.BROWSE_TYPE_FILE, fileId, ipAddress, deviceType, userAgent);
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public Long recordFolderBrowse(String userId, Long folderId, String ipAddress, String userAgent) {
        String deviceType = detectDeviceType(userAgent);
        return recordBrowse(userId, FeUserBrowsePO.BROWSE_TYPE_FOLDER, folderId, ipAddress, deviceType, userAgent);
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public Long recordLibraryBrowse(String userId, Long libraryId, String ipAddress, String userAgent) {
        String deviceType = detectDeviceType(userAgent);
        return recordBrowse(userId, FeUserBrowsePO.BROWSE_TYPE_LIBRARY, libraryId, ipAddress, deviceType, userAgent);
    }

    /**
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
     */
    public List<Map<String, Object>> getRecentBrowse(String userId, int limit) {
        return browseMapper.selectRecentBrowseDistinct(userId, limit);
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean clearBrowseHistory(String userId) {
        browseMapper.deleteByUserId(userId);
        log.info("[浏览足迹] 清除成功: userId={}", userId);
        return true;
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean clearBrowseHistoryByType(String userId, String browseType) {
        browseMapper.deleteByUserIdAndType(userId, browseType);
        log.info("[浏览足迹] 清除成功: userId={}, browseType={}", userId, browseType);
        return true;
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean clearOldBrowseHistory(String userId, int days) {
        LocalDateTime beforeTime = LocalDateTime.now().minusDays(days);
        browseMapper.deleteByUserIdAndBeforeTime(userId, beforeTime);
        log.info("[浏览足迹] 清除旧记录成功: userId={}, beforeTime={}", userId, beforeTime);
        return true;
    }

    /**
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
     */
    public FeUserBrowsePO getBrowseById(Long id) {
        return browseMapper.selectById(id);
    }
}

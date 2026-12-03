package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.UserBrowse;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** UserBrowseRepository（domain 端口）。 */
public interface UserBrowseRepository {

    int insert(UserBrowse po);
    int updateById(UserBrowse po);
    int deleteById(Long id);
    UserBrowse selectById(Long id);
    List<Map<String, Object>> selectBrowseHistory(String userId, String browseType, int offset, int limit);
    int countBrowseHistory(String userId);
    int countBrowseHistoryByType(String userId, String browseType);
    int deleteByUserId(String userId);
    int deleteByUserIdAndType(String userId, String browseType);
    int deleteByUserIdAndBeforeTime(String userId, LocalDateTime beforeTime);
    List<Map<String, Object>> selectRecentBrowseDistinct(String userId, int limit);
    int countByBrowseId(String userId, Long browseId);
    List<Map<String, Object>> selectBrowseStatsByType(String userId);
    int insertBatch(List<UserBrowse> list);
}

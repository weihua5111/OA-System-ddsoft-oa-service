package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.util.List;
import java.util.Map;

/**
 * 平台管理服务接口（Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaPlatformDomainService {

    IPage<Object> findPlatformPage(String keyword, Integer status, String type, String level,
                                   String deployMode, String categoryId, String ownerDeptId,
                                   Integer isRecommend, Integer isHot, int pageNo, int pageSize);

    Object findPlatformById(String id);

    Map<String, Object> findPlatformDetailWithContent(String id);

    List<Object> findPlatformDetails(String platformId);

    List<Object> findRecommendPlatforms(int limit);

    List<Object> findHotPlatforms(int limit);

    String createPlatform(Map<String, Object> data, String userId);

    void updatePlatform(Map<String, Object> data, String userId);

    void deletePlatform(String id, String userId);

    void updatePlatformStatus(String id, Integer status);

    void incrementViewCount(String id);

    void incrementUseCount(String id);

    Map<String, Object> getPlatformStat(String categoryId, String ownerDeptId);

    String addPlatformDetail(Map<String, Object> data, String userId);

    void updatePlatformDetail(Map<String, Object> data, String userId);

    void deletePlatformDetail(String id);

    void updateOnlineCount(String platformId, Integer count);

    void recordDowntime(String platformId);
}

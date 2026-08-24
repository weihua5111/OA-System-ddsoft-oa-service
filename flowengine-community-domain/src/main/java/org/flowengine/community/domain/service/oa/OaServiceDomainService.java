package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.util.List;
import java.util.Map;

/**
 * 服务管理服务接口（Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaServiceDomainService {

    IPage<Object> findServicePage(String keyword, Integer status, String type, String level,
                                  String categoryId, Integer isRecommend, Integer isHot,
                                  Integer isNew, Integer isFree, int pageNo, int pageSize);

    Object findServiceById(String id);

    Map<String, Object> findServiceDetailWithContent(String id);

    List<Object> findServiceDetails(String serviceId);

    List<Object> findRecommendServices(int limit);

    List<Object> findHotServices(int limit);

    List<Object> findNewServices(int limit);

    String createService(Map<String, Object> data, String userId);

    void updateService(Map<String, Object> data, String userId);

    void deleteService(String id, String userId);

    void updateServiceStatus(String id, Integer status);

    void incrementViewCount(String id);

    void incrementUseCount(String id);

    void favoriteService(String id);

    void unfavoriteService(String id);

    Map<String, Object> getServiceStat(String categoryId);

    String addServiceDetail(Map<String, Object> data, String userId);

    void updateServiceDetail(Map<String, Object> data, String userId);

    void deleteServiceDetail(String id);
}

package org.flowengine.community.domain.service.oa;

import java.util.List;
import java.util.Map;

/**
 * 专题分类管理服务接口（Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaSpecialClassifyDomainService {

    List<Object> findByColumnId(String columnId);

    List<Object> findEnabledClassifies();

    Object findClassifyById(String id);

    List<Object> findAllClassifies();

    String createClassify(Map<String, Object> data, String userId);

    void updateClassify(String id, Map<String, Object> data, String userId);

    void deleteClassify(Long id);
}

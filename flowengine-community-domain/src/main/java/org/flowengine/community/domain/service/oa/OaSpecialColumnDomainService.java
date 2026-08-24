package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;

/**
 * 专题栏目管理服务接口（Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaSpecialColumnDomainService {

    java.util.List<Object> findEnabledColumns();

    Object findColumnById(String id);

    java.util.List<Object> findAllColumns();

    String createColumn(java.util.Map<String, Object> data, String userId);

    void updateColumn(String id, java.util.Map<String, Object> data, String userId);

    void deleteColumn(Long id);
}

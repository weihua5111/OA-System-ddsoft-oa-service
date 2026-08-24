package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.util.List;
import java.util.Map;

/**
 * 服务专题管理服务接口（Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaServiceSpecialDomainService {

    IPage<Object> findServiceSpecialPage(Map<String, Object> query);

    IPage<Object> findAllServiceSpecialPage(int pageNo, int pageSize);

    Object findServiceSpecialById(String id);

    List<Object> findAllServiceSpecial();

    Long createServiceSpecial(Map<String, Object> data, String userId);

    void updateServiceSpecial(Map<String, Object> data, String userId);

    void deleteServiceSpecial(String id, String userId);

    long getServiceSpecialCount();
}

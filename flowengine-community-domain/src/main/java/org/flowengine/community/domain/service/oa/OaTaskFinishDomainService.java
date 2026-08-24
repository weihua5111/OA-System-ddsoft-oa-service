package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.community.domain.dto.OaTaskFinishDTO;

import java.util.List;
import java.util.Map;

/**
 * OA任务完成历史服务接口（Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskFinishDomainService {

    IPage<OaTaskFinishDTO> findFinishPage(String taskId, int pageNo, int pageSize);

    List<OaTaskFinishDTO> findFinishList(String taskId);

    OaTaskFinishDTO findFinishDetail(String id);

    IPage<OaTaskFinishDTO> findUserFinishPage(String userId, int pageNo, int pageSize);

    IPage<OaTaskFinishDTO> findPendingAuditPage(int pageNo, int pageSize);

    String submitFinish(Map<String, Object> data, String userId);

    void auditFinish(String id, Map<String, Object> data);

    void deleteFinish(String id, String userId);

    int countFinishTimes(String taskId);

    OaTaskFinishDTO findLatestFinish(String taskId);
}

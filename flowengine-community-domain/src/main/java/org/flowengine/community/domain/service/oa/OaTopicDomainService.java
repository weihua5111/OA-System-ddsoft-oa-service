package org.flowengine.community.domain.service.oa;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.community.domain.vo.TopicVO;

/**
 * OA专题服务接口（Domain Service）
 *
 */
public interface OaTopicDomainService {

    PageResult<TopicVO> findTopicPage(String keyword, String type, String status, int pageNo, int pageSize);

    TopicVO findTopicDetail(String id);

    void incrementViewCount(String id);
}

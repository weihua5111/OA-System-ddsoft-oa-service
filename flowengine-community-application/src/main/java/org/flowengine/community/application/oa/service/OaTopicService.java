package org.flowengine.community.application.oa.service;

import org.flowengine.domain.model.common.PageResult;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.service.oa.OaTopicDomainService;
import org.flowengine.community.domain.vo.TopicVO;
import org.springframework.stereotype.Service;

/**
 * OA专题服务 - 应用层门面，委托给 DomainService
 *
 */
@Service
@RequiredArgsConstructor
public class OaTopicService {

    private final OaTopicDomainService topicDomainService;

    @SuppressWarnings("unchecked")
    public PageResult<TopicVO> findTopicPage(String keyword, String type, String status, int pageNo, int pageSize) {
        return topicDomainService.findTopicPage(keyword, type, status, pageNo, pageSize);
    }

    public TopicVO findTopicDetail(String id) {
        return (TopicVO) topicDomainService.findTopicDetail(id);
    }
}

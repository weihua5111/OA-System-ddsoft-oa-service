package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.service.oa.OaTopicDomainService;
import org.flowengine.community.domain.vo.TopicVO;
import org.springframework.stereotype.Service;

/**
 * OA专题服务 - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OaTopicService {

    private final OaTopicDomainService topicDomainService;

    @SuppressWarnings("unchecked")
    public IPage<TopicVO> findTopicPage(String keyword, String type, String status, int pageNo, int pageSize) {
        return (IPage<TopicVO>) topicDomainService.findTopicPage(keyword, type, status, pageNo, pageSize);
    }

    public TopicVO findTopicDetail(String id) {
        return (TopicVO) topicDomainService.findTopicDetail(id);
    }
}

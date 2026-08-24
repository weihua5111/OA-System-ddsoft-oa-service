package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.community.domain.vo.TopicVO;

/**
 * OA专题服务接口（Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTopicDomainService {

    IPage<TopicVO> findTopicPage(String keyword, String type, String status, int pageNo, int pageSize);

    TopicVO findTopicDetail(String id);

    void incrementViewCount(String id);
}

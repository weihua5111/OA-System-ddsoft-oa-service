package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.domain.model.common.PageResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.domain.vo.TopicVO;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.flowengine.community.domain.service.oa.OaTopicDomainService;
import org.flowengine.community.infrastructure.oa.mapper.OaTopicMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaTopicPO;
import org.springframework.stereotype.Service;

/**
 * OA专题服务实现（Infrastructure Domain Service）
 *
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaTopicDomainServiceImpl implements OaTopicDomainService {

    private final OaTopicMapper topicMapper;
    private final OaCacheService cacheService;

    @Override
    public PageResult<TopicVO> findTopicPage(String keyword, String type, String status, int pageNo, int pageSize) {
        String cacheKey = String.format("topic:list:%s:%s:%s:%d:%d", keyword, type, status, pageNo, pageSize);

        var cached = cacheService.getTopicListFromL1(cacheKey);
        if (cached != null) {
            return OaPageResults.fromTyped((IPage<TopicVO>) cached);
        }

        long start = System.currentTimeMillis();
        var page = topicMapper.selectTopicPage(new Page<>(pageNo, pageSize), keyword, type, status);
        log.info("Topic query, cost={}ms", System.currentTimeMillis() - start);

        cacheService.setTopicListToL1(cacheKey, page);
        return OaPageResults.fromTyped((IPage<TopicVO>) (IPage<?>) page);
    }

    @Override
    public TopicVO findTopicDetail(String id) {
        var cached = cacheService.getTopicDetailFromL1(id);
        if (cached != null) {
            return (TopicVO) cached;
        }

        var topic = topicMapper.selectTopicDetailById(id);
        if (topic != null) {
            TopicVO vo = poToVo(topic);
            cacheService.setTopicDetailToL1(id, vo);
            topicMapper.incrementViewCount(id);
            return vo;
        }
        return null;
    }

    @Override
    public void incrementViewCount(String id) {
        topicMapper.incrementViewCount(id);
    }

    private TopicVO poToVo(OaTopicPO po) {
        if (po == null) return null;
        TopicVO vo = new TopicVO();
        vo.setId(po.getId() != null ? String.valueOf(po.getId()) : null);
        vo.setTitle(po.getTitle());
        vo.setSummary(po.getSummary());
        vo.setContent(po.getContent());
        vo.setType(po.getType());
        vo.setCoverImage(po.getCoverImage());
        vo.setStatus(po.getStatus());
        vo.setViewCount(po.getViewCount());
        vo.setPublishTime(po.getPublishTime());
        vo.setSort(po.getSort());
        vo.setCreateBy(po.getCreateBy());
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateBy(po.getUpdateBy());
        vo.setUpdateTime(po.getUpdateTime());
        return vo;
    }
}

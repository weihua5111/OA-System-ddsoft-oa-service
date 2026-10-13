package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.portal.SearchHistory;
import org.flowengine.workflow.domain.repository.SearchHistoryRepository;
import org.flowengine.workflow.infrastructure.portal.mapper.SearchHistoryMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.SearchHistoryPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 搜索历史仓储适配器（DDD Infrastructure 层）
 * 通过 SearchHistoryMapper 操作 fe_search_history 表。
 * <p>
 * 20261013-A0-2 lane 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 口径一字不加不减——
 * 关键词去重（DISTINCT ON）、时间倒序、{@code LIMIT}、清理过期记录的保留条数
 * 全部留在 Mapper 里，避免同一条口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本端口目前只有这一个实现，不需要用 @Primary 掩盖未来的多实现冲突。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class SearchHistoryRepositoryAdapter implements SearchHistoryRepository {

    private final SearchHistoryMapper searchHistoryMapper;

    @Override
    public int insert(SearchHistory history) {
        return searchHistoryMapper.insert(convertToPO(history));
    }

    @Override
    public List<SearchHistory> findDistinctByUserId(String userId, int limit) {
        return convertToDomainList(searchHistoryMapper.selectDistinctByUserId(userId, limit));
    }

    @Override
    public int countByUserIdAndKeyword(String userId, String keyword) {
        return searchHistoryMapper.countByUserIdAndKeyword(userId, keyword);
    }

    @Override
    public int deleteByUserIdAndKeyword(String userId, String keyword) {
        return searchHistoryMapper.deleteByUserIdAndKeyword(userId, keyword);
    }

    @Override
    public int deleteAllByUserId(String userId) {
        return searchHistoryMapper.deleteAllByUserId(userId);
    }

    @Override
    public int deleteOldRecords(String userId, int keepCount) {
        return searchHistoryMapper.deleteOldRecords(userId, keepCount);
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private SearchHistory convertToDomain(SearchHistoryPO po) {
        if (po == null) {
            return null;
        }
        SearchHistory domain = new SearchHistory();
        domain.setId(po.getId());
        domain.setUserId(po.getUserId());
        domain.setKeyword(po.getKeyword());
        domain.setSearchType(po.getSearchType());
        domain.setSourceModule(po.getSourceModule());
        domain.setResultCount(po.getResultCount());
        domain.setClickCount(po.getClickCount());
        domain.setCreateTime(po.getCreateTime());
        return domain;
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private SearchHistoryPO convertToPO(SearchHistory domain) {
        if (domain == null) {
            return null;
        }
        SearchHistoryPO po = new SearchHistoryPO();
        po.setId(domain.getId());
        po.setUserId(domain.getUserId());
        po.setKeyword(domain.getKeyword());
        po.setSearchType(domain.getSearchType());
        po.setSourceModule(domain.getSourceModule());
        po.setResultCount(domain.getResultCount());
        po.setClickCount(domain.getClickCount());
        po.setCreateTime(domain.getCreateTime());
        return po;
    }

    private List<SearchHistory> convertToDomainList(List<SearchHistoryPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}

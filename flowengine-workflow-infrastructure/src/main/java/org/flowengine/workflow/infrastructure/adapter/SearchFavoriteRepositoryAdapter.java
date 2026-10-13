package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.portal.SearchFavorite;
import org.flowengine.workflow.domain.repository.SearchFavoriteRepository;
import org.flowengine.workflow.infrastructure.portal.mapper.SearchFavoriteMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.SearchFavoritePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 搜索收藏仓储适配器（DDD Infrastructure 层）
 * 通过 SearchFavoriteMapper 操作 fe_search_favorite 表。
 * <p>
 * 20261013-A0-2 lane 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件与排序一字不加不减——
 * {@code ORDER BY sort_order ASC} 全部留在 Mapper 里，避免同一条口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本端口目前只有这一个实现，不需要用 @Primary 掩盖未来的多实现冲突。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class SearchFavoriteRepositoryAdapter implements SearchFavoriteRepository {

    private final SearchFavoriteMapper searchFavoriteMapper;

    @Override
    public SearchFavorite insert(SearchFavorite favorite) {
        SearchFavoritePO po = convertToPO(favorite);
        // 20261013-A0-2 Mapper#insert 会把 MP ASSIGN_ID 生成的主键回填到 po 上，
        // 转回领域模型后返回，调用方才能拿到新增记录的 id
        searchFavoriteMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public List<SearchFavorite> findByUserId(String userId) {
        return convertToDomainList(searchFavoriteMapper.selectByUserId(userId));
    }

    @Override
    public int countByUserIdAndKeyword(String userId, String keyword) {
        return searchFavoriteMapper.countByUserIdAndKeyword(userId, keyword);
    }

    @Override
    public int deleteByIdAndUserId(Long id, String userId) {
        return searchFavoriteMapper.deleteByIdAndUserId(id, userId);
    }

    @Override
    public int deleteAllByUserId(String userId) {
        return searchFavoriteMapper.deleteAllByUserId(userId);
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private SearchFavorite convertToDomain(SearchFavoritePO po) {
        if (po == null) {
            return null;
        }
        SearchFavorite domain = new SearchFavorite();
        domain.setId(po.getId());
        domain.setUserId(po.getUserId());
        domain.setKeyword(po.getKeyword());
        domain.setName(po.getName());
        domain.setSearchType(po.getSearchType());
        domain.setFilterParams(po.getFilterParams());
        domain.setRemark(po.getRemark());
        domain.setSortOrder(po.getSortOrder());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private SearchFavoritePO convertToPO(SearchFavorite domain) {
        if (domain == null) {
            return null;
        }
        SearchFavoritePO po = new SearchFavoritePO();
        po.setId(domain.getId());
        po.setUserId(domain.getUserId());
        po.setKeyword(domain.getKeyword());
        po.setName(domain.getName());
        po.setSearchType(domain.getSearchType());
        po.setFilterParams(domain.getFilterParams());
        po.setRemark(domain.getRemark());
        po.setSortOrder(domain.getSortOrder());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateTime(domain.getUpdateTime());
        return po;
    }

    private List<SearchFavorite> convertToDomainList(List<SearchFavoritePO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}

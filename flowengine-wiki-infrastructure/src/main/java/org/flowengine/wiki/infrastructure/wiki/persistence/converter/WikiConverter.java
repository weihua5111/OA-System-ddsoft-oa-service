package org.flowengine.wiki.infrastructure.wiki.persistence.converter;

import org.flowengine.wiki.domain.model.wiki.entity.WikiArticle;
import org.flowengine.wiki.domain.model.wiki.entity.WikiCategory;
import org.flowengine.wiki.domain.model.wiki.entity.WikiFavorite;
import org.flowengine.wiki.domain.model.wiki.entity.WikiLike;
import org.flowengine.wiki.domain.model.wiki.entity.WikiVersion;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiArticlePO;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiCategoryPO;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiFavoritePO;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiLikePO;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiVersionPO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import java.util.List;

/**
 * Wiki对象转换器
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface WikiConverter {

    // ==================== Article ====================

    @Mapping(target = "tags", ignore = true)
    WikiArticle toEntity(WikiArticlePO po);

    @Mapping(target = "tags", ignore = true)
    WikiArticlePO toPO(WikiArticle entity);

    List<WikiArticle> toEntityList(List<WikiArticlePO> poList);

    // ==================== Category ====================

    WikiCategory toEntity(WikiCategoryPO po);

    WikiCategoryPO toPO(WikiCategory entity);

    List<WikiCategory> toCategoryEntityList(List<WikiCategoryPO> poList);

    // ==================== Version ====================

    WikiVersion toEntity(WikiVersionPO po);

    WikiVersionPO toVersionPO(WikiVersion entity);

    List<WikiVersion> toVersionEntityList(List<WikiVersionPO> poList);

    // ==================== Favorite ====================

    WikiFavorite toEntity(WikiFavoritePO po);

    WikiFavoritePO toFavoritePO(WikiFavorite entity);

    // ==================== Like ====================

    WikiLike toEntity(WikiLikePO po);

    WikiLikePO toLikePO(WikiLike entity);
}

package org.flowengine.newscollect.infrastructure.persistence.converter;

import io.github.linpeilie.BaseMapper;
import org.flowengine.newscollect.domain.model.newscollect.entity.*;
import org.flowengine.newscollect.infrastructure.persistence.*;

/**
 * Converter between domain entities and persistence objects
 */
@org.mapstruct.Mapper(componentModel = "spring")
public interface NewsCollectConverter extends BaseMapper<NewsCollect, NewsCollectPO> {

    NewsCollect toDomain(NewsCollectPO po);
    NewsCollectPO toPO(NewsCollect entity);
}

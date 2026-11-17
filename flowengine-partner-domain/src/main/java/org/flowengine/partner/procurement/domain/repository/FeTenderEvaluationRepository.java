package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.query.FeTenderEvaluationQuery;

import java.util.Collection;
import java.util.List;

/**
 * 评标仓储端口（契约 06 卷 §6.5）。20261117-chenweihua：每标段一条评标记录（开标后预建），selectByLotId 单条。
 */
public interface FeTenderEvaluationRepository {

    FeTenderEvaluation selectById(Long id);

    PageResult<FeTenderEvaluation> selectPage(int pageNum, int pageSize, FeTenderEvaluationQuery query);

    List<FeTenderEvaluation> selectAll();

    List<FeTenderEvaluation> selectByIds(Collection<Long> ids);

    FeTenderEvaluation selectByLotId(Long lotId);

    List<FeTenderEvaluation> selectByLotIds(Collection<Long> lotIds);

    int insert(FeTenderEvaluation entity);

    int update(FeTenderEvaluation entity);

    int deleteByIds(Collection<Long> ids);
}
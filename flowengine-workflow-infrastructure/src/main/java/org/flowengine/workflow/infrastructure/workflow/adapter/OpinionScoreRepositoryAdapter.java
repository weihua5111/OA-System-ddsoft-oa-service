package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.opinion.OpinionScore;
import org.flowengine.workflow.domain.repository.OpinionScoreRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionScoreMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionScorePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 意见评分仓储适配器实现。
 *
 * <p>20261014-A0-2 第 6 批新增：领域模型 {@link OpinionScore} 与持久化模型
 * {@link OpinionScorePO} 之间手写逐字段互转，通过 {@link OpinionScoreMapper} 落库。
 * 不使用反射/BeanUtils，不吞异常。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class OpinionScoreRepositoryAdapter implements OpinionScoreRepository {

    private final OpinionScoreMapper opinionScoreMapper;

    @Override
    public OpinionScore save(OpinionScore score) {
        OpinionScorePO po = convertToPO(score);
        opinionScoreMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public void update(OpinionScore score) {
        opinionScoreMapper.updateById(convertToPO(score));
    }

    @Override
    public List<OpinionScore> findByOpinionId(String opinionId) {
        List<OpinionScorePO> pos = opinionScoreMapper.selectByOpinionId(opinionId);
        if (pos == null) {
            return List.of();
        }
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public OpinionScore findByOpinionIdAndUserId(String opinionId, Long userId) {
        return convertToDomain(opinionScoreMapper.selectByOpinionIdAndUserId(opinionId, userId));
    }

    @Override
    public OpinionScore findById(Long id) {
        return convertToDomain(opinionScoreMapper.selectById(id));
    }

    @Override
    public Double getAverageScore(String opinionId) {
        return opinionScoreMapper.getAverageScore(opinionId);
    }

    @Override
    public int countByOpinionId(String opinionId) {
        return opinionScoreMapper.countByOpinionId(opinionId);
    }

    private OpinionScore convertToDomain(OpinionScorePO po) {
        if (po == null) {
            return null;
        }
        OpinionScore s = new OpinionScore();
        s.setId(po.getId());
        s.setOpinionId(po.getOpinionId());
        s.setUserId(po.getUserId());
        s.setUserName(po.getUserName());
        s.setScore(po.getScore());
        s.setScoreType(po.getScoreType());
        s.setCreateTime(po.getCreateTime());
        s.setDelFlag(po.getDelFlag());
        return s;
    }

    private OpinionScorePO convertToPO(OpinionScore s) {
        if (s == null) {
            return null;
        }
        OpinionScorePO po = new OpinionScorePO();
        po.setId(s.getId());
        po.setOpinionId(s.getOpinionId());
        po.setUserId(s.getUserId());
        po.setUserName(s.getUserName());
        po.setScore(s.getScore());
        po.setScoreType(s.getScoreType());
        po.setCreateTime(s.getCreateTime());
        po.setDelFlag(s.getDelFlag());
        return po;
    }
}

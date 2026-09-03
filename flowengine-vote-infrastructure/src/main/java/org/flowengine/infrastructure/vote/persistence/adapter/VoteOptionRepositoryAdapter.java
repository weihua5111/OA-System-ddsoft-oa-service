package org.flowengine.infrastructure.vote.persistence.adapter;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.domain.model.vote.aggregate.VoteOption;
import org.flowengine.domain.repository.vote.VoteOptionRepository;
import org.flowengine.infrastructure.vote.persistence.VoteOptionMapper;
import org.flowengine.infrastructure.vote.persistence.VoteOptionPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 投票选项仓储适配器（DDD Infrastructure 层）
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class VoteOptionRepositoryAdapter implements VoteOptionRepository {

    private final VoteOptionMapper optionMapper;

    @Override
    public Long insert(VoteOption option) {
        VoteOptionPO po = toPO(option);
        optionMapper.insert(po);
        if (option.getId() == null && po.getId() != null) {
            option.setId(po.getId());
        }
        return po.getId();
    }

    @Override
    public boolean updateById(VoteOption option) {
        return optionMapper.updateById(toPO(option)) > 0;
    }

    @Override
    public int deleteByParentId(Long parentId) {
        return optionMapper.deleteByParentId(parentId);
    }

    @Override
    public List<VoteOption> selectByParentId(Long parentId) {
        return optionMapper.selectByParentId(parentId).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    private VoteOption toDomain(VoteOptionPO po) {
        if (po == null) {
            return null;
        }
        return BeanUtil.copyProperties(po, VoteOption.class);
    }

    private VoteOptionPO toPO(VoteOption option) {
        if (option == null) {
            return null;
        }
        return BeanUtil.copyProperties(option, VoteOptionPO.class);
    }
}
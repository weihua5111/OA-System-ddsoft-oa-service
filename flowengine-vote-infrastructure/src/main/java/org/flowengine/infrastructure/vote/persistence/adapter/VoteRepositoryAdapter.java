package org.flowengine.infrastructure.vote.persistence.adapter;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.domain.model.vote.aggregate.Vote;
import org.flowengine.domain.repository.vote.VoteRepository;
import org.flowengine.infrastructure.vote.persistence.VoteMapper;
import org.flowengine.infrastructure.vote.persistence.VotePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 投票仓储适配器（DDD Infrastructure 层）
 * <p>
 * 实现 {@link VoteRepository} 端口，委托 {@link VoteMapper} 操作数据库，
 * 内部完成 {@code Vote} ↔ {@code VotePO} 转换。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class VoteRepositoryAdapter implements VoteRepository {

    private final VoteMapper voteMapper;

    @Override
    public Long insert(Vote vote) {
        VotePO po = toPO(vote);
        voteMapper.insert(po);
        if (vote.getId() == null && po.getId() != null) {
            vote.setId(po.getId());
        }
        return po.getId();
    }

    @Override
    public boolean updateById(Vote vote) {
        return voteMapper.updateById(toPO(vote)) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return voteMapper.deleteById(id) > 0;
    }

    @Override
    public Optional<Vote> selectById(Long id) {
        return Optional.ofNullable(toDomain(voteMapper.selectById(id)));
    }

    @Override
    public PageResult<Vote> selectPage(int pageNo, int pageSize, String title, Integer state, String createUser) {
        IPage<VotePO> page = voteMapper.selectVotePage(new Page<>(pageNo, pageSize), title, state, createUser);
        return toPageResult(page);
    }

    @Override
    public PageResult<Vote> selectMyCreateVote(int pageNo, int pageSize, String createUser) {
        IPage<VotePO> page = voteMapper.selectMyCreateVote(new Page<>(pageNo, pageSize), createUser);
        return toPageResult(page);
    }

    @Override
    public PageResult<Vote> selectMyParticipateVote(int pageNo, int pageSize, Long userId, String submitState) {
        IPage<VotePO> page = voteMapper.selectMyParticipateVote(new Page<>(pageNo, pageSize), userId, submitState);
        return toPageResult(page);
    }

    @Override
    public long countByCreateUser(String createUser) {
        return voteMapper.selectCount(new LambdaQueryWrapper<VotePO>().eq(VotePO::getCreateUser, createUser));
    }

    @Override
    public long countByState(Integer state) {
        return voteMapper.selectCount(new LambdaQueryWrapper<VotePO>().eq(VotePO::getState, state));
    }

    @Override
    public boolean updateVoteState(Long voteId, Integer state) {
        return voteMapper.updateVoteState(voteId, state) > 0;
    }

    @Override
    public int updateAllStartVote() {
        return voteMapper.updateAllStartVote();
    }

    @Override
    public int updateAllEndVote() {
        return voteMapper.updateAllEndVote();
    }

    private Vote toDomain(VotePO po) {
        if (po == null) {
            return null;
        }
        return BeanUtil.copyProperties(po, Vote.class);
    }

    private VotePO toPO(Vote vote) {
        if (vote == null) {
            return null;
        }
        return BeanUtil.copyProperties(vote, VotePO.class);
    }

    private PageResult<Vote> toPageResult(IPage<VotePO> result) {
        if (result == null) {
            return PageResult.empty();
        }
        List<Vote> records = result.getRecords().stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }
}
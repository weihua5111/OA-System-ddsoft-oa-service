package org.flowengine.infrastructure.persistence.readmodel.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.readmodel.user.UserQueryCondition;
import org.flowengine.domain.readmodel.user.UserReadModel;
import org.flowengine.domain.readmodel.user.UserReadModelRepository;
import org.flowengine.infrastructure.persistence.readmodel.mapper.UserReadModelMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 用户读模型仓储实现
 *
 * @author ChenWeihua
 * @since 2026-04-09
 */
@Slf4j
@Repository("userReadModelRepository")
@RequiredArgsConstructor
public class UserReadModelRepositoryImpl implements UserReadModelRepository {

    private final UserReadModelMapper baseMapper;

    @Override
    public Optional<UserReadModel> findById(Long id) {
        return Optional.ofNullable(baseMapper.selectById(id));
    }

    @Override
    public Optional<UserReadModel> findByUserName(String userName) {
        return Optional.ofNullable(baseMapper.selectByUserName(userName));
    }

    @Override
    public List<UserReadModel> findList(UserQueryCondition condition) {
        return baseMapper.selectList(condition);
    }

    @Override
    public List<UserReadModel> findPage(UserQueryCondition condition, int pageNum, int pageSize) {
        return baseMapper.selectPage(condition);
    }

    @Override
    public long count(UserQueryCondition condition) {
        return baseMapper.count(condition);
    }
}

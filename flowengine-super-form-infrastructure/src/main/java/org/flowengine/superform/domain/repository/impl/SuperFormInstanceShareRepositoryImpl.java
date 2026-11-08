package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.superform.mapper.SuperFormInstanceShareMapper;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceShare;
import org.flowengine.superform.domain.repository.SuperFormInstanceShareRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 超级表单实例分享关系仓储实现（DDD Infrastructure 层）
 * <p>
 * 20261108-chenweihua：新增分享关系仓储实现。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class SuperFormInstanceShareRepositoryImpl implements SuperFormInstanceShareRepository {

    private final SuperFormInstanceShareMapper superFormInstanceShareMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public List<SuperFormInstanceShare> selectByInstanceId(Long instanceId) {
        LambdaQueryWrapper<SuperFormInstanceShare> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceShare::getInstanceId, instanceId)
               .eq(SuperFormInstanceShare::getDelFlag, NOT_DELETED)
               .orderByDesc(SuperFormInstanceShare::getCreateTime);
        return superFormInstanceShareMapper.selectList(wrapper);
    }

    @Override
    public List<Long> selectInstanceIdsByUserId(String userId) {
        LambdaQueryWrapper<SuperFormInstanceShare> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceShare::getUserId, userId)
               .eq(SuperFormInstanceShare::getDelFlag, NOT_DELETED);
        List<SuperFormInstanceShare> shares = superFormInstanceShareMapper.selectList(wrapper);
        return shares.stream()
                .map(SuperFormInstanceShare::getInstanceId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
    }

    @Override
    public SuperFormInstanceShare selectByInstanceAndUser(Long instanceId, String userId) {
        LambdaQueryWrapper<SuperFormInstanceShare> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceShare::getInstanceId, instanceId)
               .eq(SuperFormInstanceShare::getUserId, userId)
               .eq(SuperFormInstanceShare::getDelFlag, NOT_DELETED);
        return superFormInstanceShareMapper.selectOne(wrapper);
    }

    @Override
    public int insert(SuperFormInstanceShare entity) {
        return superFormInstanceShareMapper.insert(entity);
    }

    @Override
    public int deleteByInstanceAndUser(Long instanceId, String userId) {
        LambdaUpdateWrapper<SuperFormInstanceShare> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SuperFormInstanceShare::getInstanceId, instanceId)
               .eq(SuperFormInstanceShare::getUserId, userId)
               .eq(SuperFormInstanceShare::getDelFlag, NOT_DELETED)
               .set(SuperFormInstanceShare::getDelFlag, DELETED);
        return superFormInstanceShareMapper.update(null, wrapper);
    }
}

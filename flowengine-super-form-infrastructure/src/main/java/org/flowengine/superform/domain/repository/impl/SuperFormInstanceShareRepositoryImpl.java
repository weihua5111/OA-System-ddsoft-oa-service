package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.superform.mapper.SuperFormInstanceShareMapper;
import org.flowengine.infrastructure.superform.persistence.SuperFormInstanceSharePO;
import org.flowengine.infrastructure.superform.persistence.converter.SuperFormInstanceShareConverter;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceShare;
import org.flowengine.superform.domain.repository.SuperFormInstanceShareRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 超级表单实例分享关系仓储实现（DDD Infrastructure 层）
 * <p>
 * 新增分享关系仓储实现。M4 super-form 批：Mapper 参数改为 infra 侧 PO，实体↔PO 经转换器
 * 全字段转换，SQL 条件逐字不变；insert 后回写雪花 ID（纯化前 MP 就地回填，口径不变）。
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
        LambdaQueryWrapper<SuperFormInstanceSharePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceSharePO::getInstanceId, instanceId)
               .eq(SuperFormInstanceSharePO::getDelFlag, NOT_DELETED)
               .orderByDesc(SuperFormInstanceSharePO::getCreateTime);
        return SuperFormInstanceShareConverter.toDomainList(superFormInstanceShareMapper.selectList(wrapper));
    }

    @Override
    public List<Long> selectInstanceIdsByUserId(String userId) {
        LambdaQueryWrapper<SuperFormInstanceSharePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceSharePO::getUserId, userId)
               .eq(SuperFormInstanceSharePO::getDelFlag, NOT_DELETED);
        List<SuperFormInstanceShare> shares =
                SuperFormInstanceShareConverter.toDomainList(superFormInstanceShareMapper.selectList(wrapper));
        return shares.stream()
                .map(SuperFormInstanceShare::getInstanceId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
    }

    @Override
    public SuperFormInstanceShare selectByInstanceAndUser(Long instanceId, String userId) {
        LambdaQueryWrapper<SuperFormInstanceSharePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstanceSharePO::getInstanceId, instanceId)
               .eq(SuperFormInstanceSharePO::getUserId, userId)
               .eq(SuperFormInstanceSharePO::getDelFlag, NOT_DELETED);
        return SuperFormInstanceShareConverter.toDomain(superFormInstanceShareMapper.selectOne(wrapper));
    }

    @Override
    public int insert(SuperFormInstanceShare entity) {
        SuperFormInstanceSharePO po = SuperFormInstanceShareConverter.toPO(entity);
        int rows = superFormInstanceShareMapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int deleteByInstanceAndUser(Long instanceId, String userId) {
        LambdaUpdateWrapper<SuperFormInstanceSharePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SuperFormInstanceSharePO::getInstanceId, instanceId)
               .eq(SuperFormInstanceSharePO::getUserId, userId)
               .eq(SuperFormInstanceSharePO::getDelFlag, NOT_DELETED)
               .set(SuperFormInstanceSharePO::getDelFlag, DELETED);
        return superFormInstanceShareMapper.update(null, wrapper);
    }
}

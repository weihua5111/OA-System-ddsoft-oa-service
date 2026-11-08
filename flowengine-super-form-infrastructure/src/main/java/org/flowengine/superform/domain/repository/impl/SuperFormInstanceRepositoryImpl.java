package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.infrastructure.superform.mapper.SuperFormInstanceMapper;
import org.flowengine.superform.domain.model.entity.SuperFormInstance;
import org.flowengine.superform.domain.repository.SuperFormInstanceRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 超级表单实例仓储实现（DDD Infrastructure 层）
 * <p>
 * 逻辑删除显式处理（UPDATE SET del_flag='1'），不依赖 @TableLogic 自动拦截——
 * 与 SuperFormConfigRepositoryImpl 保持同一口径。
 *
 * 20261108-chenweihua：新增超级表单实例仓储实现。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class SuperFormInstanceRepositoryImpl implements SuperFormInstanceRepository {

    private final SuperFormInstanceMapper superFormInstanceMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public IPage<SuperFormInstance> selectPage(IPage<SuperFormInstance> page, Long configId, String title,
                                               List<String> bizKeys, List<Long> instanceIds) {
        LambdaQueryWrapper<SuperFormInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstance::getDelFlag, NOT_DELETED);
        wrapper.eq(configId != null, SuperFormInstance::getConfigId, configId);
        wrapper.like(StringUtils.isNotBlank(title), SuperFormInstance::getTitle, title);
        // 业务键集合来自主表物理表的搜索结果，为空时不过滤（非空判断在应用层已完成）
        wrapper.in(bizKeys != null && !bizKeys.isEmpty(), SuperFormInstance::getBizKey, bizKeys);
        // 实例ID集合用于「分享给我的」范围；为空时不过滤
        wrapper.in(instanceIds != null && !instanceIds.isEmpty(), SuperFormInstance::getId, instanceIds);
        wrapper.orderByDesc(SuperFormInstance::getCreateTime);
        return superFormInstanceMapper.selectPage(page, wrapper);
    }

    @Override
    public SuperFormInstance selectById(Long id) {
        LambdaQueryWrapper<SuperFormInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstance::getId, id)
               .eq(SuperFormInstance::getDelFlag, NOT_DELETED);
        return superFormInstanceMapper.selectOne(wrapper);
    }

    @Override
    public List<SuperFormInstance> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<SuperFormInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(SuperFormInstance::getId, ids)
               .eq(SuperFormInstance::getDelFlag, NOT_DELETED);
        return superFormInstanceMapper.selectList(wrapper);
    }

    @Override
    public int insert(SuperFormInstance entity) {
        return superFormInstanceMapper.insert(entity);
    }

    @Override
    public int updateById(SuperFormInstance entity) {
        return superFormInstanceMapper.updateById(entity);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<SuperFormInstance> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(SuperFormInstance::getId, ids)
               .eq(SuperFormInstance::getDelFlag, NOT_DELETED)
               .set(SuperFormInstance::getDelFlag, DELETED)
               .set(SuperFormInstance::getUpdateTime, LocalDateTime.now());
        int rows = superFormInstanceMapper.update(null, wrapper);
        log.debug("[SuperFormInstance] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }
}

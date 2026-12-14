package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.superform.mapper.SuperFormInstanceMapper;
import org.flowengine.infrastructure.superform.persistence.SuperFormInstancePO;
import org.flowengine.infrastructure.superform.persistence.converter.SuperFormInstanceConverter;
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
 * <p>
 * M4 super-form 批：Mapper 参数改为 infra 侧 PO，实体↔PO 经转换器全字段转换，
 * SQL 条件逐字不变；分页端口去 IPage 化；insert 后回写雪花 ID。
 *
 * 新增超级表单实例仓储实现。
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
    public PageResult<SuperFormInstance> selectPage(int pageNum, int pageSize, Long configId, String title,
                                                    List<String> bizKeys, List<Long> instanceIds) {
        LambdaQueryWrapper<SuperFormInstancePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstancePO::getDelFlag, NOT_DELETED);
        wrapper.eq(configId != null, SuperFormInstancePO::getConfigId, configId);
        wrapper.like(StringUtils.isNotBlank(title), SuperFormInstancePO::getTitle, title);
        // 业务键集合来自主表物理表的搜索结果，为空时不过滤（非空判断在应用层已完成）
        wrapper.in(bizKeys != null && !bizKeys.isEmpty(), SuperFormInstancePO::getBizKey, bizKeys);
        // 实例ID集合用于「分享给我的」范围；为空时不过滤
        wrapper.in(instanceIds != null && !instanceIds.isEmpty(), SuperFormInstancePO::getId, instanceIds);
        wrapper.orderByDesc(SuperFormInstancePO::getCreateTime);
        Page<SuperFormInstancePO> page = superFormInstanceMapper.selectPage(
                new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(SuperFormInstanceConverter.toDomainList(page.getRecords()),
                page.getTotal(), pageNum, pageSize);
    }

    @Override
    public SuperFormInstance selectById(Long id) {
        LambdaQueryWrapper<SuperFormInstancePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormInstancePO::getId, id)
               .eq(SuperFormInstancePO::getDelFlag, NOT_DELETED);
        return SuperFormInstanceConverter.toDomain(superFormInstanceMapper.selectOne(wrapper));
    }

    @Override
    public List<SuperFormInstance> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<SuperFormInstancePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(SuperFormInstancePO::getId, ids)
               .eq(SuperFormInstancePO::getDelFlag, NOT_DELETED);
        return SuperFormInstanceConverter.toDomainList(superFormInstanceMapper.selectList(wrapper));
    }

    @Override
    public int insert(SuperFormInstance entity) {
        SuperFormInstancePO po = SuperFormInstanceConverter.toPO(entity);
        int rows = superFormInstanceMapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(SuperFormInstance entity) {
        return superFormInstanceMapper.updateById(SuperFormInstanceConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<SuperFormInstancePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(SuperFormInstancePO::getId, ids)
               .eq(SuperFormInstancePO::getDelFlag, NOT_DELETED)
               .set(SuperFormInstancePO::getDelFlag, DELETED)
               .set(SuperFormInstancePO::getUpdateTime, LocalDateTime.now());
        int rows = superFormInstanceMapper.update(null, wrapper);
        log.debug("[SuperFormInstance] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }
}

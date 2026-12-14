package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.superform.mapper.SuperFormConfigMapper;
import org.flowengine.infrastructure.superform.persistence.SuperFormConfigPO;
import org.flowengine.infrastructure.superform.persistence.converter.SuperFormConfigConverter;
import org.flowengine.superform.domain.model.entity.SuperFormConfig;
import org.flowengine.superform.domain.repository.SuperFormConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 超级表单配置仓储实现（DDD Infrastructure 层）
 * <p>
 * 委托 SuperFormConfigMapper 操作数据库，使用 LambdaQueryWrapper / LambdaUpdateWrapper
 * 构建条件查询和更新，所有 SQL 均参数化绑定，防 SQL 注入。
 * 删除操作统一使用显式逻辑删除（UPDATE SET del_flag='1'），不依赖 @TableLogic 自动拦截。
 * <p>
 * M4 super-form 批：Mapper 参数改为 infra 侧 PO（表映射注解逐字承接），实体↔PO 经
 * SuperFormConfigConverter 全字段转换，SQL 条件与列集合逐字不变；分页端口去 IPage 化；
 * insert 后回写雪花 ID，保持纯化前"实体.id 就地生成"语义。
 *
 * 新增超级表单配置模块仓储实现，沿用 avue_config 的写法。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class SuperFormConfigRepositoryImpl implements SuperFormConfigRepository {

    private final SuperFormConfigMapper superFormConfigMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public PageResult<SuperFormConfig> selectPage(int pageNum, int pageSize, String configName, String status) {
        LambdaQueryWrapper<SuperFormConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(
                SuperFormConfigPO::getId, SuperFormConfigPO::getConfigName, SuperFormConfigPO::getMainFormId,
                SuperFormConfigPO::getTitleField, SuperFormConfigPO::getCollapseField,
                SuperFormConfigPO::getSearchField, SuperFormConfigPO::getListField, SuperFormConfigPO::getTableId,
                SuperFormConfigPO::getStatus, SuperFormConfigPO::getCreateBy, SuperFormConfigPO::getCreateTime,
                SuperFormConfigPO::getUpdateBy, SuperFormConfigPO::getUpdateTime);
        // 仅查询未删除记录（防御性条件，即使 @TableLogic 未生效也能保证数据正确）
        wrapper.eq(SuperFormConfigPO::getDelFlag, NOT_DELETED);
        // 按配置名称模糊匹配（SQL 参数化，防注入）
        wrapper.like(StringUtils.isNotBlank(configName), SuperFormConfigPO::getConfigName, configName);
        // 按状态精确匹配
        wrapper.eq(StringUtils.isNotBlank(status), SuperFormConfigPO::getStatus, status);
        // 按创建时间倒序
        wrapper.orderByDesc(SuperFormConfigPO::getCreateTime);
        Page<SuperFormConfigPO> page = superFormConfigMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(SuperFormConfigConverter.toDomainList(page.getRecords()),
                page.getTotal(), pageNum, pageSize);
    }

    @Override
    public SuperFormConfig selectById(Long id) {
        // 不使用 mapper.selectById(id)——该方法依赖 @TableLogic 自动追加 del_flag 条件，
        // 但本项目的 GlobalConfig 可能未正确关联，导致条件缺失或值不匹配。
        // 改用 LambdaQueryWrapper 显式查询，确保 del_flag 过滤始终生效。
        LambdaQueryWrapper<SuperFormConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormConfigPO::getId, id)
               .eq(SuperFormConfigPO::getDelFlag, NOT_DELETED);
        return SuperFormConfigConverter.toDomain(superFormConfigMapper.selectOne(wrapper));
    }

    @Override
    public List<SuperFormConfig> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<SuperFormConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(SuperFormConfigPO::getId, ids)
               .eq(SuperFormConfigPO::getDelFlag, NOT_DELETED);
        return SuperFormConfigConverter.toDomainList(superFormConfigMapper.selectList(wrapper));
    }

    @Override
    public int insert(SuperFormConfig entity) {
        SuperFormConfigPO po = SuperFormConfigConverter.toPO(entity);
        int rows = superFormConfigMapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(SuperFormConfig entity) {
        return superFormConfigMapper.updateById(SuperFormConfigConverter.toPO(entity));
    }

    @Override
    public int deleteById(Long id) {
        // 显式逻辑删除：不依赖 @TableLogic 自动拦截，直接 UPDATE SET del_flag='1'
        LambdaUpdateWrapper<SuperFormConfigPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SuperFormConfigPO::getId, id)
               .eq(SuperFormConfigPO::getDelFlag, NOT_DELETED)  // 防止重复删除
               .set(SuperFormConfigPO::getDelFlag, DELETED)
               .set(SuperFormConfigPO::getUpdateTime, LocalDateTime.now());
        return superFormConfigMapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        // 显式批量逻辑删除：使用 IN 条件一次 UPDATE 多条，性能优于循环单条
        LambdaUpdateWrapper<SuperFormConfigPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(SuperFormConfigPO::getId, ids)
               .eq(SuperFormConfigPO::getDelFlag, NOT_DELETED)  // 仅删除未删除的记录
               .set(SuperFormConfigPO::getDelFlag, DELETED)
               .set(SuperFormConfigPO::getUpdateTime, LocalDateTime.now());
        int rows = superFormConfigMapper.update(null, wrapper);
        log.debug("[SuperFormConfig] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }
}

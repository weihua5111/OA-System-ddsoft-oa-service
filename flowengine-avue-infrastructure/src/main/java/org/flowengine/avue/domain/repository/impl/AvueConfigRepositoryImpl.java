package org.flowengine.avue.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.avue.domain.model.entity.AvueConfig;
import org.flowengine.avue.domain.repository.AvueConfigRepository;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.avue.mapper.AvueConfigMapper;
import org.flowengine.infrastructure.avue.persistence.AvueConfigPO;
import org.flowengine.infrastructure.avue.persistence.converter.AvueConfigConverter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Avue 配置仓储实现（DDD Infrastructure 层）
 * <p>
 * 委托 AvueConfigMapper 操作数据库，使用 LambdaQueryWrapper / LambdaUpdateWrapper
 * 构建条件查询和更新，所有 SQL 均参数化绑定，防 SQL 注入。
 * <p>
 * 删除操作统一使用显式逻辑删除（UPDATE SET del_flag='1'），
 * 不依赖 MyBatis-Plus 的 @TableLogic 自动拦截，确保跨版本兼容。
 * <p>
 * M4 avue 批：Mapper 参数改为 infra 侧 PO（表映射注解逐字承接），实体↔PO 经
 * AvueConfigConverter 全字段转换，SQL 条件与列集合逐字不变；分页端口去 IPage 化。
 *
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class AvueConfigRepositoryImpl implements AvueConfigRepository {

    private final AvueConfigMapper avueConfigMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public PageResult<AvueConfig> selectPage(int pageNum, int pageSize, String configName, String status) {
        LambdaQueryWrapper<AvueConfigPO> wrapper = new LambdaQueryWrapper<>();
        // 列表页不需要 optionJson 大字段，排除以减少网络传输和内存占用
        wrapper.select(AvueConfigPO::getId, AvueConfigPO::getConfigName, AvueConfigPO::getConfigDesc,
                AvueConfigPO::getStatus, AvueConfigPO::getCreateBy, AvueConfigPO::getCreateTime,
                AvueConfigPO::getUpdateBy, AvueConfigPO::getUpdateTime);
        // 仅查询未删除记录（防御性条件，即使 @TableLogic 未生效也能保证数据正确）
        wrapper.eq(AvueConfigPO::getDelFlag, NOT_DELETED);
        // 按配置名称模糊匹配（SQL 参数化，防注入）
        wrapper.like(StringUtils.isNotBlank(configName),
                AvueConfigPO::getConfigName, configName);
        // 按状态精确匹配
        wrapper.eq(StringUtils.isNotBlank(status),
                AvueConfigPO::getStatus, status);
        // 按创建时间倒序
        wrapper.orderByDesc(AvueConfigPO::getCreateTime);
        Page<AvueConfigPO> page = avueConfigMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(AvueConfigConverter.toDomainList(page.getRecords()),
                page.getTotal(), pageNum, pageSize);
    }

    @Override
    public AvueConfig selectById(Long id) {
        // 不使用 avueConfigMapper.selectById(id)——该方法依赖 @TableLogic 自动追加 del_flag 条件，
        // 但本项目的 GlobalConfig 可能未正确关联，导致条件缺失或值不匹配。
        // 改用 LambdaQueryWrapper 显式查询，确保 del_flag 过滤始终生效。
        LambdaQueryWrapper<AvueConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AvueConfigPO::getId, id)
               .eq(AvueConfigPO::getDelFlag, NOT_DELETED);
        return AvueConfigConverter.toDomain(avueConfigMapper.selectOne(wrapper));
    }

    @Override
    public int insert(AvueConfig entity) {
        AvueConfigPO po = AvueConfigConverter.toPO(entity);
        int rows = avueConfigMapper.insert(po);
        // ASSIGN_ID 雪花写在 PO 上，回写实体保持纯化前"实体.id 就地生成"的既有语义
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(AvueConfig patch, Integer expectedVersion) {
        LambdaUpdateWrapper<AvueConfigPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AvueConfigPO::getId, patch.getId())
               .eq(AvueConfigPO::getDelFlag, NOT_DELETED);
        // expectedVersion 为 null 时退化为"仅按 ID 更新"——兼容还没带版本号的老调用方，
        // 新客户端一律带版本号，命中 0 行即判定并发冲突
        if (expectedVersion != null) {
            wrapper.eq(AvueConfigPO::getVersion, expectedVersion);
        }
        // 只 SET 调用方真正提交的字段：改个名称不必把 option_json 大字段整块重写
        wrapper.set(patch.getConfigName() != null, AvueConfigPO::getConfigName, patch.getConfigName())
               .set(patch.getConfigDesc() != null, AvueConfigPO::getConfigDesc, patch.getConfigDesc())
               .set(patch.getOptionJson() != null, AvueConfigPO::getOptionJson, patch.getOptionJson())
               .set(patch.getStatus() != null, AvueConfigPO::getStatus, patch.getStatus())
               .set(AvueConfigPO::getUpdateBy, patch.getUpdateBy())
               .set(AvueConfigPO::getUpdateTime, patch.getUpdateTime())
               // 常量表达式自增，不拼接任何入参；放最后一条以免掩盖前面字段的可读性
               .setSql("version = version + 1");
        return avueConfigMapper.update(null, wrapper);
    }

    @Override
    public int deleteById(Long id) {
        // 显式逻辑删除：不依赖 @TableLogic 自动拦截，直接 UPDATE SET del_flag='1'
        LambdaUpdateWrapper<AvueConfigPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AvueConfigPO::getId, id)
               .eq(AvueConfigPO::getDelFlag, NOT_DELETED)  // 防止重复删除
               .set(AvueConfigPO::getDelFlag, DELETED)
               .set(AvueConfigPO::getUpdateTime, LocalDateTime.now());
        return avueConfigMapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        // 显式批量逻辑删除：不依赖 @TableLogic + deleteBatchIds（后者在某些 MP 版本下可能走物理删除）
        // 使用 IN 条件一次 UPDATE 多条，性能优于循环单条
        LambdaUpdateWrapper<AvueConfigPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(AvueConfigPO::getId, ids)
               .eq(AvueConfigPO::getDelFlag, NOT_DELETED)  // 仅删除未删除的记录
               .set(AvueConfigPO::getDelFlag, DELETED)
               .set(AvueConfigPO::getUpdateTime, LocalDateTime.now());
        int rows = avueConfigMapper.update(null, wrapper);
        log.debug("[AvueConfig] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }
}

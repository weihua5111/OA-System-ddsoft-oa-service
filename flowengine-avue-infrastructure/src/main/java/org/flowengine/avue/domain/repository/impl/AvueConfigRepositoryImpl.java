package org.flowengine.avue.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.avue.domain.model.entity.AvueConfig;
import org.flowengine.avue.domain.repository.AvueConfigRepository;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.infrastructure.avue.mapper.AvueConfigMapper;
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
 *
 * @author FlowEngine Team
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
    public IPage<AvueConfig> selectPage(IPage<AvueConfig> page, String configName, String status) {
        LambdaQueryWrapper<AvueConfig> wrapper = new LambdaQueryWrapper<>();
        // 列表页不需要 optionJson 大字段，排除以减少网络传输和内存占用
        wrapper.select(AvueConfig::getId, AvueConfig::getConfigName, AvueConfig::getConfigDesc,
                AvueConfig::getStatus, AvueConfig::getCreateBy, AvueConfig::getCreateTime,
                AvueConfig::getUpdateBy, AvueConfig::getUpdateTime);
        // 仅查询未删除记录（防御性条件，即使 @TableLogic 未生效也能保证数据正确）
        wrapper.eq(AvueConfig::getDelFlag, NOT_DELETED);
        // 按配置名称模糊匹配（SQL 参数化，防注入）
        wrapper.like(StringUtils.isNotBlank(configName),
                AvueConfig::getConfigName, configName);
        // 按状态精确匹配
        wrapper.eq(StringUtils.isNotBlank(status),
                AvueConfig::getStatus, status);
        // 按创建时间倒序
        wrapper.orderByDesc(AvueConfig::getCreateTime);
        return avueConfigMapper.selectPage(page, wrapper);
    }

    @Override
    public AvueConfig selectById(Long id) {
        // 不使用 avueConfigMapper.selectById(id)——该方法依赖 @TableLogic 自动追加 del_flag 条件，
        // 但本项目的 GlobalConfig 可能未正确关联，导致条件缺失或值不匹配。
        // 改用 LambdaQueryWrapper 显式查询，确保 del_flag 过滤始终生效。
        LambdaQueryWrapper<AvueConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AvueConfig::getId, id)
               .eq(AvueConfig::getDelFlag, NOT_DELETED);
        return avueConfigMapper.selectOne(wrapper);
    }

    @Override
    public int insert(AvueConfig entity) {
        return avueConfigMapper.insert(entity);
    }

    @Override
    public int updateWithVersion(AvueConfig patch, Integer expectedVersion) {
        LambdaUpdateWrapper<AvueConfig> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AvueConfig::getId, patch.getId())
               .eq(AvueConfig::getDelFlag, NOT_DELETED);
        // expectedVersion 为 null 时退化为"仅按 ID 更新"——兼容还没带版本号的老调用方，
        // 新客户端一律带版本号，命中 0 行即判定并发冲突
        if (expectedVersion != null) {
            wrapper.eq(AvueConfig::getVersion, expectedVersion);
        }
        // 只 SET 调用方真正提交的字段：改个名称不必把 option_json 整块重写
        wrapper.set(patch.getConfigName() != null, AvueConfig::getConfigName, patch.getConfigName())
               .set(patch.getConfigDesc() != null, AvueConfig::getConfigDesc, patch.getConfigDesc())
               .set(patch.getOptionJson() != null, AvueConfig::getOptionJson, patch.getOptionJson())
               .set(patch.getStatus() != null, AvueConfig::getStatus, patch.getStatus())
               .set(AvueConfig::getUpdateBy, patch.getUpdateBy())
               .set(AvueConfig::getUpdateTime, patch.getUpdateTime())
               // 常量表达式自增，不拼接任何入参；放最后一条以免掩盖前面字段的可读性
               .setSql("version = version + 1");
        return avueConfigMapper.update(null, wrapper);
    }

    @Override
    public int deleteById(Long id) {
        // 显式逻辑删除：不依赖 @TableLogic 自动拦截，直接 UPDATE SET del_flag='1'
        LambdaUpdateWrapper<AvueConfig> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AvueConfig::getId, id)
               .eq(AvueConfig::getDelFlag, NOT_DELETED)  // 防止重复删除
               .set(AvueConfig::getDelFlag, DELETED)
               .set(AvueConfig::getUpdateTime, LocalDateTime.now());
        return avueConfigMapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        // 显式批量逻辑删除：不依赖 @TableLogic + deleteBatchIds（后者在某些 MP 版本下可能走物理删除）
        // 使用 IN 条件一次 UPDATE 多条，性能优于循环单条
        LambdaUpdateWrapper<AvueConfig> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(AvueConfig::getId, ids)
               .eq(AvueConfig::getDelFlag, NOT_DELETED)  // 仅删除未删除的记录
               .set(AvueConfig::getDelFlag, DELETED)
               .set(AvueConfig::getUpdateTime, LocalDateTime.now());
        int rows = avueConfigMapper.update(null, wrapper);
        log.debug("[AvueConfig] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }
}

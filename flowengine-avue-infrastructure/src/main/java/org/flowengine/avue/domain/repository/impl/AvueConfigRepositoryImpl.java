package org.flowengine.avue.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.avue.domain.model.entity.AvueConfig;
import org.flowengine.avue.domain.repository.AvueConfigRepository;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.infrastructure.avue.mapper.AvueConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Avue 配置仓储实现（DDD Infrastructure 层）
 * <p>
 * 委托 AvueConfigMapper 操作数据库，使用 LambdaQueryWrapper 构建条件查询。
 *
 * @author FlowEngine Team
 */
@RequiredArgsConstructor
@Repository
public class AvueConfigRepositoryImpl implements AvueConfigRepository {

    private final AvueConfigMapper avueConfigMapper;

    @Override
    public IPage<AvueConfig> selectPage(IPage<AvueConfig> page, String configName, String status) {
        LambdaQueryWrapper<AvueConfig> wrapper = new LambdaQueryWrapper<>();
        // 列表页不需要 optionJson 大字段，排除以减少网络传输和内存占用
        wrapper.select(AvueConfig::getId, AvueConfig::getConfigName, AvueConfig::getConfigDesc,
                AvueConfig::getStatus, AvueConfig::getCreateBy, AvueConfig::getCreateTime,
                AvueConfig::getUpdateBy, AvueConfig::getUpdateTime);
        // 排除逻辑删除记录（del_flag = '1' 表示已删除）
        wrapper.eq(AvueConfig::getDelFlag, "0");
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
        AvueConfig config = avueConfigMapper.selectById(id);
        // 过滤已被逻辑删除的记录
        if (config != null && "1".equals(config.getDelFlag())) {
            return null;
        }
        return config;
    }

    @Override
    public int insert(AvueConfig entity) {
        return avueConfigMapper.insert(entity);
    }

    @Override
    public int updateById(AvueConfig entity) {
        return avueConfigMapper.updateById(entity);
    }

    @Override
    public int deleteById(Long id) {
        return avueConfigMapper.deleteById(id);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        return avueConfigMapper.deleteBatchIds(ids);
    }
}

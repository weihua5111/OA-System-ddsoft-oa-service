package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.portal.DesktopConfig;
import org.flowengine.workflow.domain.repository.DesktopConfigRepository;
import org.flowengine.workflow.infrastructure.portal.mapper.DesktopConfigMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.DesktopConfigPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 桌面配置仓储适配器实现（DDD Infrastructure 层）
 * 通过 DesktopConfigMapper 操作 fe_desktop_config 表。
 * <p>
 * 20261013-A0-2 lane A 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减——
 * {@code status = 1}、{@code is_default = 1}、{@code user_id IS NULL}、{@code ORDER BY sort_order}、
 * {@code LIMIT 1} 全部留在 Mapper 里，避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本端口目前只有这一个实现，不需要用 @Primary 掩盖未来的多实现冲突。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class DesktopConfigRepositoryAdapter implements DesktopConfigRepository {

    private final DesktopConfigMapper desktopConfigMapper;

    @Override
    public DesktopConfig insert(DesktopConfig config) {
        DesktopConfigPO po = convertToPO(config);
        // 20261013-A0-2 Mapper#insert 会把 MP ASSIGN_ID 生成的主键回填到 po 上，
        // 转回领域模型后返回，调用方才能拿到新增记录的 id
        desktopConfigMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public int updateById(DesktopConfig config) {
        return desktopConfigMapper.updateById(convertToPO(config));
    }

    @Override
    public int deleteById(Long id) {
        return desktopConfigMapper.deleteById(id);
    }

    @Override
    public Optional<DesktopConfig> findByIdAndUserId(Long id, String userId) {
        return Optional.ofNullable(convertToDomain(desktopConfigMapper.selectByIdAndUserId(id, userId)));
    }

    @Override
    public List<DesktopConfig> findByUserIdAndType(String userId, Integer configType) {
        return convertToDomainList(desktopConfigMapper.selectByUserIdAndType(userId, configType));
    }

    @Override
    public Optional<DesktopConfig> findDefaultByUserIdAndType(String userId, Integer configType) {
        return Optional.ofNullable(convertToDomain(desktopConfigMapper.selectDefaultByUserIdAndType(userId, configType)));
    }

    @Override
    public List<DesktopConfig> findPublicByType(Integer configType) {
        return convertToDomainList(desktopConfigMapper.selectPublicByType(configType));
    }

    @Override
    public int clearDefaultByUserIdAndType(String userId, Integer configType) {
        return desktopConfigMapper.clearDefaultByUserIdAndType(userId, configType);
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private DesktopConfig convertToDomain(DesktopConfigPO po) {
        if (po == null) {
            return null;
        }
        DesktopConfig domain = new DesktopConfig();
        domain.setId(po.getId());
        domain.setUserId(po.getUserId());
        domain.setConfigType(po.getConfigType());
        domain.setConfigName(po.getConfigName());
        domain.setConfigData(po.getConfigData());
        domain.setIsDefault(po.getIsDefault());
        domain.setSortOrder(po.getSortOrder());
        domain.setStatus(po.getStatus());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private DesktopConfigPO convertToPO(DesktopConfig domain) {
        if (domain == null) {
            return null;
        }
        DesktopConfigPO po = new DesktopConfigPO();
        po.setId(domain.getId());
        po.setUserId(domain.getUserId());
        po.setConfigType(domain.getConfigType());
        po.setConfigName(domain.getConfigName());
        po.setConfigData(domain.getConfigData());
        po.setIsDefault(domain.getIsDefault());
        po.setSortOrder(domain.getSortOrder());
        po.setStatus(domain.getStatus());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        return po;
    }

    private List<DesktopConfig> convertToDomainList(List<DesktopConfigPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}

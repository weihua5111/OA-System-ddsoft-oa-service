package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.step.ShareStepConfig;
import org.flowengine.workflow.domain.repository.ShareStepConfigRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ShareStepConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ShareStepConfigPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 共享步骤配置仓储适配器实现（DDD Infrastructure 层）
 * 通过 ShareStepConfigMapper 操作 fe_share_step_config 表。
 * <p>
 * 20261013-A0-2 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减，
 * 全部沿用 Mapper 既有实现，避免同一条过滤口径出现两份实现后各自漂移。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class ShareStepConfigRepositoryAdapter implements ShareStepConfigRepository {

    private final ShareStepConfigMapper shareStepConfigMapper;

    @Override
    public ShareStepConfig save(ShareStepConfig config) {
        ShareStepConfigPO po = convertToPO(config);
        // 20261013-A0-2 MP ASSIGN_ID 把生成的主键回填到 po 上，随后转回领域模型，
        // 调用方 saveShareConfig/copyShareConfig 要的就是这个回填后的 id
        shareStepConfigMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public Optional<ShareStepConfig> findById(Long id) {
        return Optional.ofNullable(convertToDomain(shareStepConfigMapper.selectById(id)));
    }

    @Override
    public void update(ShareStepConfig config) {
        // 20261013-A0-2 保持 updateById 的整条回写语义，不裁剪为部分列更新
        shareStepConfigMapper.updateById(convertToPO(config));
    }

    @Override
    public List<ShareStepConfig> findByProcId(String procId) {
        return convertToDomainList(shareStepConfigMapper.selectByProcId(procId));
    }

    @Override
    public List<ShareStepConfig> findByUserId(Long userId) {
        return convertToDomainList(shareStepConfigMapper.selectByUserId(userId));
    }

    @Override
    public List<ShareStepConfig> findPublicConfigs() {
        return convertToDomainList(shareStepConfigMapper.selectPublicConfigs());
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private ShareStepConfig convertToDomain(ShareStepConfigPO po) {
        if (po == null) {
            return null;
        }
        return ShareStepConfig.builder()
                .id(po.getId())
                .userId(po.getUserId())
                .userName(po.getUserName())
                .procId(po.getProcId())
                .procName(po.getProcName())
                .stepKey(po.getStepKey())
                .stepName(po.getStepName())
                .stepConfig(po.getStepConfig())
                .shareType(po.getShareType())
                .sourceConfigId(po.getSourceConfigId())
                .delFlag(po.getDelFlag())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .build();
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private ShareStepConfigPO convertToPO(ShareStepConfig config) {
        if (config == null) {
            return null;
        }
        ShareStepConfigPO po = new ShareStepConfigPO();
        po.setId(config.getId());
        po.setUserId(config.getUserId());
        po.setUserName(config.getUserName());
        po.setProcId(config.getProcId());
        po.setProcName(config.getProcName());
        po.setStepKey(config.getStepKey());
        po.setStepName(config.getStepName());
        po.setStepConfig(config.getStepConfig());
        po.setShareType(config.getShareType());
        po.setSourceConfigId(config.getSourceConfigId());
        po.setDelFlag(config.getDelFlag());
        po.setCreateTime(config.getCreateTime());
        po.setUpdateTime(config.getUpdateTime());
        return po;
    }

    private List<ShareStepConfig> convertToDomainList(List<ShareStepConfigPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}

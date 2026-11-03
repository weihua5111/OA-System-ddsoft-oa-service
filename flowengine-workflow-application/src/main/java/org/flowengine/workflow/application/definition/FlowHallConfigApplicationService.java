package org.flowengine.workflow.application.definition;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.application.definition.dto.FlowHallConfigConvert;
import org.flowengine.workflow.application.definition.dto.FlowHallConfigDTO;
import org.flowengine.workflow.domain.model.definition.FlowHallConfig;
import org.flowengine.workflow.domain.repository.FlowHallConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 流程「使用帮助（办事指南）」配置应用服务。
 *
 * 依赖：FlowHallConfigRepository（只允许注入端口，出现 *Mapper 即违反分层规范）
 * 被依赖：FlowHallConfigController
 * 约束：只做「取数 → 补齐审计字段 → 落库」的编排，业务规则留在领域层，JSON 编解码留在仓储适配器
 *
 * 20261104-chenweihua
 */
@Service
@RequiredArgsConstructor
public class FlowHallConfigApplicationService {

    private final FlowHallConfigRepository flowHallConfigRepository;

    /**
     * 读取某流程的用户配置。
     *
     * 返回 null 表示「该流程还没有用户配置」，此时由前端回落到 config.ts 里的默认数据 ——
     * 后端刻意不保存也不返回一份默认副本：默认文案是页面的一部分，
     * 存进库就变成同一份内容两处维护，改了前端还得刷库。
     */
    public FlowHallConfigDTO getByDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            throw new ServiceException("流程定义ID不能为空");
        }
        Optional<FlowHallConfig> config = flowHallConfigRepository.findByDefinitionId(definitionId);
        return config.map(FlowHallConfigConvert::toDTO).orElse(null);
    }

    /**
     * 保存配置：有则整行覆盖，无则新增。
     *
     * 一个流程一条记录，所以「保存」天然就是幂等的整份覆盖，不需要版本号或增量字段。
     * 并发下两个会话同时首次保存会被表上的部分唯一索引拦下一个，宁可报错也不留两条重复配置。
     */
    @Transactional(rollbackFor = Exception.class)
    public void save(FlowHallConfigDTO dto, String userId) {
        if (dto == null) {
            throw new ServiceException("使用帮助配置内容不能为空");
        }
        FlowHallConfig config = FlowHallConfigConvert.toEntity(dto);
        config.validateForSave();

        LocalDateTime now = LocalDateTime.now();
        config.setUpdateBy(userId);
        config.setUpdateTime(now);

        FlowHallConfig existed = flowHallConfigRepository.findByDefinitionId(dto.getDefinitionId()).orElse(null);
        if (existed == null) {
            config.setDelFlag(0);
            config.setCreateBy(userId);
            config.setCreateTime(now);
            flowHallConfigRepository.save(config);
            return;
        }
        // 覆盖写：主键与创建信息沿用库里那条，避免每次保存都换主键、把创建人冲成当前操作人
        config.setId(existed.getId());
        config.setCreateBy(existed.getCreateBy());
        config.setCreateTime(existed.getCreateTime());
        flowHallConfigRepository.update(config);
    }

    /**
     * 删除某流程的用户配置，页面随即回到默认数据。
     *
     * 逻辑删除，历史配置留在表里可追溯；再次保存会复用同一行的更新路径（旧行已 del_flag=1，
     * 查不到即走新增，由部分唯一索引保证不会与未删除行冲突）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            throw new ServiceException("流程定义ID不能为空");
        }
        flowHallConfigRepository.deleteByDefinitionId(definitionId);
    }
}

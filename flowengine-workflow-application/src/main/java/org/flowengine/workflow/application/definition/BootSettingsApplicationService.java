package org.flowengine.workflow.application.definition;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.definition.dto.BootSettingsDTO;
import org.flowengine.workflow.application.definition.dto.BootSettingsSaveRequest;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.domain.model.definition.BootSettings;
import org.flowengine.workflow.domain.repository.BootSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 引导配置应用服务 - 与j前端 trunk 100%对齐
 * 
 * 业务逻辑与j前端完全一致：
 * 1. findByFlowId: 根据流程ID查询引导配置
 * 2. saveBootSettings: 保存引导配置（新增或更新）
 * 
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BootSettingsApplicationService {

    private final BootSettingsRepository bootSettingsRepository;

    /**
     * 根据流程ID获取引导配置 - 与j前端 trunk 100%对齐
     * 
     * j前端逻辑:
     * 1. 根据 flowId 查询 fe_wf_guide_config 表
     * 2. 返回完整的 BootSettingsDTO 对象
     * 3. 如果没有配置，返回带默认值的对象
     *
     * @param flowId 流程定义ID
     * @return 引导配置DTO
     */
    public BootSettingsDTO findByFlowId(String flowId) {
        log.info("查询引导配置: flowId={}", flowId);
        
        // 查询数据库
        BootSettings bootSettings = bootSettingsRepository.findByDefinitionId(flowId).orElse(null);
        
        // 转换为DTO
        BootSettingsDTO dto = new BootSettingsDTO();
        dto.setFlowId(flowId);
        
        if (bootSettings != null) {
            dto.setId(bootSettings.getId() != null ? String.valueOf(bootSettings.getId()) : null);
            dto.setFlowId(bootSettings.getDefinitionId());
            dto.setBootCreateStatus(bootSettings.getBootCreateStatus());
            dto.setTraditionCreateStatus(bootSettings.getTraditionCreateStatus());
            dto.setBootCreateValue(bootSettings.getBootCreateValue());
            dto.setTraditionCreateValue(bootSettings.getTraditionCreateValue());
            dto.setCss(bootSettings.getCss());
            dto.setTabCss(bootSettings.getTabCss());
            dto.setTitle(bootSettings.getTitle());
            dto.setContent(bootSettings.getContent());
            dto.setBackgroundPicture(bootSettings.getBackgroundPicture());
            dto.setHeadSetting(bootSettings.getHeadSetting());
            dto.setTabSetting(bootSettings.getTabSetting());
            dto.setRightSetting(bootSettings.getRightSetting());
        } else {
            // 没有配置时返回默认值（与j前端一致）
            dto.setBootCreateStatus("0");
            dto.setTraditionCreateStatus("0");
            dto.setCss("1");
            dto.setTabCss("1");
        }
        
        return dto;
    }

    /**
     * 保存引导配置 - 与j前端 trunk 100%对齐
     * <p>
     * 走事务 + 同事务内反查校验：upsert 后立即 selectById 校验关键字段
     * （bootCreateStatus / traditionCreateStatus / css）一致；
     * 校验失败抛 {@link IllegalStateException} 触发回滚，由 Controller 映射为 R.fail，
     * 让前端能严格依据 saved 标志判断"数据真存到数据库了"。
     *
     * @param request 保存请求
     * @param userId 用户ID
     * @return 通用保存结果
     */
    @Transactional(rollbackFor = Exception.class)
    public SaveResult saveBootSettings(BootSettingsSaveRequest request, Long userId) {
        log.info("保存引导配置: flowId={}, bootCreateStatus={}, traditionCreateStatus={}",
                request.getFlowId(), request.getBootCreateStatus(), request.getTraditionCreateStatus());

        if (request == null || request.getFlowId() == null || request.getFlowId().isBlank()) {
            return SaveResult.fail("flowId 不能为空");
        }

        String userIdStr = userId != null ? String.valueOf(userId) : "system";
        LocalDateTime now = LocalDateTime.now();

        // 构建领域对象
        BootSettings bootSettings = BootSettings.builder()
                .definitionId(request.getFlowId())
                .bootCreateStatus(request.getBootCreateStatus())
                .traditionCreateStatus(request.getTraditionCreateStatus())
                .bootCreateValue(request.getBootCreateValue())
                .traditionCreateValue(request.getTraditionCreateValue())
                .css(request.getCss())
                .tabCss(request.getTabCss())
                .title(request.getTitle())
                .content(request.getContent())
                .backgroundPicture(request.getBackgroundPicture())
                .headSetting(request.getHeadSetting())
                .tabSetting(request.getTabSetting())
                .rightSetting(request.getRightSetting())
                .updateBy(userIdStr)
                .updateTime(now)
                .build();

        // 检查是新增还是更新
        if (request.getId() != null && !request.getId().isEmpty()) {
            // 更新
            Long id;
            try {
                id = Long.parseLong(request.getId());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("引导配置 id 不合法: " + request.getId(), e);
            }
            bootSettings.setId(id);
            bootSettings = bootSettingsRepository.update(bootSettings);
            log.info("更新引导配置成功: id={}", bootSettings.getId());
        } else {
            // 先查询是否已存在
            BootSettings existing = bootSettingsRepository.findByDefinitionId(request.getFlowId()).orElse(null);
            if (existing != null) {
                // 更新
                bootSettings.setId(existing.getId());
                bootSettings.setCreateBy(existing.getCreateBy());
                bootSettings.setCreateTime(existing.getCreateTime());
                bootSettings = bootSettingsRepository.update(bootSettings);
                log.info("更新引导配置成功: id={}", bootSettings.getId());
            } else {
                // 新增
                bootSettings.setId(null);
                bootSettings.setCreateBy(userIdStr);
                bootSettings.setCreateTime(now);
                bootSettings = bootSettingsRepository.save(bootSettings);
                log.info("新增引导配置成功: flowId={}", request.getFlowId());
            }
        }

        // 同事务内反查校验：必须能按 id/flowId 查到且关键字段值一致
        BootSettings verified = bootSettingsRepository.findByDefinitionId(request.getFlowId()).orElse(null);
        if (verified == null || !request.getFlowId().equals(verified.getDefinitionId())) {
            throw new IllegalStateException("引导配置持久化校验失败: flowId=" + request.getFlowId()
                    + ", id=" + bootSettings.getId() + ", verified=" + verified);
        }
        if (!equalsStr(request.getBootCreateStatus(), verified.getBootCreateStatus())
                || !equalsStr(request.getTraditionCreateStatus(), verified.getTraditionCreateStatus())
                || !equalsStr(request.getCss(), verified.getCss())) {
            throw new IllegalStateException("引导配置关键字段值校验失败: flowId=" + request.getFlowId()
                    + ", expected={bootCreateStatus:" + request.getBootCreateStatus()
                    + ", traditionCreateStatus:" + request.getTraditionCreateStatus()
                    + ", css:" + request.getCss() + "}, verified=" + verified);
        }
        return SaveResult.ok(String.valueOf(verified.getId()));
    }

    private static boolean equalsStr(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    /**
     * 删除引导配置
     *
     * @param id 配置ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Long id) {
        log.info("删除引导配置: id={}", id);
        bootSettingsRepository.deleteById(id);
    }
}

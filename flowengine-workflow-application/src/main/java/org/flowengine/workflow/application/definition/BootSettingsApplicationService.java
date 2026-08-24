package org.flowengine.workflow.application.definition;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.definition.dto.BootSettingsDTO;
import org.flowengine.workflow.application.definition.dto.BootSettingsSaveRequest;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.infrastructure.workflow.mapper.BootSettingsMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.BootSettingsPO;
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

    private final BootSettingsMapper bootSettingsMapper;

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
        BootSettingsPO po = bootSettingsMapper.selectByFlowId(flowId);
        
        // 转换为DTO
        BootSettingsDTO dto = new BootSettingsDTO();
        dto.setFlowId(flowId);
        
        if (po != null) {
            dto.setId(po.getId() != null ? String.valueOf(po.getId()) : null);
            dto.setFlowId(po.getDefinitionId());
            dto.setBootCreateStatus(po.getBootCreateStatus());
            dto.setTraditionCreateStatus(po.getTraditionCreateStatus());
            dto.setBootCreateValue(po.getBootCreateValue());
            dto.setTraditionCreateValue(po.getTraditionCreateValue());
            dto.setCss(po.getCss());
            dto.setTabCss(po.getTabCss());
            dto.setTitle(po.getTitle());
            dto.setContent(po.getContent());
            dto.setBackgroundPicture(po.getBackgroundPicture());
            dto.setHeadSetting(po.getHeadSetting());
            dto.setTabSetting(po.getTabSetting());
            dto.setRightSetting(po.getRightSetting());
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

        // 构建PO对象
        BootSettingsPO po = new BootSettingsPO();
        po.setDefinitionId(request.getFlowId());
        po.setBootCreateStatus(request.getBootCreateStatus());
        po.setTraditionCreateStatus(request.getTraditionCreateStatus());
        po.setBootCreateValue(request.getBootCreateValue());
        po.setTraditionCreateValue(request.getTraditionCreateValue());
        po.setCss(request.getCss());
        po.setTabCss(request.getTabCss());
        po.setTitle(request.getTitle());
        po.setContent(request.getContent());
        po.setBackgroundPicture(request.getBackgroundPicture());
        po.setHeadSetting(request.getHeadSetting());
        po.setTabSetting(request.getTabSetting());
        po.setRightSetting(request.getRightSetting());
        po.setUpdateBy(userIdStr);
        po.setUpdateTime(now);

        // 检查是新增还是更新
        if (request.getId() != null && !request.getId().isEmpty()) {
            // 更新
            Long id;
            try {
                id = Long.parseLong(request.getId());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("引导配置 id 不合法: " + request.getId(), e);
            }
            po.setId(id);
            po.setUpdateTime(now);
            int rows = bootSettingsMapper.updateById(po);
            if (rows <= 0) {
                throw new IllegalStateException("更新引导配置失败(影响行数=0): id=" + po.getId());
            }
            log.info("更新引导配置成功: id={}", po.getId());
        } else {
            // 先查询是否已存在
            BootSettingsPO existing = bootSettingsMapper.selectByFlowId(request.getFlowId());
            if (existing != null) {
                // 更新
                po.setId(existing.getId());
                po.setCreateBy(existing.getCreateBy());
                po.setCreateTime(existing.getCreateTime());
                po.setUpdateTime(now);
                int rows = bootSettingsMapper.updateById(po);
                if (rows <= 0) {
                    throw new IllegalStateException("更新引导配置失败(影响行数=0): id=" + po.getId());
                }
                log.info("更新引导配置成功: id={}", po.getId());
            } else {
                // 新增
                po.setId(null); // 让数据库自动生成
                po.setCreateBy(userIdStr);
                po.setCreateTime(now);
                int rows = bootSettingsMapper.insert(po);
                if (rows <= 0 || po.getId() == null) {
                    throw new IllegalStateException("新增引导配置失败(影响行数=0): flowId=" + request.getFlowId());
                }
                log.info("新增引导配置成功: flowId={}", request.getFlowId());
            }
        }

        // 同事务内反查校验：必须能按 id/flowId 查到且关键字段值一致
        BootSettingsPO verified = po.getId() != null
                ? bootSettingsMapper.selectById(po.getId())
                : bootSettingsMapper.selectByFlowId(request.getFlowId());
        if (verified == null || !request.getFlowId().equals(verified.getDefinitionId())) {
            throw new IllegalStateException("引导配置持久化校验失败: flowId=" + request.getFlowId()
                    + ", id=" + po.getId() + ", verified=" + verified);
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
        bootSettingsMapper.deleteById(id);
    }
}

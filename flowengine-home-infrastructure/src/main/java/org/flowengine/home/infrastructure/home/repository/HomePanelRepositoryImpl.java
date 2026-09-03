package org.flowengine.home.infrastructure.home.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.home.domain.model.home.aggregate.HomePanel;
import org.flowengine.home.domain.repository.HomePanelRepository;
import org.flowengine.home.infrastructure.home.entity.FeHomePanelPO;
import org.flowengine.home.infrastructure.home.mapper.FeHomePanelMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 首页面板仓储实现（基础设施层）。
 *
 * <p>将 MyBatis-Plus 持久化对象 {@link FeHomePanelPO} 与聚合根 {@link HomePanel} 互转，
 * 暴露给领域层与上层应用层。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Repository
@RequiredArgsConstructor
public class HomePanelRepositoryImpl implements HomePanelRepository {

    private final FeHomePanelMapper mapper;

    @Override
    public List<HomePanel> findByUserId(String userId) {
        return mapper.selectByUserId(userId).stream().map(this::toDomain).toList();
    }

    @Override
    public HomePanel findDefaultPanel() {
        FeHomePanelPO po = mapper.selectDefaultPanel();
        return po == null ? null : toDomain(po);
    }

    @Override
    public HomePanel findByPanelCode(String panelCode, String userId) {
        FeHomePanelPO po = mapper.selectByPanelCode(panelCode, userId);
        return po == null ? null : toDomain(po);
    }

    @Override
    public HomePanel save(HomePanel panel) {
        FeHomePanelPO po = toPO(panel);
        // 新增场景：空 ID 由 insertPanel 回填；已有 ID 走 updatePanel
        if (po.getId() == null) {
            mapper.insertPanel(po);
        } else {
            mapper.updatePanel(po);
        }
        return toDomain(po);
    }

    @Override
    public int delete(Long panelId, String userId) {
        return mapper.deletePanel(panelId, userId);
    }

    @Override
    public int setDefault(Long panelId, String userId) {
        return mapper.setDefaultPanel(panelId, userId);
    }

    // ============== 领域 ↔ PO 字段拷贝 ==============

    private HomePanel toDomain(FeHomePanelPO po) {
        return HomePanel.builder()
            .id(po.getId())
            .panelCode(po.getPanelCode())
            .panelName(po.getPanelName())
            .panelConfig(po.getPanelConfig())
            .isDefault(po.getIsDefault())
            .userId(po.getUserId())
            .createBy(po.getCreateBy())
            .createTime(po.getCreateTime())
            .updateBy(po.getUpdateBy())
            .updateTime(po.getUpdateTime())
            .delFlag(po.getDelFlag())
            .tenantCode(po.getTenantCode())
            .build();
    }

    private FeHomePanelPO toPO(HomePanel domain) {
        FeHomePanelPO po = new FeHomePanelPO();
        po.setId(domain.getId());
        po.setPanelCode(domain.getPanelCode());
        po.setPanelName(domain.getPanelName());
        po.setPanelConfig(domain.getPanelConfig());
        po.setIsDefault(domain.getIsDefault());
        po.setUserId(domain.getUserId());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy() == null ? domain.getCreateBy() : domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime() == null ? LocalDateTime.now() : domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag() == null ? "0" : domain.getDelFlag());
        po.setTenantCode(domain.getTenantCode() == null ? "" : domain.getTenantCode());
        return po;
    }
}

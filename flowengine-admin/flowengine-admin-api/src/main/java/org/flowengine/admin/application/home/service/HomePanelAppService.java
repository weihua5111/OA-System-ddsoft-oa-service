package org.flowengine.admin.application.home.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.HomePanelDTO;
import org.flowengine.admin.application.home.dto.PanelItemDTO;
import org.flowengine.admin.application.home.dto.SaveHomePanelRequest;
import org.flowengine.admin.domain.entity.HomePanelEntity;
import org.flowengine.admin.infrastructure.mapper.HomePanelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 首页面板应用服务
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class HomePanelAppService {

    private final HomePanelMapper homePanelMapper;
    private final ObjectMapper objectMapper;

    /**
     * 获取所有首页模板列表(管理员)
     */
    public List<HomePanelDTO> getHomePanelList() {
        log.info("获取所有首页模板列表");
        LambdaQueryWrapper<HomePanelEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.orderByDesc(HomePanelEntity::getCreateTime);
        List<HomePanelEntity> entities = homePanelMapper.selectList(wrapper);
        return entities.stream().map(this::toDTO).toList();
    }

    /**
     * 获取指定模板详情
     */
    public HomePanelDTO getHomePanelById(Long id) {
        log.info("获取首页模板详情: id={}", id);
        HomePanelEntity entity = homePanelMapper.selectById(id);
        return entity != null ? toDTO(entity) : null;
    }

    /**
     * 根据面板代码获取模板
     */
    public HomePanelDTO getHomePanelByCode(String panelCode) {
        log.info("获取首页模板详情: panelCode={}", panelCode);
        LambdaQueryWrapper<HomePanelEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(HomePanelEntity::getPanelCode, panelCode);
        HomePanelEntity entity = homePanelMapper.selectOne(wrapper);
        return entity != null ? toDTO(entity) : null;
    }

    /**
     * 保存首页模板
     */
    public HomePanelDTO saveHomePanel(SaveHomePanelRequest request, String userId) {
        log.info("保存首页模板: panelName={}, userId={}", request.getPanelName(), userId);
        LocalDateTime now = LocalDateTime.now();

        HomePanelEntity entity = new HomePanelEntity();
        entity.setPanelCode(request.getPanelCode());
        entity.setPanelName(request.getPanelName());
        entity.setPanelConfig(request.getPanelConfig());
        entity.setIsDefault(request.getIsDefault() != null ? request.getIsDefault() : "0");
        entity.setCreateBy(userId);
        entity.setCreateTime(now);
        entity.setUpdateBy(userId);
        entity.setUpdateTime(now);
        entity.setDelFlag("0");

        if (request.getId() != null) {
            entity.setId(request.getId());
            homePanelMapper.updateById(entity);
        } else {
            homePanelMapper.insert(entity);
        }

        return toDTO(entity);
    }

    /**
     * 删除首页模板
     */
    public boolean delHomePanel(Long id) {
        log.info("删除首页模板: id={}", id);
        return homePanelMapper.deleteById(id) > 0;
    }

    /**
     * 获取用户首页模板
     */
    public HomePanelDTO getUserHomePanel(String userId) {
        log.info("获取用户首页模板: userId={}", userId);
        // 先查询默认模板
        LambdaQueryWrapper<HomePanelEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(HomePanelEntity::getIsDefault, "1")
               .orderByDesc(HomePanelEntity::getCreateTime)
               .last("LIMIT 1");
        HomePanelEntity entity = homePanelMapper.selectOne(wrapper);
        return entity != null ? toDTO(entity) : getDefaultPanel();
    }

    /**
     * 获取默认面板
     */
    private HomePanelDTO getDefaultPanel() {
        HomePanelDTO defaultPanel = new HomePanelDTO();
        defaultPanel.setId(1L);
        defaultPanel.setPanelCode("1");
        defaultPanel.setPanelName("Default Panel");
        defaultPanel.setPanelConfig(getDefaultPanelData());
        defaultPanel.setIsDefault("1");
        return defaultPanel;
    }

    /**
     * 获取默认面板数据
     */
    private List<PanelItemDTO> getDefaultPanelData() {
        List<PanelItemDTO> defaultData = new ArrayList<>();

        defaultData.add(createPanelItem("0", 0, 0, 9, 4, "backlog", "Backlog"));
        defaultData.add(createPanelItem("1", 9, 0, 3, 7, "checkingIn", "Check In"));
        defaultData.add(createPanelItem("2", 0, 4, 9, 12, "businessPanel", "Business"));
        defaultData.add(createPanelItem("3", 0, 16, 6, 10, "taskPanel", "Tasks"));
        defaultData.add(createPanelItem("4", 6, 16, 3, 10, "comment", "Comments"));
        defaultData.add(createPanelItem("5", 9, 7, 3, 11, "newsPanel", "News"));
        defaultData.add(createPanelItem("6", 9, 18, 3, 10, "rankingList", "Ranking"));
        defaultData.add(createPanelItem("7", 0, 26, 9, 9, "conferencePlanel", "Meeting"));
        defaultData.add(createPanelItem("8", 0, 35, 6, 10, "slideshow", "Slideshow"));
        defaultData.add(createPanelItem("9", 6, 35, 3, 10, "fliePanel", "Files"));
        defaultData.add(createPanelItem("10", 9, 35, 3, 10, "QuickApplication", "Quick App"));

        return defaultData;
    }

    private PanelItemDTO createPanelItem(String i, int x, int y, int w, int h, String name, String label) {
        PanelItemDTO item = new PanelItemDTO();
        item.setI(i);
        item.setX(x);
        item.setY(y);
        item.setW(w);
        item.setH(h);
        item.setName(name);
        item.setLabel(label);
        return item;
    }

    /**
     * 实体转DTO
     */
    private HomePanelDTO toDTO(HomePanelEntity entity) {
        HomePanelDTO dto = new HomePanelDTO();
        dto.setId(entity.getId());
        dto.setPanelCode(entity.getPanelCode());
        dto.setPanelName(entity.getPanelName());
        dto.setIsDefault(entity.getIsDefault());
        dto.setUserId(entity.getCreateBy() != null ? String.valueOf(entity.getCreateBy()) : null);
        dto.setCreateTime(entity.getCreateTime() != null ? entity.getCreateTime().toString() : null);

        try {
            if (entity.getPanelConfig() != null && !entity.getPanelConfig().isBlank()) {
                dto.setPanelConfig(objectMapper.readValue(entity.getPanelConfig(), new TypeReference<>() {}));
            } else {
                dto.setPanelConfig(Collections.emptyList());
            }
        } catch (JsonProcessingException e) {
            log.error("反序列化面板数据失败", e);
            dto.setPanelConfig(Collections.emptyList());
        }

        return dto;
    }
}

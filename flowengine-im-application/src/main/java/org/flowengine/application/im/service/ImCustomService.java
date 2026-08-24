package org.flowengine.application.im.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.application.im.dto.CustomListDTO;
import org.flowengine.application.im.dto.TopLeftCornerDTO;
import org.flowengine.infrastructure.im.mapper.ImCustomListMapper;
import org.flowengine.infrastructure.im.mapper.ImTopLeftCornerMapper;
import org.flowengine.infrastructure.im.po.ImCustomListPO;
import org.flowengine.infrastructure.im.po.ImTopLeftCornerPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 20260401-陈伟华-新增：自定义列表和角标服务
 */
@Service
@RequiredArgsConstructor
public class ImCustomService {

    private final ImCustomListMapper customListMapper;
    private final ImTopLeftCornerMapper topLeftCornerMapper;

    // ==================== 自定义列表 ====================

    /**
     * 获取所有自定义列表
     */
    public List<CustomListDTO> getAllCustomLists() {
        List<ImCustomListPO> lists = customListMapper.selectList(null);
        return lists.stream().map(this::toCustomListDTO).toList();
    }

    /**
     * 获取自定义列表详情
     */
    public CustomListDTO getCustomListById(String id) {
        ImCustomListPO po = customListMapper.selectById(id);
        return po != null ? toCustomListDTO(po) : null;
    }

    /**
     * 创建自定义列表
     */
    @Transactional
    public CustomListDTO createCustomList(CustomListDTO dto, String userId) {
        ImCustomListPO po = new ImCustomListPO();
        po.setListName(dto.listName());
        po.setPhoto(dto.photo());
        po.setCustomListUrl(dto.customListUrl());
        po.setUrlType(dto.urlType());
        po.setUrlContent(dto.urlContent());
        po.setAuthorityManagement(dto.authorityManagement());
        po.setAuthorityManagementContent(dto.authorityManagementContent());
        po.setNum(dto.num());
        po.setCreateBy(userId);
        customListMapper.insert(po);
        return toCustomListDTO(po);
    }

    /**
     * 更新自定义列表
     */
    @Transactional
    public CustomListDTO updateCustomList(CustomListDTO dto, String userId) {
        ImCustomListPO po = customListMapper.selectById(dto.customListId());
        if (po == null) {
            throw new IllegalArgumentException("自定义列表不存在");
        }
        po.setListName(dto.listName());
        po.setPhoto(dto.photo());
        po.setCustomListUrl(dto.customListUrl());
        po.setUrlType(dto.urlType());
        po.setUrlContent(dto.urlContent());
        po.setAuthorityManagement(dto.authorityManagement());
        po.setAuthorityManagementContent(dto.authorityManagementContent());
        po.setNum(dto.num());
        po.setUpdateBy(userId);
        customListMapper.updateById(po);
        return toCustomListDTO(po);
    }

    /**
     * 删除自定义列表
     */
    @Transactional
    public void deleteCustomList(String id, String userId) {
        ImCustomListPO po = customListMapper.selectById(id);
        if (po == null) {
            throw new IllegalArgumentException("自定义列表不存在");
        }
        customListMapper.deleteById(id);
    }

    // ==================== 角标定制 ====================

    /**
     * 获取所有角标配置
     */
    public List<TopLeftCornerDTO> getAllTopLeftCorners() {
        List<ImTopLeftCornerPO> corners = topLeftCornerMapper.selectList(null);
        return corners.stream().map(this::toTopLeftCornerDTO).toList();
    }

    /**
     * 获取角标详情
     */
    public TopLeftCornerDTO getTopLeftCornerById(String id) {
        ImTopLeftCornerPO po = topLeftCornerMapper.selectById(id);
        return po != null ? toTopLeftCornerDTO(po) : null;
    }

    /**
     * 创建角标配置
     */
    @Transactional
    public TopLeftCornerDTO createTopLeftCorner(TopLeftCornerDTO dto, String userId) {
        ImTopLeftCornerPO po = new ImTopLeftCornerPO();
        po.setPhoto(dto.photo());
        po.setLeftCornerPosition(dto.leftCornerPosition());
        po.setOverallArrangement(dto.overallArrangement());
        po.setLeftCornerUrl(dto.leftCornerUrl());
        po.setUrlType(dto.urlType() != null ? String.valueOf(dto.urlType()) : null);
        po.setUrlContent(dto.urlContent());
        po.setAuthorityManagement(dto.authorityManagement());
        po.setAuthorityManagementContent(dto.authorityManagementContent());
        po.setNum(dto.num());
        po.setCreateBy(userId);
        topLeftCornerMapper.insert(po);
        return toTopLeftCornerDTO(po);
    }

    /**
     * 更新角标配置
     */
    @Transactional
    public TopLeftCornerDTO updateTopLeftCorner(TopLeftCornerDTO dto, String userId) {
        ImTopLeftCornerPO po = topLeftCornerMapper.selectById(dto.leftCornerId());
        if (po == null) {
            throw new IllegalArgumentException("角标配置不存在");
        }
        po.setPhoto(dto.photo());
        po.setLeftCornerPosition(dto.leftCornerPosition());
        po.setOverallArrangement(dto.overallArrangement());
        po.setLeftCornerUrl(dto.leftCornerUrl());
        po.setUrlType(dto.urlType() != null ? String.valueOf(dto.urlType()) : null);
        po.setUrlContent(dto.urlContent());
        po.setAuthorityManagement(dto.authorityManagement());
        po.setAuthorityManagementContent(dto.authorityManagementContent());
        po.setNum(dto.num());
        po.setUpdateBy(userId);
        topLeftCornerMapper.updateById(po);
        return toTopLeftCornerDTO(po);
    }

    /**
     * 删除角标配置
     */
    @Transactional
    public void deleteTopLeftCorner(String id, String userId) {
        ImTopLeftCornerPO po = topLeftCornerMapper.selectById(id);
        if (po == null) {
            throw new IllegalArgumentException("角标配置不存在");
        }
        topLeftCornerMapper.deleteById(id);
    }

    // ==================== DTO转换 ====================

    private CustomListDTO toCustomListDTO(ImCustomListPO po) {
        return new CustomListDTO(
            po.getCustomListId(),
            po.getPhoto(),
            po.getListName(),
            po.getCustomListUrl(),
            po.getUrlType(),
            po.getUrlContent(),
            po.getAuthorityManagement(),
            po.getAuthorityManagementContent(),
            po.getNum(),
            po.getCreateBy(),
            po.getCreateTime()
        );
    }

    private TopLeftCornerDTO toTopLeftCornerDTO(ImTopLeftCornerPO po) {
        return new TopLeftCornerDTO(
            po.getId() != null ? String.valueOf(po.getId()) : null,
            po.getPhoto(),
            po.getLeftCornerPosition(),
            po.getOverallArrangement(),
            po.getLeftCornerUrl(),
            po.getUrlType() != null ? Integer.parseInt(po.getUrlType()) : null,
            po.getUrlContent(),
            po.getAuthorityManagement(),
            po.getAuthorityManagementContent(),
            po.getNum(),
            po.getCreateBy(),
            po.getCreateTime()
        );
    }
}

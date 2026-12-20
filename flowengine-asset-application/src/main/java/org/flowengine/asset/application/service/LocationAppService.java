package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.LocationSaveDTO;
import org.flowengine.asset.application.dto.StatusDTO;
import org.flowengine.asset.application.vo.LocationVO;
import org.flowengine.asset.domain.enums.LocationType;
import org.flowengine.asset.domain.model.entity.AssetLocation;
import org.flowengine.asset.domain.model.query.LocationQuery;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.asset.domain.model.repository.AssetLocationRepository;
import org.flowengine.asset.domain.service.LocationPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 位置树编排。20261219-chenweihua：停用/删除先按子树聚合资产数，
 * 一次 IN 查询给出确定答复，不在循环里逐位置 count。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class LocationAppService {

    private final AssetLocationRepository locationRepository;
    private final AssetInfoRepository assetInfoRepository;
    private final AssetLogWriter logWriter;

    public List<LocationVO> tree(AssetContext ctx) {
        List<AssetLocation> all = locationRepository.findAll(ctx.tenantId(), new LocationQuery(null, null, null, null));
        Map<Long, List<AssetLocation>> children = new LinkedHashMap<>();
        Set<Long> ids = new HashSet<>();
        for (AssetLocation location : all) {
            ids.add(location.getId());
            children.computeIfAbsent(parent(location), k -> new ArrayList<>()).add(location);
        }
        return all.stream()
                .filter(l -> parent(l) == null || !ids.contains(parent(l)))
                .map(root -> toTree(root, children)).toList();
    }

    public List<Long> subtreeIds(AssetContext ctx, Long locationId) {
        if (locationId == null) {
            return List.of();
        }
        List<AssetLocation> all = locationRepository.findAll(ctx.tenantId(), new LocationQuery(null, null, null, null));
        Map<Long, List<AssetLocation>> children = new LinkedHashMap<>();
        for (AssetLocation location : all) {
            children.computeIfAbsent(parent(location), k -> new ArrayList<>()).add(location);
        }
        List<Long> result = new ArrayList<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(locationId);
        while (!queue.isEmpty()) {
            Long current = queue.removeFirst();
            result.add(current);
            for (AssetLocation child : children.getOrDefault(current, List.of())) {
                queue.addLast(child.getId());
            }
        }
        return result;
    }

    public LocationVO add(AssetContext ctx, LocationSaveDTO dto) {
        requireText(dto.locationCode(), "位置编码");
        requireText(dto.locationName(), "位置名称");
        String type = dto.locationType() == null || dto.locationType().isBlank() ? "room" : dto.locationType();
        if (!LocationType.isValid(type)) {
            throw new ServiceException("[ASSET_001] 位置类型非法");
        }
        long parentId = parseParent(dto.parentId());
        AssetLocation parent = null;
        if (parentId != 0L) {
            parent = require(parentId);
            LocationPolicy.assertLeaf(parent);
            parent.setIsLeaf("0");
            locationRepository.save(parent);
        }
        AssetLocation location = new AssetLocation();
        location.setTenantId(ctx.tenantId());
        location.setLocationCode(dto.locationCode());
        location.setLocationName(dto.locationName());
        location.setParentId(parentId);
        location.setLevel(parent == null ? 1 : parent.getLevel() + 1);
        location.setLocationType(type);
        location.setAddress(dto.address());
        location.setManagerUserId(parseOptional(dto.managerUserId()));
        location.setCapacity(dto.capacity());
        location.setIsVirtual(dto.isVirtual() == null ? "0" : dto.isVirtual());
        location.setSortOrder(dto.sortOrder() == null ? 0 : dto.sortOrder());
        location.setRemark(dto.remark());
        location.setCreateBy(ctx.userId());
        location.setCreateTime(LocalDateTime.now());
        AssetLocation saved = locationRepository.save(location);
        logWriter.audit(ctx, "fe_asset_location", saved.getId(), "ADD", Map.of(), fields(saved));
        return MasterDataAssembler.location(saved);
    }

    public LocationVO update(AssetContext ctx, String id, LocationSaveDTO dto) {
        AssetLocation location = require(AssetIds.parse(id));
        if (dto.locationCode() != null && !dto.locationCode().equals(location.getLocationCode())) {
            throw new ServiceException("[ASSET_008] 位置编码创建后不可修改");
        }
        Map<String, Object> before = fields(location);
        Long newParent = parseOptional(dto.parentId());
        if (newParent != null && !newParent.equals(location.getParentId())) {
            if (assetInfoRepository.countByLocationIds(ctx.tenantId(), subtreeIds(ctx, location.getId())) > 0) {
                throw new ServiceException("[ASSET_008] 位置已挂资产，禁止改父节点");
            }
            location.setParentId(newParent);
        }
        requireText(dto.locationName(), "位置名称");
        location.setLocationName(dto.locationName());
        location.setLocationType(dto.locationType());
        location.setAddress(dto.address());
        location.setManagerUserId(parseOptional(dto.managerUserId()));
        location.setCapacity(dto.capacity());
        location.setIsVirtual(dto.isVirtual() == null ? location.getIsVirtual() : dto.isVirtual());
        location.setSortOrder(dto.sortOrder() == null ? 0 : dto.sortOrder());
        location.setRemark(dto.remark());
        location.setRevision(dto.revision());
        location.setUpdateBy(ctx.userId());
        location.setUpdateTime(LocalDateTime.now());
        AssetLocation saved = locationRepository.save(location);
        logWriter.audit(ctx, "fe_asset_location", saved.getId(), "UPDATE", before, fields(saved));
        return MasterDataAssembler.location(saved);
    }

    public LocationVO status(AssetContext ctx, String id, StatusDTO dto) {
        AssetLocation location = require(AssetIds.parse(id));
        String status = LocationPolicy.normalizeStatus(dto.status());
        if ("1".equals(status)) {
            LocationPolicy.assertCanDisable(location,
                    assetInfoRepository.countByLocationIds(ctx.tenantId(), subtreeIds(ctx, location.getId())));
        }
        Map<String, Object> before = fields(location);
        location.setStatus(status);
        location.setUpdateBy(ctx.userId());
        location.setUpdateTime(LocalDateTime.now());
        AssetLocation saved = locationRepository.save(location);
        logWriter.audit(ctx, "fe_asset_location", saved.getId(), "STATUS", before, fields(saved));
        return MasterDataAssembler.location(saved);
    }

    public void remove(AssetContext ctx, String id) {
        AssetLocation location = require(AssetIds.parse(id));
        LocationPolicy.assertCanRemove(
                locationRepository.countChildren(ctx.tenantId(), location.getId()),
                assetInfoRepository.countByLocationIds(ctx.tenantId(), subtreeIds(ctx, location.getId())));
        locationRepository.logicalDeleteById(location.getId());
        logWriter.audit(ctx, "fe_asset_location", location.getId(), "REMOVE", fields(location), Map.of());
    }

    private AssetLocation require(Long id) {
        return locationRepository.findById(id)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 位置不存在或已删除"));
    }

    private Long parent(AssetLocation location) {
        return location.getParentId() == null ? 0L : location.getParentId();
    }

    private long parseParent(String value) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[ASSET_001] 父节点不能为空");
        }
        return parseOptional(value);
    }

    private Long parseOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            throw new ServiceException("[ASSET_001] 位置 ID 格式错误");
        }
    }

    private void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[ASSET_001] " + name + "不能为空");
        }
    }

    private Map<String, Object> fields(AssetLocation location) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("locationCode", location.getLocationCode());
        fields.put("locationName", location.getLocationName());
        fields.put("parentId", location.getParentId());
        fields.put("status", location.getStatus());
        return fields;
    }

    private LocationVO toTree(AssetLocation location, Map<Long, List<AssetLocation>> children) {
        LocationVO vo = MasterDataAssembler.location(location);
        List<LocationVO> nested = children.getOrDefault(location.getId(), List.of()).stream()
                .map(child -> toTree(child, children)).toList();
        vo.setChildren(nested);
        vo.setIsLeaf(nested.isEmpty() ? "1" : "0");
        return vo;
    }
}

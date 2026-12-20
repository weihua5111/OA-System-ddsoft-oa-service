package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.GroupSaveDTO;
import org.flowengine.asset.application.vo.GroupVO;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.AssetGroup;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.query.GroupQuery;
import org.flowengine.asset.domain.model.repository.AssetGroupRepository;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.asset.domain.model.repository.GroupItemRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class GroupAppService {

    private static final int MAX_PAGE_SIZE = 200;

    private final AssetGroupRepository repository;
    private final GroupItemRepository itemRepository;
    private final AssetInfoRepository infoRepository;
    private final AssetLogWriter logWriter;

    public PageResult<GroupVO> page(AssetContext ctx, int pageNum, int pageSize, GroupQuery query) {
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new ServiceException("[ASSET_001] pageSize 必须在 1~200 之间");
        }
        PageResult<AssetGroup> page = repository.selectPage(ctx.tenantId(), pageNum, pageSize, query);
        Map<Long, Integer> counts = itemRepository.countByGroupIds(ctx.tenantId(),
                page.getRows().stream().map(AssetGroup::getId).toList());
        List<GroupVO> rows = new ArrayList<>();
        for (AssetGroup group : page.getRows()) {
            GroupVO vo = new GroupVO();
            vo.setId(String.valueOf(group.getId()));
            vo.setGroupNo(group.getGroupNo());
            vo.setGroupName(group.getGroupName());
            vo.setGroupType(group.getGroupType());
            vo.setStatus(group.getStatus());
            vo.setRevision(group.getRevision());
            vo.setAssetCount(counts.getOrDefault(group.getId(), 0));
            rows.add(vo);
        }
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    public GroupVO add(AssetContext ctx, GroupSaveDTO dto) {
        requireText(dto.groupName(), "资产组名称");
        requireText(dto.groupType(), "资产组类型");
        List<Long> assetIds = parseAssetIds(dto.assetIds());
        checkAssets(ctx, assetIds);
        String groupNo = "GRP-" + System.currentTimeMillis();
        if (repository.findByGroupNo(ctx.tenantId(), groupNo).isPresent()) {
            throw new ServiceException("[ASSET_008] 资产组编号冲突，请重试");
        }
        AssetGroup group = new AssetGroup();
        group.setTenantId(ctx.tenantId());
        group.setGroupNo(groupNo);
        group.setGroupName(dto.groupName());
        group.setGroupType(dto.groupType());
        group.setStatus("0");
        group.setAssetCount(assetIds.size());
        group.setRemark(dto.remark());
        group.setCreateBy(ctx.userId());
        group.setCreateTime(LocalDateTime.now());
        AssetGroup saved = repository.save(group);
        itemRepository.saveAll(ctx.tenantId(), saved.getId(), assetIds, ctx.userId());
        logWriter.audit(ctx, "fe_asset_group", saved.getId(), "ADD", Map.of(),
                Map.of("groupName", saved.getGroupName()));
        for (Long assetId : assetIds) {
            logWriter.event(ctx, infoRepository.findById(assetId).orElseThrow(),
                    EventType.GROUP_CHANGED.code(), null, saved.getGroupName(), null);
        }
        return toVO(saved, assetIds.size());
    }

    public GroupVO update(AssetContext ctx, String id, GroupSaveDTO dto) {
        AssetGroup group = repository.findById(AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 资产组不存在"));
        Map<String, Object> before = Map.of("groupName", group.getGroupName(),
                "groupType", group.getGroupType(), "status", group.getStatus());
        boolean dissolved = Boolean.TRUE.equals(dto.dissolved());
        List<Long> assetIds = dissolved ? List.of() : parseAssetIds(dto.assetIds());
        if (!dissolved) {
            checkAssets(ctx, assetIds);
        }
        group.setGroupName(dto.groupName() == null ? group.getGroupName() : dto.groupName());
        group.setGroupType(dto.groupType() == null ? group.getGroupType() : dto.groupType());
        group.setRemark(dto.remark());
        group.setStatus(dissolved ? "1" : "0");
        group.setAssetCount(assetIds.size());
        group.setRevision(dto.revision());
        group.setUpdateBy(ctx.userId());
        group.setUpdateTime(LocalDateTime.now());
        AssetGroup saved = repository.save(group);
        itemRepository.deleteByGroupId(ctx.tenantId(), saved.getId());
        itemRepository.saveAll(ctx.tenantId(), saved.getId(), assetIds, ctx.userId());
        logWriter.audit(ctx, "fe_asset_group", saved.getId(), dissolved ? "DISSOLVE" : "UPDATE",
                before, Map.of("groupName", saved.getGroupName(), "status", saved.getStatus()));
        return toVO(saved, assetIds.size());
    }

    private void checkAssets(AssetContext ctx, List<Long> assetIds) {
        if (assetIds.isEmpty()) {
            return;
        }
        List<AssetInfo> found = infoRepository.findByIds(ctx.tenantId(), assetIds);
        if (found.size() != assetIds.size()) {
            throw new ServiceException("[ASSET_002] 资产 ID 存在无效项");
        }
    }

    private List<Long> parseAssetIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return ids.stream().map(AssetIds::parse).distinct().toList();
    }

    private void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[ASSET_001] " + name + "不能为空");
        }
    }

    private GroupVO toVO(AssetGroup group, int assetCount) {
        GroupVO vo = new GroupVO();
        vo.setId(String.valueOf(group.getId()));
        vo.setGroupNo(group.getGroupNo());
        vo.setGroupName(group.getGroupName());
        vo.setGroupType(group.getGroupType());
        vo.setStatus(group.getStatus());
        vo.setRevision(group.getRevision());
        vo.setAssetCount(assetCount);
        return vo;
    }
}

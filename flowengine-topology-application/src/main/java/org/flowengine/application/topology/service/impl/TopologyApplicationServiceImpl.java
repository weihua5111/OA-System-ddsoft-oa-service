package org.flowengine.application.topology.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.SecureUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.topology.dto.*;
import org.flowengine.application.topology.service.TopologyApplicationService;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.domain.model.topology.aggregate.Topology;
import org.flowengine.domain.model.topology.aggregate.TopologyMember;
import org.flowengine.domain.model.topology.aggregate.TopologyShareInfo;
import org.flowengine.domain.repository.topology.TopologyMemberRepository;
import org.flowengine.domain.repository.topology.TopologyRepository;
import org.flowengine.domain.repository.topology.TopologyShareInfoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 拓扑图应用服务实现。
 * <p>
 * R4 整改（2026-09-04）：移除对 infrastructure 层的 3 个 Mapper、3 个 PO 与 1 个 Converter 的直接依赖，
 * 改用 domain 层的 3 个 Repository 端口。
 *
 * @author 陈伟华
 * @date 2026-04-17
 * @modified 2026-09-04 陈伟华 R4 反向依赖整改
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TopologyApplicationServiceImpl implements TopologyApplicationService {

    private final TopologyRepository topologyRepository;
    private final TopologyMemberRepository memberRepository;
    private final TopologyShareInfoRepository shareInfoRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveTopology(TopologySaveDTO dto, Long userId, String userName) {
        boolean isNew = (dto.getId() == null);
        if (isNew) {
            Topology topology = new Topology();
            topology.setTopologyName(dto.getTopologyName());
            topology.setTopologyUrl(dto.getTopologyUrl());
            topology.setType(dto.getType());
            topology.setDescription(dto.getDescription());
            topology.setCover(dto.getCover());
            topology.setStatus(dto.getStatus() != null ? dto.getStatus() : "0");
            topology.setUpdateCounts(0);
            topology.setLoveCounts(0);
            topology.setLookCounts(0);
            topology.setTenantId(1L);
            topology.setCreateBy(userName);
            topology.setCreateTime(LocalDateTime.now());
            topology.setUpdateBy(userName);
            topology.setUpdateTime(LocalDateTime.now());
            topologyRepository.insert(topology);
            log.info("新增拓扑图: id={}, name={}", topology.getId(), dto.getTopologyName());
            saveMembers(dto.getMemberList(), topology.getId(), userName);
            return topology.getId();
        }

        Topology existing = topologyRepository.selectById(dto.getId())
                .orElseThrow(() -> new IllegalArgumentException("拓扑图不存在: " + dto.getId()));
        existing.setUpdateCounts(Optional.ofNullable(existing.getUpdateCounts()).orElse(0) + 1);
        existing.setTopologyName(dto.getTopologyName());
        existing.setTopologyUrl(dto.getTopologyUrl());
        existing.setType(dto.getType());
        existing.setDescription(dto.getDescription());
        existing.setCover(dto.getCover());
        existing.setStatus(dto.getStatus());
        existing.setUpdateBy(userName);
        existing.setUpdateTime(LocalDateTime.now());
        topologyRepository.updateById(existing);
        log.info("更新拓扑图: id={}, name={}", dto.getId(), dto.getTopologyName());
        saveMembers(dto.getMemberList(), dto.getId(), userName);
        return dto.getId();
    }

    private void saveMembers(List<MemberDTO> memberList, Long topologyId, String userName) {
        if (memberList == null || memberList.isEmpty()) {
            return;
        }
        for (MemberDTO memberDTO : memberList) {
            TopologyMember member = new TopologyMember();
            member.setTopologyId(topologyId);
            member.setUserId(memberDTO.getUserId());
            member.setUserName(memberDTO.getUserName());
            member.setUserImage(memberDTO.getUserImage());
            member.setMemberType(memberDTO.getMemberType() != null ? memberDTO.getMemberType() : "0");
            member.setTenantId(1L);
            member.setCreateBy(userName);
            member.setCreateTime(LocalDateTime.now());
            if (memberDTO.getId() == null) {
                memberRepository.insert(member);
            } else {
                member.setId(memberDTO.getId());
                memberRepository.updateById(member);
            }
        }
    }

    @Override
    public TopologyVO getTopologyById(Long id) {
        return topologyRepository.selectById(id)
                .map(this::convertToVO)
                .orElse(null);
    }

    @Override
    public Map<String, Object> queryTopologyPage(TopologyQueryDTO query) {
        PageResult<Topology> page = topologyRepository.selectPage(
                query.getPageNo(), query.getPageSize(),
                query.getTopologyName(), query.getType(), query.getStatus());
        List<TopologyVO> records = page.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());
        Map<String, Object> result = new HashMap<>();
        result.put("records", records);
        result.put("total", page.getTotal());
        result.put("pageNo", page.getCurrent());
        result.put("pageSize", page.getSize());
        result.put("pages", page.getSize() == 0 ? 0 : (page.getTotal() + page.getSize() - 1) / page.getSize());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTopology(Long[] ids) {
        if (ids == null || ids.length == 0) {
            return false;
        }
        for (Long id : ids) {
            topologyRepository.deleteById(id);
            memberRepository.deleteByTopologyId(id);
            shareInfoRepository.deleteByTopologyId(id);
            log.info("删除拓扑图: id={}", id);
        }
        return true;
    }

    @Override
    public void incrementLookCount(Long id) {
        topologyRepository.incrementLookCount(id);
        log.debug("增加查看次数: topologyId={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addFavorite(Long topologyId, Long userId, String userName) {
        TopologyMember existing = memberRepository.selectByUserAndTopology(topologyId, userId).orElse(null);
        if (existing != null) {
            existing.setIsLove("1");
            memberRepository.updateById(existing);
        } else {
            TopologyMember member = new TopologyMember();
            member.setTopologyId(topologyId);
            member.setUserId(userId);
            member.setUserName(userName);
            member.setIsLove("1");
            member.setShareId("0");
            member.setMemberType("1");
            member.setTenantId(1L);
            member.setCreateBy(userName);
            member.setCreateTime(LocalDateTime.now());
            memberRepository.insert(member);
        }
        topologyRepository.incrementLoveCount(topologyId);
        log.info("添加收藏: topologyId={}, userId={}", topologyId, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeFavorite(Long topologyId, Long userId) {
        int deleted = memberRepository.deleteLove(topologyId, userId);
        if (deleted > 0) {
            topologyRepository.decrementLoveCount(topologyId);
            log.info("取消收藏: topologyId={}, userId={}", topologyId, userId);
            return true;
        }
        return false;
    }

    @Override
    public List<MemberDTO> getFavoriteUsers(Long topologyId) {
        List<TopologyMember> members = memberRepository.selectLoveMembersByTopologyId(topologyId);
        return members.stream().map(member -> {
            MemberDTO dto = new MemberDTO();
            dto.setId(member.getId());
            dto.setTopologyId(member.getTopologyId());
            dto.setUserId(member.getUserId());
            dto.setUserName(member.getUserName());
            dto.setUserImage(member.getUserImage());
            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    public ShareUrlVO generateShareUrl(Long topologyId, String baseUrl) {
        if (topologyRepository.selectById(topologyId).isEmpty()) {
            throw new IllegalArgumentException("拓扑图不存在: " + topologyId);
        }
        return ShareUrlVO.of(baseUrl, topologyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveShareInfo(ShareSaveDTO dto, Long userId, String userName) {
        boolean isNew = (dto.getId() == null);
        String shareCode = IdUtil.fastSimpleUUID();
        TopologyShareInfo shareInfo = new TopologyShareInfo();

        if (isNew) {
            shareInfo.setTopologyId(dto.getTopologyId());
            shareInfo.setShareType(dto.getShareType());
            shareInfo.setShareUserId(userId);
            shareInfo.setShareUserName(userName);
            shareInfo.setStatus("0");
            shareInfo.setShareCode(shareCode);
            shareInfo.setValidStartTime(dto.getValidStartTime());
            shareInfo.setValidEndTime(dto.getValidEndTime());
            shareInfo.setNeedPassword(dto.getNeedPassword() != null ? dto.getNeedPassword() : "0");
            if ("1".equals(dto.getNeedPassword()) && dto.getAccessPassword() != null) {
                shareInfo.setAccessPassword(SecureUtil.md5(dto.getAccessPassword()));
            }
            shareInfo.setSharePhones(dto.getSharePhones());
            shareInfo.setTenantId(1L);
            shareInfo.setCreateBy(userName);
            shareInfo.setCreateTime(LocalDateTime.now());
            shareInfo.setUpdateBy(userName);
            shareInfo.setUpdateTime(LocalDateTime.now());
            shareInfoRepository.insert(shareInfo);
            log.info("创建分享: id={}, topologyId={}", shareInfo.getId(), dto.getTopologyId());
        } else {
            shareInfo.setId(dto.getId());
            shareInfo.setShareType(dto.getShareType());
            shareInfo.setValidStartTime(dto.getValidStartTime());
            shareInfo.setValidEndTime(dto.getValidEndTime());
            shareInfo.setNeedPassword(dto.getNeedPassword());
            if ("1".equals(dto.getNeedPassword()) && dto.getAccessPassword() != null) {
                shareInfo.setAccessPassword(SecureUtil.md5(dto.getAccessPassword()));
            }
            shareInfo.setSharePhones(dto.getSharePhones());
            shareInfo.setUpdateBy(userName);
            shareInfo.setUpdateTime(LocalDateTime.now());
            shareInfoRepository.updateById(shareInfo);
        }
        return shareInfo.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelShare(Long shareId) {
        TopologyShareInfo share = shareInfoRepository.selectById(shareId).orElse(null);
        if (share == null) {
            return false;
        }
        share.setStatus("1");
        shareInfoRepository.updateById(share);
        log.info("取消分享: shareId={}", shareId);
        return true;
    }

    @Override
    public ShareInfoVO getShareInfoByCode(String shareCode) {
        return shareInfoRepository.selectByShareCode(shareCode)
                .map(this::convertShareInfoToVO)
                .orElse(null);
    }

    @Override
    public boolean checkShareAccess(String shareCode, String password, Long userId) {
        TopologyShareInfo share = shareInfoRepository.selectByShareCode(shareCode).orElse(null);
        if (share == null) {
            return false;
        }
        if (!"0".equals(share.getStatus())) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        if (share.getValidStartTime() != null && now.isBefore(share.getValidStartTime())) {
            return false;
        }
        if (share.getValidEndTime() != null && now.isAfter(share.getValidEndTime())) {
            return false;
        }
        if ("1".equals(share.getNeedPassword())) {
            if (password == null || !SecureUtil.md5(password).equals(share.getAccessPassword())) {
                return false;
            }
        }
        return true;
    }

    @Override
    public List<TopologyVO> findByCondition(String topologyName, String[] types, String[] statuses) {
        Collection<String> typeList = (types == null || types.length == 0) ? null : Arrays.asList(types);
        Collection<String> statusList = (statuses == null || statuses.length == 0) ? null : Arrays.asList(statuses);
        List<Topology> list = topologyRepository.findByCondition(topologyName, typeList, statusList);
        return list.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    private TopologyVO convertToVO(Topology topology) {
        TopologyVO vo = new TopologyVO();
        vo.setId(topology.getId());
        vo.setTopologyName(topology.getTopologyName());
        vo.setTopologyUrl(topology.getTopologyUrl());
        vo.setType(topology.getType());
        vo.setDescription(topology.getDescription());
        vo.setCover(topology.getCover());
        vo.setUpdateCounts(topology.getUpdateCounts());
        vo.setLoveCounts(topology.getLoveCounts());
        vo.setLookCounts(topology.getLookCounts());
        vo.setStatus(topology.getStatus());
        vo.setCreateBy(topology.getCreateBy());
        vo.setCreateTime(topology.getCreateTime());
        vo.setUpdateBy(topology.getUpdateBy());
        vo.setUpdateTime(topology.getUpdateTime());
        vo.setRemark(topology.getRemark());
        Long memberCount = memberRepository.countByTopologyId(topology.getId());
        vo.setMemberCount(memberCount.intValue());
        return vo;
    }

    private ShareInfoVO convertShareInfoToVO(TopologyShareInfo shareInfo) {
        ShareInfoVO vo = new ShareInfoVO();
        vo.setId(shareInfo.getId());
        vo.setTopologyId(shareInfo.getTopologyId());
        vo.setShareType(shareInfo.getShareType());
        vo.setShareUserId(shareInfo.getShareUserId());
        vo.setShareUserName(shareInfo.getShareUserName());
        vo.setStatus(shareInfo.getStatus());
        vo.setShareUrl(shareInfo.getShareUrl());
        vo.setShareCode(shareInfo.getShareCode());
        vo.setValidStartTime(shareInfo.getValidStartTime());
        vo.setValidEndTime(shareInfo.getValidEndTime());
        vo.setNeedPassword(shareInfo.getNeedPassword());
        vo.setCreateTime(shareInfo.getCreateTime());
        return vo;
    }
}

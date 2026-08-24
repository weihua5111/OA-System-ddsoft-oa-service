package org.flowengine.application.topology.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.SecureUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.topology.dto.*;
import org.flowengine.application.topology.service.TopologyApplicationService;
import org.flowengine.domain.model.topology.aggregate.Topology;
import org.flowengine.domain.model.topology.aggregate.TopologyMember;
import org.flowengine.domain.model.topology.aggregate.TopologyShareInfo;
import org.flowengine.infrastructure.topology.persistence.*;
import org.flowengine.infrastructure.topology.persistence.converter.TopologyConverter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 20260417-拓扑图应用服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TopologyApplicationServiceImpl implements TopologyApplicationService {

    private final TopologyMapper topologyMapper;
    private final TopologyMemberMapper memberMapper;
    private final TopologyShareInfoMapper shareInfoMapper;
    private final TopologyConverter topologyConverter;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveTopology(TopologySaveDTO dto, Long userId, String userName) {
        TopologyPO po = new TopologyPO();
        boolean isNew = (dto.getId() == null);

        if (isNew) {
            po.setTopologyName(dto.getTopologyName());
            po.setTopologyUrl(dto.getTopologyUrl());
            po.setType(dto.getType());
            po.setDescription(dto.getDescription());
            po.setCover(dto.getCover());
            po.setStatus(dto.getStatus() != null ? dto.getStatus() : "0");
            po.setUpdateCounts(0);
            po.setLoveCounts(0);
            po.setLookCounts(0);
            po.setTenantId(1L);
            po.setCreateBy(userName);
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateBy(userName);
            po.setUpdateTime(LocalDateTime.now());
            topologyMapper.insert(po);
            log.info("新增拓扑图: id={}, name={}", po.getId(), dto.getTopologyName());
        } else {
            po.setId(dto.getId());
            TopologyPO existing = topologyMapper.selectById(dto.getId());
            if (existing == null) {
                throw new IllegalArgumentException("拓扑图不存在: " + dto.getId());
            }
            po.setUpdateCounts(existing.getUpdateCounts() + 1);
            po.setTopologyName(dto.getTopologyName());
            po.setTopologyUrl(dto.getTopologyUrl());
            po.setType(dto.getType());
            po.setDescription(dto.getDescription());
            po.setCover(dto.getCover());
            po.setStatus(dto.getStatus());
            po.setUpdateBy(userName);
            po.setUpdateTime(LocalDateTime.now());
            topologyMapper.updateById(po);
            log.info("更新拓扑图: id={}, name={}", dto.getId(), dto.getTopologyName());
        }

        // 保存成员信息
        if (dto.getMemberList() != null && !dto.getMemberList().isEmpty()) {
            for (MemberDTO memberDTO : dto.getMemberList()) {
                TopologyMemberPO memberPO = new TopologyMemberPO();
                memberPO.setTopologyId(po.getId());
                memberPO.setUserId(memberDTO.getUserId());
                memberPO.setUserName(memberDTO.getUserName());
                memberPO.setUserImage(memberDTO.getUserImage());
                memberPO.setMemberType(memberDTO.getMemberType() != null ? memberDTO.getMemberType() : "0");
                memberPO.setTenantId(1L);
                memberPO.setCreateBy(userName);
                memberPO.setCreateTime(LocalDateTime.now());
                if (memberDTO.getId() == null) {
                    memberMapper.insert(memberPO);
                } else {
                    memberPO.setId(memberDTO.getId());
                    memberMapper.updateById(memberPO);
                }
            }
        }

        return po.getId();
    }

    @Override
    public TopologyVO getTopologyById(Long id) {
        TopologyPO po = topologyMapper.selectById(id);
        if (po == null) {
            return null;
        }
        return convertToVO(po);
    }

    @Override
    public Map<String, Object> queryTopologyPage(TopologyQueryDTO query) {
        Page<TopologyPO> page = new Page<>(query.getPageNo(), query.getPageSize());
        IPage<TopologyPO> pageResult = topologyMapper.selectTopologyPage(
                page, query.getTopologyName(), query.getType(), query.getStatus());

        List<TopologyVO> records = pageResult.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("records", records);
        result.put("total", pageResult.getTotal());
        result.put("pageNo", pageResult.getCurrent());
        result.put("pageSize", pageResult.getSize());
        result.put("pages", pageResult.getPages());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTopology(Long[] ids) {
        if (ids == null || ids.length == 0) {
            return false;
        }
        for (Long id : ids) {
            topologyMapper.deleteById(id);
            // 删除关联的成员
            memberMapper.delete(new LambdaQueryWrapper<TopologyMemberPO>()
                    .eq(TopologyMemberPO::getTopologyId, id));
            // 删除关联的分享信息
            shareInfoMapper.delete(new LambdaQueryWrapper<TopologyShareInfoPO>()
                    .eq(TopologyShareInfoPO::getTopologyId, id));
            log.info("删除拓扑图: id={}", id);
        }
        return true;
    }

    @Override
    public void incrementLookCount(Long id) {
        topologyMapper.incrementLookCount(id);
        log.debug("增加查看次数: topologyId={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addFavorite(Long topologyId, Long userId, String userName) {
        TopologyMemberPO existing = memberMapper.selectByUserAndTopology(topologyId, userId);
        if (existing != null) {
            existing.setIsLove("1");
            memberMapper.updateById(existing);
        } else {
            TopologyMemberPO member = new TopologyMemberPO();
            member.setTopologyId(topologyId);
            member.setUserId(userId);
            member.setUserName(userName);
            member.setIsLove("1");
            member.setShareId("0");
            member.setMemberType("1");
            member.setTenantId(1L);
            member.setCreateBy(userName);
            member.setCreateTime(LocalDateTime.now());
            memberMapper.insert(member);
        }
        topologyMapper.incrementLoveCount(topologyId);
        log.info("添加收藏: topologyId={}, userId={}", topologyId, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeFavorite(Long topologyId, Long userId) {
        int deleted = memberMapper.deleteLove(topologyId, userId);
        if (deleted > 0) {
            topologyMapper.decrementLoveCount(topologyId);
            log.info("取消收藏: topologyId={}, userId={}", topologyId, userId);
            return true;
        }
        return false;
    }

    @Override
    public List<MemberDTO> getFavoriteUsers(Long topologyId) {
        List<TopologyMemberPO> members = memberMapper.selectLoveMembersByTopologyId(topologyId);
        return members.stream().map(po -> {
            MemberDTO dto = new MemberDTO();
            dto.setId(po.getId());
            dto.setTopologyId(po.getTopologyId());
            dto.setUserId(po.getUserId());
            dto.setUserName(po.getUserName());
            dto.setUserImage(po.getUserImage());
            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    public ShareUrlVO generateShareUrl(Long topologyId, String baseUrl) {
        TopologyPO topology = topologyMapper.selectById(topologyId);
        if (topology == null) {
            throw new IllegalArgumentException("拓扑图不存在: " + topologyId);
        }
        return ShareUrlVO.of(baseUrl, topologyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveShareInfo(ShareSaveDTO dto, Long userId, String userName) {
        TopologyShareInfoPO po = new TopologyShareInfoPO();
        boolean isNew = (dto.getId() == null);

        String shareCode = IdUtil.fastSimpleUUID();

        if (isNew) {
            po.setTopologyId(dto.getTopologyId());
            po.setShareType(dto.getShareType());
            po.setShareUserId(userId);
            po.setShareUserName(userName);
            po.setStatus("0");
            po.setShareCode(shareCode);
            po.setValidStartTime(dto.getValidStartTime());
            po.setValidEndTime(dto.getValidEndTime());
            po.setNeedPassword(dto.getNeedPassword() != null ? dto.getNeedPassword() : "0");
            if ("1".equals(dto.getNeedPassword()) && dto.getAccessPassword() != null) {
                po.setAccessPassword(SecureUtil.md5(dto.getAccessPassword()));
            }
            po.setSharePhones(dto.getSharePhones());
            po.setTenantId(1L);
            po.setCreateBy(userName);
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateBy(userName);
            po.setUpdateTime(LocalDateTime.now());
            shareInfoMapper.insert(po);
            log.info("创建分享: id={}, topologyId={}", po.getId(), dto.getTopologyId());
        } else {
            po.setId(dto.getId());
            po.setShareType(dto.getShareType());
            po.setValidStartTime(dto.getValidStartTime());
            po.setValidEndTime(dto.getValidEndTime());
            po.setNeedPassword(dto.getNeedPassword());
            if ("1".equals(dto.getNeedPassword()) && dto.getAccessPassword() != null) {
                po.setAccessPassword(SecureUtil.md5(dto.getAccessPassword()));
            }
            po.setSharePhones(dto.getSharePhones());
            po.setUpdateBy(userName);
            po.setUpdateTime(LocalDateTime.now());
            shareInfoMapper.updateById(po);
        }

        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelShare(Long shareId) {
        TopologyShareInfoPO share = shareInfoMapper.selectById(shareId);
        if (share == null) {
            return false;
        }
        share.setStatus("1");
        shareInfoMapper.updateById(share);
        log.info("取消分享: shareId={}", shareId);
        return true;
    }

    @Override
    public ShareInfoVO getShareInfoByCode(String shareCode) {
        TopologyShareInfoPO po = shareInfoMapper.selectByShareCode(shareCode);
        if (po == null) {
            return null;
        }
        return convertShareInfoToVO(po);
    }

    @Override
    public boolean checkShareAccess(String shareCode, String password, Long userId) {
        TopologyShareInfoPO share = shareInfoMapper.selectByShareCode(shareCode);
        if (share == null) {
            return false;
        }

        // 检查分享状态
        if (!"0".equals(share.getStatus())) {
            return false;
        }

        // 检查有效期
        LocalDateTime now = LocalDateTime.now();
        if (share.getValidStartTime() != null && now.isBefore(share.getValidStartTime())) {
            return false;
        }
        if (share.getValidEndTime() != null && now.isAfter(share.getValidEndTime())) {
            return false;
        }

        // 检查密码
        if ("1".equals(share.getNeedPassword())) {
            if (password == null || !SecureUtil.md5(password).equals(share.getAccessPassword())) {
                return false;
            }
        }

        return true;
    }

    @Override
    public List<TopologyVO> findByCondition(String topologyName, String[] types, String[] statuses) {
        LambdaQueryWrapper<TopologyPO> wrapper = new LambdaQueryWrapper<>();
        if (topologyName != null && !topologyName.isEmpty()) {
            wrapper.like(TopologyPO::getTopologyName, topologyName);
        }
        if (types != null && types.length > 0) {
            wrapper.in(TopologyPO::getType, Arrays.asList(types));
        }
        if (statuses != null && statuses.length > 0) {
            wrapper.in(TopologyPO::getStatus, Arrays.asList(statuses));
        }
        wrapper.orderByDesc(TopologyPO::getCreateTime);

        List<TopologyPO> list = topologyMapper.selectList(wrapper);
        return list.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    private TopologyVO convertToVO(TopologyPO po) {
        TopologyVO vo = new TopologyVO();
        vo.setId(po.getId());
        vo.setTopologyName(po.getTopologyName());
        vo.setTopologyUrl(po.getTopologyUrl());
        vo.setType(po.getType());
        vo.setDescription(po.getDescription());
        vo.setCover(po.getCover());
        vo.setUpdateCounts(po.getUpdateCounts());
        vo.setLoveCounts(po.getLoveCounts());
        vo.setLookCounts(po.getLookCounts());
        vo.setStatus(po.getStatus());
        vo.setCreateBy(po.getCreateBy());
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateBy(po.getUpdateBy());
        vo.setUpdateTime(po.getUpdateTime());
        vo.setRemark(po.getRemark());

        // 查询成员数量
        Long memberCount = memberMapper.selectCount(
                new LambdaQueryWrapper<TopologyMemberPO>()
                        .eq(TopologyMemberPO::getTopologyId, po.getId())
                        .eq(TopologyMemberPO::getDelFlag, "0"));
        vo.setMemberCount(memberCount.intValue());

        return vo;
    }

    private ShareInfoVO convertShareInfoToVO(TopologyShareInfoPO po) {
        ShareInfoVO vo = new ShareInfoVO();
        vo.setId(po.getId());
        vo.setTopologyId(po.getTopologyId());
        vo.setShareType(po.getShareType());
        vo.setShareUserId(po.getShareUserId());
        vo.setShareUserName(po.getShareUserName());
        vo.setStatus(po.getStatus());
        vo.setShareUrl(po.getShareUrl());
        vo.setShareCode(po.getShareCode());
        vo.setValidStartTime(po.getValidStartTime());
        vo.setValidEndTime(po.getValidEndTime());
        vo.setNeedPassword(po.getNeedPassword());
        vo.setCreateTime(po.getCreateTime());
        return vo;
    }
}

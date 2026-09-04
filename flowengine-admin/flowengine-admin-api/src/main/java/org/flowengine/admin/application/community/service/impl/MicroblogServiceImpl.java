package org.flowengine.admin.application.community.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.community.dto.*;
import org.flowengine.admin.application.community.service.IMicroblogService;
import org.flowengine.admin.application.community.vo.MicroblogCommentVO;
import org.flowengine.admin.application.community.vo.MicroblogVO;
import org.flowengine.admin.domain.model.community.entity.*;
import org.flowengine.admin.domain.model.community.repository.*;
import org.flowengine.admin.infrastructure.community.mapper.MicroblogMapper;
import org.flowengine.admin.infrastructure.community.mapper.MicroblogCommentMapper;
import org.flowengine.admin.infrastructure.mapper.SysUserMapper;
import org.flowengine.admin.domain.entity.SysUserEntity;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 微博管理服务实现类
 *
 * @author 陈伟华
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MicroblogServiceImpl implements IMicroblogService {

    private final MicroblogRepository microblogRepository;
    private final MicroblogCommentRepository commentRepository;
    private final MicroblogLikeRepository likeRepository;
    private final MicroblogForwardRepository forwardRepository;
    private final MicroblogMapper microblogMapper;
    private final MicroblogCommentMapper commentMapper;
    private final SysUserMapper sysUserMapper;

    @Override
    public IPage<MicroblogVO> listPage(MicroblogQueryDTO dto, Long userId) {
        // TODO: 需要在Repository中添加分页查询方法
        // 暂时使用Mapper，后续重构
        Page<MicroblogVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        IPage<MicroblogVO> result = microblogMapper.selectMicroblogPage(page, dto);
        
        if (userId != null && result.getRecords() != null) {
            for (MicroblogVO vo : result.getRecords()) {
                vo.setIsLiked(checkIsLiked(vo.getId(), userId));
            }
        }
        return result;
    }

    @Override
    public MicroblogVO getDetail(Long id, Long userId) {
        var microblog = microblogRepository.findById(id)
            .orElseThrow(() -> new ServiceException("微博不存在"));
        
        MicroblogVO vo = convertToMicroblogVO(microblog);
        vo.setIsLiked(userId != null && checkIsLiked(id, userId));
        
        // 增加浏览次数
        microblog.setViewCount(microblog.getViewCount() + 1);
        microblog.setUpdateTime(LocalDateTime.now());
        microblogRepository.updateById(microblog);
        
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long publish(MicroblogCreateDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        MicroblogEntity microblog = new MicroblogEntity();
        microblog.setContent(dto.getContent());
        if (dto.getImages() != null && !dto.getImages().isEmpty()) {
            microblog.setImages(String.join(",", dto.getImages()));
        }
        microblog.setVideoUrl(dto.getVideoUrl());
        microblog.setLocation(dto.getLocation());
        microblog.setUserId(userId);
        microblog.setUserName(user.getUserName());
        microblog.setUserAvatar(user.getAvatar());
        microblog.setForwardId(dto.getForwardId());
        microblog.setOriginalContent(dto.getOriginalContent());
        microblog.setLikeCount(0);
        microblog.setCommentCount(0);
        microblog.setForwardCount(0);
        microblog.setViewCount(0);
        microblog.setStatus(MicroblogEntity.STATUS_PUBLISHED);
        microblog.setTopFlag(MicroblogEntity.TOP_FLAG_NO);
        microblog.setIsPublic(MicroblogEntity.IS_PUBLIC_YES);
        microblog.setAuditStatus(MicroblogEntity.AUDIT_STATUS_PASS);
        microblog.setCreateTime(LocalDateTime.now());
        microblog.setUpdateTime(LocalDateTime.now());
        microblog.setDelFlag("0");
        microblog.setTenantCode("default");
        
        microblogRepository.save(microblog);

        // 如果是转发微博,则更新原微博的转发数
        if (dto.getForwardId() != null) {
            var original = microblogRepository.findById(dto.getForwardId())
                .orElse(null);
            if (original != null) {
                original.setForwardCount(original.getForwardCount() + 1);
                original.setUpdateTime(LocalDateTime.now());
                microblogRepository.updateById(original);
            }
        }

        return microblog.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(Long id, MicroblogUpdateDTO dto) {
        var microblog = microblogRepository.findById(id)
            .orElseThrow(() -> new ServiceException("微博不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        if (!microblog.getUserId().equals(userId)) {
            throw new ServiceException("无权限修改他人微博");
        }

        microblog.setContent(dto.getContent());
        if (dto.getImages() != null) {
            microblog.setImages(String.join(",", dto.getImages()));
        }
        microblog.setVideoUrl(dto.getVideoUrl());
        microblog.setLocation(dto.getLocation());
        microblog.setUpdateTime(LocalDateTime.now());

        return microblogRepository.updateById(microblog);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        var microblog = microblogRepository.findById(id)
            .orElseThrow(() -> new ServiceException("微博不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        if (!microblog.getUserId().equals(userId)) {
            throw new ServiceException("无权限删除他人微博");
        }

        // 软删除
        microblog.setStatus(MicroblogEntity.STATUS_DELETED);
        microblog.setUpdateTime(LocalDateTime.now());
        return microblogRepository.updateById(microblog);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long comment(Long microblogId, CommentCreateDTO dto) {
        var microblog = microblogRepository.findById(microblogId)
            .orElseThrow(() -> new ServiceException("微博不存在"));
        if (microblog == null) {
            throw new ServiceException("微博不存在");
        }

        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        MicroblogCommentEntity comment = new MicroblogCommentEntity();
        comment.setMicroblogId(microblogId);
        comment.setContent(dto.getContent());
        comment.setUserId(userId);
        comment.setUserName(user.getUserName());
        comment.setUserAvatar(user.getAvatar());
        comment.setReplyId(dto.getReplyId());
        comment.setReplyUserName(dto.getReplyUserName());
        comment.setCreateTime(LocalDateTime.now());
        comment.setDelFlag("0");
        comment.setTenantCode("default");
        
        commentRepository.save(comment);

        // 更新微博的评论数
        microblog.setCommentCount(microblog.getCommentCount() + 1);
        microblog.setUpdateTime(LocalDateTime.now());
        microblogRepository.updateById(microblog);

        return comment.getId();
    }

    @Override
    public IPage<MicroblogCommentVO> getCommentList(Long microblogId, int pageNo, int pageSize) {
        // TODO: 需要在Repository中添加分页查询方法
        // 暂时使用Mapper，后续重构
        Page<MicroblogCommentVO> page = new Page<>(pageNo, pageSize);
        return commentMapper.selectCommentPage(page, microblogId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean like(Long microblogId) {
        var microblog = microblogRepository.findById(microblogId)
            .orElseThrow(() -> new ServiceException("微博不存在"));
        if (microblog == null) {
            throw new ServiceException("微博不存在");
        }

        Long userId = StpUtil.getLoginIdAsLong();
        
        // 检查是否已经点赞
        var existingLike = likeRepository.findByMicroblogIdAndUserId(microblogId, userId);
        if (existingLike.isPresent()) {
            throw new ServiceException("已经点过赞了");
        }

        // 创建点赞记录
        SysUserEntity user = sysUserMapper.selectById(userId);
        MicroblogLikeEntity like = new MicroblogLikeEntity();
        like.setMicroblogId(microblogId);
        like.setUserId(userId);
        like.setUserName(user != null ? user.getUserName() : "");
        like.setCreateTime(LocalDateTime.now());
        like.setDelFlag("0");
        like.setTenantCode("default");
        likeRepository.save(like);

        // 更新微博的点赞数
        microblog.setLikeCount(microblog.getLikeCount() + 1);
        microblog.setUpdateTime(LocalDateTime.now());
        microblogRepository.updateById(microblog);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unlike(Long microblogId) {
        var microblog = microblogRepository.findById(microblogId)
            .orElseThrow(() -> new ServiceException("微博不存在"));
        if (microblog == null) {
            throw new ServiceException("微博不存在");
        }

        Long userId = StpUtil.getLoginIdAsLong();
        
        // 检查是否已经点赞
        var existingLike = likeRepository.findByMicroblogIdAndUserId(microblogId, userId);
        if (existingLike.isEmpty()) {
            throw new ServiceException("尚未点赞");
        }

        // 删除点赞记录
        likeRepository.deleteByMicroblogIdAndUserId(microblogId, userId);

        // 更新微博的点赞数
        microblog.setLikeCount(Math.max(0, microblog.getLikeCount() - 1));
        microblog.setUpdateTime(LocalDateTime.now());
        microblogRepository.updateById(microblog);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long forward(Long microblogId, ForwardCreateDTO dto) {
        var original = microblogRepository.findById(microblogId)
            .orElseThrow(() -> new ServiceException("原微博不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        // 创建转发微博
        MicroblogEntity forward = new MicroblogEntity();
        forward.setContent(dto.getReason() != null ? dto.getReason() : "");
        forward.setUserId(userId);
        forward.setUserName(user.getUserName());
        forward.setUserAvatar(user.getAvatar());
        forward.setForwardId(microblogId);
        forward.setOriginalContent(original.getContent());
        forward.setLikeCount(0);
        forward.setCommentCount(0);
        forward.setForwardCount(0);
        forward.setViewCount(0);
        forward.setStatus(MicroblogEntity.STATUS_PUBLISHED);
        forward.setTopFlag(MicroblogEntity.TOP_FLAG_NO);
        forward.setIsPublic(MicroblogEntity.IS_PUBLIC_YES);
        forward.setAuditStatus(MicroblogEntity.AUDIT_STATUS_PASS);
        forward.setCreateTime(LocalDateTime.now());
        forward.setUpdateTime(LocalDateTime.now());
        forward.setDelFlag("0");
        forward.setTenantCode("default");
        
        microblogRepository.save(forward);

        // 创建转发记录
        MicroblogForwardEntity forwardRecord = new MicroblogForwardEntity();
        forwardRecord.setOriginalId(microblogId);
        forwardRecord.setForwardId(forward.getId());
        forwardRecord.setUserId(userId);
        forwardRecord.setUserName(user.getUserName());
        forwardRecord.setReason(dto.getReason());
        forwardRecord.setCreateTime(LocalDateTime.now());
        forwardRecord.setDelFlag("0");
        forwardRecord.setTenantCode("default");
        forwardRepository.save(forwardRecord);

        // 更新原微博的转发数
        original.setForwardCount(original.getForwardCount() + 1);
        original.setUpdateTime(LocalDateTime.now());
        microblogRepository.updateById(original);

        return forward.getId();
    }

    @Override
    public IPage<MicroblogVO> getMyMicroblogs(MicroblogQueryDTO dto) {
        // TODO: 需要在Repository中添加分页查询方法
        // 暂时使用Mapper，后续重构
        Long userId = StpUtil.getLoginIdAsLong();
        Page<MicroblogVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        IPage<MicroblogVO> result = microblogMapper.selectMyMicroblogPage(page, userId, dto);
        
        if (result.getRecords() != null) {
            for (MicroblogVO vo : result.getRecords()) {
                vo.setIsLiked(checkIsLiked(vo.getId(), userId));
            }
        }
        return result;
    }

    @Override
    public IPage<MicroblogVO> getFollowMicroblogs(MicroblogQueryDTO dto) {
        // TODO: 需要在Repository中添加分页查询方法
        // 暂时使用Mapper，后续重构
        Long userId = StpUtil.getLoginIdAsLong();
        Page<MicroblogVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        IPage<MicroblogVO> result = microblogMapper.selectFollowMicroblogPage(page, userId, dto);
        
        if (result.getRecords() != null) {
            for (MicroblogVO vo : result.getRecords()) {
                vo.setIsLiked(checkIsLiked(vo.getId(), userId));
            }
        }
        return result;
    }

    private MicroblogVO convertToMicroblogVO(MicroblogEntity microblog) {
        MicroblogVO vo = new MicroblogVO();
        vo.setId(microblog.getId());
        vo.setContent(microblog.getContent());
        if (microblog.getImages() != null && !microblog.getImages().isEmpty()) {
            vo.setImageList(Arrays.asList(microblog.getImages().split(",")));
        }
        vo.setVideoUrl(microblog.getVideoUrl());
        vo.setLocation(microblog.getLocation());
        vo.setUserId(microblog.getUserId());
        vo.setUserName(microblog.getUserName());
        vo.setUserAvatar(microblog.getUserAvatar());
        vo.setForwardId(microblog.getForwardId());
        vo.setOriginalContent(microblog.getOriginalContent());
        vo.setLikeCount(microblog.getLikeCount());
        vo.setCommentCount(microblog.getCommentCount());
        vo.setForwardCount(microblog.getForwardCount());
        vo.setViewCount(microblog.getViewCount());
        vo.setStatus(microblog.getStatus());
        vo.setTopFlag(microblog.getTopFlag());
        vo.setIsPublic(microblog.getIsPublic());
        vo.setAuditStatus(microblog.getAuditStatus());
        vo.setCreateTime(microblog.getCreateTime());
        vo.setUpdateTime(microblog.getUpdateTime());
        return vo;
    }

    private boolean checkIsLiked(Long microblogId, Long userId) {
        return likeRepository.existsByMicroblogIdAndUserId(microblogId, userId);
    }
}

package org.flowengine.admin.application.community.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.community.dto.*;
import org.flowengine.admin.application.community.service.ICollectedWorksService;
import org.flowengine.admin.application.community.vo.CollectedWorksItemVO;
import org.flowengine.admin.application.community.vo.CollectedWorksVO;
import org.flowengine.admin.domain.model.community.entity.*;
import org.flowengine.admin.domain.model.community.repository.*;
import org.flowengine.admin.infrastructure.community.mapper.CollectedWorksMapper;
import org.flowengine.admin.infrastructure.community.mapper.CollectedWorksItemMapper;
import org.flowengine.admin.infrastructure.mapper.SysUserMapper;
import org.flowengine.admin.domain.entity.SysUserEntity;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * 作品集管理服务实现类
 *
 * @author 陈伟华
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CollectedWorksServiceImpl implements ICollectedWorksService {

    private final CollectedWorksRepository collectedWorksRepository;
    private final CollectedWorksItemRepository itemRepository;
    private final CollectedWorksLikeRepository likeRepository;
    private final CollectedWorksCollectRepository collectRepository;
    private final CollectedWorksMapper collectedWorksMapper;
    private final CollectedWorksItemMapper itemMapper;
    private final org.flowengine.admin.infrastructure.mapper.SysUserMapper sysUserMapper;

    @Override
    public IPage<CollectedWorksVO> listPage(CollectedWorksQueryDTO dto, Long userId) {
        // TODO: 需要在Repository中添加分页查询方法
        // 暂时使用Mapper，后续重构
        Page<CollectedWorksVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        IPage<CollectedWorksVO> result = collectedWorksMapper.selectCollectedWorksPage(page, dto);
        
        if (userId != null && result.getRecords() != null) {
            for (CollectedWorksVO vo : result.getRecords()) {
                vo.setIsLiked(checkIsLiked(vo.getId(), userId));
                vo.setIsCollected(checkIsCollected(vo.getId(), userId));
            }
        }
        return result;
    }

    @Override
    public CollectedWorksVO getDetail(Long id, Long userId) {
        var works = collectedWorksRepository.findById(id)
            .orElseThrow(() -> new ServiceException("作品集不存在"));
        
        CollectedWorksVO vo = convertToCollectedWorksVO(works);
        vo.setIsLiked(userId != null && checkIsLiked(id, userId));
        vo.setIsCollected(userId != null && checkIsCollected(id, userId));
        
        // 增加浏览次数
        works.setViewCount(works.getViewCount() + 1);
        works.setUpdateTime(LocalDateTime.now());
        collectedWorksRepository.updateById(works);
        
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(CollectedWorksCreateDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        CollectedWorksEntity works = new CollectedWorksEntity();
        works.setTitle(dto.getTitle());
        works.setCoverImage(dto.getCoverImage());
        works.setDescription(dto.getDescription());
        works.setCategory(dto.getCategory());
        if (dto.getTags() != null && !dto.getTags().isEmpty()) {
            works.setTags(String.join(",", dto.getTags()));
        }
        works.setUserId(userId);
        works.setUserName(user.getUserName());
        works.setUserAvatar(user.getAvatar());
        works.setItemCount(0);
        works.setViewCount(0);
        works.setCollectCount(0);
        works.setLikeCount(0);
        works.setScoreAvg(BigDecimal.ZERO);
        works.setScoreCount(0);
        works.setWordCount(0);
        works.setStatus(CollectedWorksEntity.STATUS_DRAFT);
        works.setIsPublic(dto.getIsPublic() != null ? dto.getIsPublic() : CollectedWorksEntity.IS_PUBLIC_YES);
        works.setIsRecommend(CollectedWorksEntity.IS_RECOMMEND_NO);
        works.setTopFlag(CollectedWorksEntity.TOP_FLAG_NO);
        works.setAuditStatus(CollectedWorksEntity.AUDIT_STATUS_PASS);
        works.setCreateTime(LocalDateTime.now());
        works.setUpdateTime(LocalDateTime.now());
        works.setDelFlag("0");
        works.setTenantCode("default");
        
        collectedWorksRepository.save(works);
        return works.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(Long id, CollectedWorksUpdateDTO dto) {
        var works = collectedWorksRepository.findById(id)
            .orElseThrow(() -> new ServiceException("作品集不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        if (!works.getUserId().equals(userId)) {
            throw new ServiceException("无权限修改他人作品集");
        }

        works.setTitle(dto.getTitle());
        works.setCoverImage(dto.getCoverImage());
        works.setDescription(dto.getDescription());
        works.setCategory(dto.getCategory());
        if (dto.getTags() != null) {
            works.setTags(String.join(",", dto.getTags()));
        }
        if (dto.getIsPublic() != null) {
            works.setIsPublic(dto.getIsPublic());
        }
        works.setUpdateTime(LocalDateTime.now());

        return collectedWorksRepository.updateById(works);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        var works = collectedWorksRepository.findById(id)
            .orElseThrow(() -> new ServiceException("作品集不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        if (!works.getUserId().equals(userId)) {
            throw new ServiceException("无权限删除他人作品集");
        }

        return collectedWorksRepository.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addItem(CollectedWorksItemCreateDTO dto) {
        var works = collectedWorksRepository.findById(dto.getWorksId())
            .orElseThrow(() -> new ServiceException("作品集不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        if (!works.getUserId().equals(userId)) {
            throw new ServiceException("无权限向他人作品集添加内容");
        }

        CollectedWorksItemEntity item = new CollectedWorksItemEntity();
        item.setWorksId(dto.getWorksId());
        item.setTitle(dto.getTitle());
        item.setContent(dto.getContent());
        item.setCoverImage(dto.getCoverImage());
        item.setDescription(dto.getDescription());
        item.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : works.getItemCount() + 1);
        item.setWordCount(dto.getContent() != null ? dto.getContent().length() : 0);
        item.setViewCount(0);
        item.setLikeCount(0);
        item.setCommentCount(0);
        item.setStatus(CollectedWorksItemEntity.STATUS_DRAFT);
        item.setIsFree(dto.getIsFree() != null ? dto.getIsFree() : CollectedWorksItemEntity.IS_FREE_YES);
        item.setCreateTime(LocalDateTime.now());
        item.setUpdateTime(LocalDateTime.now());
        item.setDelFlag("0");
        item.setTenantCode("default");
        
        itemRepository.save(item);

        // 更新作品集的统计信息
        works.setItemCount(works.getItemCount() + 1);
        works.setWordCount(works.getWordCount() + item.getWordCount());
        works.setUpdateTime(LocalDateTime.now());
        collectedWorksRepository.updateById(works);

        return item.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteItem(Long worksId, Long itemId) {
        var works = collectedWorksRepository.findById(worksId)
            .orElseThrow(() -> new ServiceException("作品集不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        if (!works.getUserId().equals(userId)) {
            throw new ServiceException("无权限删除他人作品集内容");
        }

        var item = itemRepository.findById(itemId)
            .orElseThrow(() -> new ServiceException("作品集项不存在"));

        // 更新作品集的统计信息
        works.setItemCount(Math.max(0, works.getItemCount() - 1));
        works.setWordCount(Math.max(0, works.getWordCount() - (item.getWordCount() != null ? item.getWordCount() : 0)));
        works.setUpdateTime(LocalDateTime.now());
        collectedWorksRepository.updateById(works);

        return itemRepository.deleteById(itemId);
    }

    @Override
    public IPage<CollectedWorksItemVO> getItemList(Long worksId, int pageNo, int pageSize) {
        // TODO: 需要在Repository中添加分页查询方法
        // 暂时使用Mapper，后续重构
        Page<CollectedWorksItemVO> page = new Page<>(pageNo, pageSize);
        return itemMapper.selectItemPage(page, worksId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean publish(Long id) {
        var works = collectedWorksRepository.findById(id)
            .orElseThrow(() -> new ServiceException("作品集不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        if (!works.getUserId().equals(userId)) {
            throw new ServiceException("无权限发布他人作品集");
        }

        if (works.getItemCount() == 0) {
            throw new ServiceException("作品集内容为空，无法发布");
        }

        works.setStatus(CollectedWorksEntity.STATUS_PUBLISHED);
        works.setUpdateTime(LocalDateTime.now());
        return collectedWorksRepository.updateById(works);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unpublish(Long id) {
        var works = collectedWorksRepository.findById(id)
            .orElseThrow(() -> new ServiceException("作品集不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        if (!works.getUserId().equals(userId)) {
            throw new ServiceException("无权限取消发布他人作品集");
        }

        works.setStatus(CollectedWorksEntity.STATUS_DRAFT);
        works.setUpdateTime(LocalDateTime.now());
        return collectedWorksRepository.updateById(works);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean like(Long worksId) {
        var works = collectedWorksRepository.findById(worksId)
            .orElseThrow(() -> new ServiceException("作品集不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        
        // 检查是否已经点赞
        var existingLike = likeRepository.findByWorksIdAndUserId(worksId, userId);
        if (existingLike.isPresent()) {
            throw new ServiceException("已经点过赞了");
        }

        // 创建点赞记录
        SysUserEntity user = sysUserMapper.selectById(userId);
        CollectedWorksLikeEntity like = new CollectedWorksLikeEntity();
        like.setWorksId(worksId);
        like.setUserId(userId);
        like.setUserName(user != null ? user.getUserName() : "");
        like.setScore(BigDecimal.valueOf(5));
        like.setCreateTime(LocalDateTime.now());
        like.setDelFlag("0");
        like.setTenantCode("default");
        likeRepository.save(like);

        // 更新作品集的点赞统计
        works.setLikeCount(works.getLikeCount() + 1);
        works.setScoreCount(works.getScoreCount() + 1);
        works.setScoreAvg(BigDecimal.valueOf(
            (works.getScoreAvg().doubleValue() * works.getScoreCount() + 5) / works.getScoreCount()
        ));
        works.setUpdateTime(LocalDateTime.now());
        collectedWorksRepository.updateById(works);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unlike(Long worksId) {
        var works = collectedWorksRepository.findById(worksId)
            .orElseThrow(() -> new ServiceException("作品集不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        
        // 检查是否已经点赞
        var existingLike = likeRepository.findByWorksIdAndUserId(worksId, userId);
        if (existingLike.isEmpty()) {
            throw new ServiceException("尚未点赞");
        }

        // 删除点赞记录
        likeRepository.deleteByWorksIdAndUserId(worksId, userId);

        // 更新作品集的点赞统计
        works.setLikeCount(Math.max(0, works.getLikeCount() - 1));
        works.setScoreCount(Math.max(0, works.getScoreCount() - 1));
        if (works.getScoreCount() > 0) {
            works.setScoreAvg(BigDecimal.valueOf(
                (works.getScoreAvg().doubleValue() * (works.getScoreCount() + 1) - 5) / works.getScoreCount()
            ));
        } else {
            works.setScoreAvg(BigDecimal.ZERO);
        }
        works.setUpdateTime(LocalDateTime.now());
        collectedWorksRepository.updateById(works);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean collect(Long worksId) {
        var works = collectedWorksRepository.findById(worksId)
            .orElseThrow(() -> new ServiceException("作品集不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        
        // 检查是否已经收藏
        var existingCollect = collectRepository.findByWorksIdAndUserId(worksId, userId);
        if (existingCollect.isPresent()) {
            throw new ServiceException("已经收藏过了");
        }

        // 创建收藏记录
        SysUserEntity user = sysUserMapper.selectById(userId);
        CollectedWorksCollectEntity collect = new CollectedWorksCollectEntity();
        collect.setWorksId(worksId);
        collect.setUserId(userId);
        collect.setUserName(user != null ? user.getUserName() : "");
        collect.setCreateTime(LocalDateTime.now());
        collect.setDelFlag("0");
        collect.setTenantCode("default");
        collectRepository.save(collect);

        // 更新作品集的收藏统计
        works.setCollectCount(works.getCollectCount() + 1);
        works.setUpdateTime(LocalDateTime.now());
        collectedWorksRepository.updateById(works);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean uncollect(Long worksId) {
        var works = collectedWorksRepository.findById(worksId)
            .orElseThrow(() -> new ServiceException("作品集不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        
        // 检查是否已经收藏
        var existingCollect = collectRepository.findByWorksIdAndUserId(worksId, userId);
        if (existingCollect.isEmpty()) {
            throw new ServiceException("尚未收藏");
        }

        // 删除收藏记录
        collectRepository.deleteByWorksIdAndUserId(worksId, userId);

        // 更新作品集的收藏统计
        works.setCollectCount(Math.max(0, works.getCollectCount() - 1));
        works.setUpdateTime(LocalDateTime.now());
        collectedWorksRepository.updateById(works);

        return true;
    }

    @Override
    public IPage<CollectedWorksVO> getMyWorks(CollectedWorksQueryDTO dto) {
        // TODO: 需要在Repository中添加分页查询方法
        // 暂时使用Mapper，后续重构
        Long userId = StpUtil.getLoginIdAsLong();
        Page<CollectedWorksVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        IPage<CollectedWorksVO> result = collectedWorksMapper.selectMyCollectedWorksPage(page, userId, dto);
        
        if (result.getRecords() != null) {
            for (CollectedWorksVO vo : result.getRecords()) {
                vo.setIsLiked(checkIsLiked(vo.getId(), userId));
                vo.setIsCollected(checkIsCollected(vo.getId(), userId));
            }
        }
        return result;
    }

    private CollectedWorksVO convertToCollectedWorksVO(CollectedWorksEntity works) {
        CollectedWorksVO vo = new CollectedWorksVO();
        vo.setId(works.getId());
        vo.setTitle(works.getTitle());
        vo.setCoverImage(works.getCoverImage());
        vo.setDescription(works.getDescription());
        vo.setCategory(works.getCategory());
        if (works.getTags() != null && !works.getTags().isEmpty()) {
            vo.setTagList(Arrays.asList(works.getTags().split(",")));
        }
        vo.setUserId(works.getUserId());
        vo.setUserName(works.getUserName());
        vo.setUserAvatar(works.getUserAvatar());
        vo.setItemCount(works.getItemCount());
        vo.setViewCount(works.getViewCount());
        vo.setCollectCount(works.getCollectCount());
        vo.setLikeCount(works.getLikeCount());
        vo.setScoreAvg(works.getScoreAvg());
        vo.setScoreCount(works.getScoreCount());
        vo.setWordCount(works.getWordCount());
        vo.setStatus(works.getStatus());
        vo.setIsPublic(works.getIsPublic());
        vo.setIsRecommend(works.getIsRecommend());
        vo.setTopFlag(works.getTopFlag());
        vo.setAuditStatus(works.getAuditStatus());
        vo.setCreateTime(works.getCreateTime());
        vo.setUpdateTime(works.getUpdateTime());
        return vo;
    }

    private boolean checkIsLiked(Long worksId, Long userId) {
        return likeRepository.existsByWorksIdAndUserId(worksId, userId);
    }

    private boolean checkIsCollected(Long worksId, Long userId) {
        return collectRepository.existsByWorksIdAndUserId(worksId, userId);
    }
}

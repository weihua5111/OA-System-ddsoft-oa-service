package org.flowengine.admin.application.business.special.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.special.dto.SpecialBannerSaveDTO;
import org.flowengine.admin.application.business.special.service.SpecialBannerService;
import org.flowengine.admin.domain.model.business.special.entity.SpecialBannerPO;
import org.flowengine.admin.infrastructure.business.special.mapper.SpecialBannerMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 专题轮播图 Service 实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SpecialBannerServiceImpl implements SpecialBannerService {

    private final SpecialBannerMapper bannerMapper;

    private static final String DEL_FLAG_NORMAL = "0";
    private static final String DEL_FLAG_DELETED = "1";

    @Override
    public List<SpecialBannerPO> listIndexBanners() {
        return bannerMapper.selectActiveBanners(SpecialBannerPO.POSITION_INDEX, LocalDateTime.now());
    }

    @Override
    public List<SpecialBannerPO> listByPosition(String position) {
        return bannerMapper.selectActiveBanners(position, LocalDateTime.now());
    }

    @Override
    public List<SpecialBannerPO> listAll(String position) {
        return bannerMapper.selectAllByPosition(position);
    }

    @Override
    public SpecialBannerPO getById(String id) {
        LambdaQueryWrapper<SpecialBannerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SpecialBannerPO::getId, id)
                .eq(SpecialBannerPO::getDelFlag, DEL_FLAG_NORMAL);
        return bannerMapper.selectOne(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(SpecialBannerSaveDTO dto) {
        String nowUser = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        if (dto.getId() == null || dto.getId().isBlank()) {
            // 新增
            SpecialBannerPO entity = new SpecialBannerPO();
            entity.setId(IdWorker.getIdStr());
            entity.setTitle(dto.getTitle());
            entity.setImageUrl(dto.getImageUrl());
            entity.setLinkUrl(dto.getLinkUrl());
            entity.setSpecialId(dto.getSpecialId());
            entity.setSpecialType(dto.getSpecialType());
            entity.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
            entity.setPosition(dto.getPosition() != null ? dto.getPosition() : SpecialBannerPO.POSITION_INDEX);
            entity.setStatus(dto.getStatus() != null ? dto.getStatus() : SpecialBannerPO.STATUS_ENABLED);
            entity.setLinkType(dto.getLinkType() != null ? dto.getLinkType() : SpecialBannerPO.LINK_TYPE_SPECIAL);
            entity.setTarget(dto.getTarget() != null ? dto.getTarget() : SpecialBannerPO.TARGET_BLANK);
            entity.setStartTime(dto.getStartTime());
            entity.setEndTime(dto.getEndTime());
            entity.setRemark(dto.getRemark());
            entity.setDelFlag(DEL_FLAG_NORMAL);
            entity.setCreateBy(nowUser);
            entity.setCreateTime(nowTime);
            entity.setUpdateBy(nowUser);
            entity.setUpdateTime(nowTime);

            int rows = bannerMapper.insert(entity);
            log.info("新增轮播图成功, id={}, title={}", entity.getId(), entity.getTitle());
            return rows > 0;
        } else {
            // 更新
            SpecialBannerPO entity = getById(dto.getId());
            if (entity == null) {
                log.warn("轮播图不存在, id={}", dto.getId());
                return false;
            }

            entity.setTitle(dto.getTitle());
            entity.setImageUrl(dto.getImageUrl());
            entity.setLinkUrl(dto.getLinkUrl());
            entity.setSpecialId(dto.getSpecialId());
            entity.setSpecialType(dto.getSpecialType());
            if (dto.getSortOrder() != null) {
                entity.setSortOrder(dto.getSortOrder());
            }
            if (dto.getPosition() != null) {
                entity.setPosition(dto.getPosition());
            }
            if (dto.getStatus() != null) {
                entity.setStatus(dto.getStatus());
            }
            if (dto.getLinkType() != null) {
                entity.setLinkType(dto.getLinkType());
            }
            if (dto.getTarget() != null) {
                entity.setTarget(dto.getTarget());
            }
            entity.setStartTime(dto.getStartTime());
            entity.setEndTime(dto.getEndTime());
            entity.setRemark(dto.getRemark());
            entity.setUpdateBy(nowUser);
            entity.setUpdateTime(nowTime);

            int rows = bannerMapper.updateById(entity);
            log.info("更新轮播图成功, id={}, title={}", entity.getId(), entity.getTitle());
            return rows > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        String nowUser = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        SpecialBannerPO entity = getById(id);
        if (entity == null) {
            log.warn("轮播图不存在, id={}", id);
            return false;
        }

        entity.setDelFlag(DEL_FLAG_DELETED);
        entity.setUpdateBy(nowUser);
        entity.setUpdateTime(nowTime);

        int rows = bannerMapper.updateById(entity);
        log.info("删除轮播图, id={}, rows={}", id, rows);
        return rows > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteBatch(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return true;
        }

        for (String id : ids) {
            delete(id);
        }

        log.info("批量删除轮播图, count={}", ids.size());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateStatus(String id, String status) {
        String nowUser = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        SpecialBannerPO entity = getById(id);
        if (entity == null) {
            log.warn("轮播图不存在, id={}", id);
            return false;
        }

        entity.setStatus(status);
        entity.setUpdateBy(nowUser);
        entity.setUpdateTime(nowTime);

        int rows = bannerMapper.updateById(entity);
        log.info("更新轮播图状态, id={}, status={}, rows={}", id, status, rows);
        return rows > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSortOrder(String id, Integer sortOrder) {
        return updateStatus(id, null);
    }

    private String getNowUser() {
        try {
            if (StpUtil.isLogin()) {
                return StpUtil.getLoginIdAsString();
            }
        } catch (Exception e) {
            log.debug("获取当前用户失败", e);
        }
        return "system";
    }
}

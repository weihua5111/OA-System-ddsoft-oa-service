package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.EcBookmarkBo;
import org.flowengine.app.web.domain.entity.EcBookmark;
import org.flowengine.app.web.domain.vo.EcBookmarkVo;
import org.flowengine.app.web.mapper.EcBookmarkMapper;
import org.flowengine.app.web.service.IEcBookmarkService;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 书签服务实现
 * <p>所有查询强制带 userId 条件，杜绝越权。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EcBookmarkServiceImpl extends ServiceImpl<EcBookmarkMapper, EcBookmark>
        implements IEcBookmarkService {

    @Override
    public List<EcBookmarkVo> listByCurrentUser() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<EcBookmark> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EcBookmark::getUserId, userId)
               .orderByAsc(EcBookmark::getSortNo)
               .orderByAsc(EcBookmark::getId);
        List<EcBookmark> list = baseMapper.selectList(wrapper);
        return convertToVoList(list);
    }

    @Override
    public boolean add(EcBookmarkBo bo) {
        Long userId = LoginHelper.getUserId();
        // 同一用户同一 URL 只允许一条，重复时明确失败而非静默覆盖
        Long exists = baseMapper.selectCount(new LambdaQueryWrapper<EcBookmark>()
                .eq(EcBookmark::getUserId, userId)
                .eq(EcBookmark::getUrl, bo.getUrl()));
        if (exists != null && exists > 0) {
            return false;
        }
        EcBookmark entity = new EcBookmark();
        entity.setUserId(userId);
        entity.setUrl(bo.getUrl());
        // 标题为空时回退为 URL，保证前端有可显示内容
        entity.setTitle(StringUtils.isBlank(bo.getTitle()) ? bo.getUrl() : bo.getTitle());
        entity.setSortNo(bo.getSortNo() == null ? 0 : bo.getSortNo());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        return baseMapper.insert(entity) > 0;
    }

    @Override
    public boolean update(EcBookmarkBo bo) {
        if (bo.getId() == null) {
            return false;
        }
        Long userId = LoginHelper.getUserId();
        LambdaUpdateWrapper<EcBookmark> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(StringUtils.isNotBlank(bo.getTitle()), EcBookmark::getTitle, bo.getTitle())
               .set(StringUtils.isNotBlank(bo.getUrl()), EcBookmark::getUrl, bo.getUrl())
               .set(bo.getSortNo() != null, EcBookmark::getSortNo, bo.getSortNo())
               .eq(EcBookmark::getId, bo.getId())
               .set(EcBookmark::getUpdateTime, LocalDateTime.now())
               .eq(EcBookmark::getUserId, userId);
        // 更新 0 行视为失败，避免"改了但没生效"仍报成功
        return baseMapper.update(null, wrapper) > 0;
    }

    @Override
    public boolean delete(Long id) {
        if (id == null) {
            return false;
        }
        Long userId = LoginHelper.getUserId();
        return baseMapper.delete(new LambdaQueryWrapper<EcBookmark>()
                .eq(EcBookmark::getId, id)
                .eq(EcBookmark::getUserId, userId)) > 0;
    }

    @Override
    public boolean clear() {
        Long userId = LoginHelper.getUserId();
        return baseMapper.delete(new LambdaQueryWrapper<EcBookmark>()
                .eq(EcBookmark::getUserId, userId)) >= 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSort(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        Long userId = LoginHelper.getUserId();
        for (int i = 0; i < ids.size(); i++) {
            LambdaUpdateWrapper<EcBookmark> wrapper = new LambdaUpdateWrapper<>();
            wrapper.set(EcBookmark::getSortNo, i)
                   .eq(EcBookmark::getId, ids.get(i))
                   .eq(EcBookmark::getUserId, userId);
            baseMapper.update(null, wrapper);
        }
        return true;
    }

    private List<EcBookmarkVo> convertToVoList(List<EcBookmark> list) {
        List<EcBookmarkVo> vos = new ArrayList<>();
        for (EcBookmark e : list) {
            EcBookmarkVo vo = new EcBookmarkVo();
            vo.setId(e.getId());
            vo.setUserId(e.getUserId());
            vo.setTitle(e.getTitle());
            vo.setUrl(e.getUrl());
            vo.setSortNo(e.getSortNo());
            if (e.getCreateTime() != null) {
                vo.setCreateTime(e.getCreateTime().toString());
            }
            if (e.getUpdateTime() != null) {
                vo.setUpdateTime(e.getUpdateTime().toString());
            }
            vos.add(vo);
        }
        return vos;
    }
}

package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.EcDownloadBo;
import org.flowengine.app.web.domain.entity.EcDownload;
import org.flowengine.app.web.domain.vo.EcDownloadVo;
import org.flowengine.app.web.mapper.EcDownloadMapper;
import org.flowengine.app.web.service.IEcDownloadService;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 下载记录服务实现
 * <p>status 与 progress 的取值校验放在服务层而非注解层，
 * 因为 05 契约要求非法值返回业务文案而非校验框架消息。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EcDownloadServiceImpl extends ServiceImpl<EcDownloadMapper, EcDownload>
        implements IEcDownloadService {

    /** 04 手册 §3.2：status 仅允许三个枚举值 */
    private static final Set<String> VALID_STATUS = Set.of("downloading", "completed", "failed");

    @Override
    public List<EcDownloadVo> listByCurrentUser(String status) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<EcDownload> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EcDownload::getUserId, userId);
        if (StringUtils.isNotBlank(status)) {
            wrapper.eq(EcDownload::getStatus, status);
        }
        wrapper.orderByDesc(EcDownload::getCreateTime).orderByDesc(EcDownload::getId);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public boolean add(EcDownloadBo bo) {
        if (StringUtils.isNotBlank(bo.getStatus()) && !VALID_STATUS.contains(bo.getStatus())) {
            throw new org.flowengine.common.core.exception.ServiceException(
                    "状态值非法，只允许 downloading/completed/failed");
        }
        checkProgress(bo.getProgress());
        Long userId = LoginHelper.getUserId();
        EcDownload entity = new EcDownload();
        entity.setUserId(userId);
        entity.setName(bo.getName());
        entity.setUrl(bo.getUrl());
        entity.setStatus(StringUtils.isBlank(bo.getStatus()) ? "downloading" : bo.getStatus());
        entity.setProgress(bo.getProgress() == null ? 0 : bo.getProgress());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        return baseMapper.insert(entity) > 0;
    }

    @Override
    public boolean update(EcDownloadBo bo) {
        if (bo.getId() == null) {
            return false;
        }
        if (StringUtils.isNotBlank(bo.getStatus()) && !VALID_STATUS.contains(bo.getStatus())) {
            throw new org.flowengine.common.core.exception.ServiceException(
                    "状态值非法，只允许 downloading/completed/failed");
        }
        checkProgress(bo.getProgress());
        Long userId = LoginHelper.getUserId();
        LambdaUpdateWrapper<EcDownload> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(StringUtils.isNotBlank(bo.getStatus()), EcDownload::getStatus, bo.getStatus())
               .set(bo.getProgress() != null, EcDownload::getProgress, bo.getProgress())
               .set(StringUtils.isNotBlank(bo.getName()), EcDownload::getName, bo.getName())
               .set(StringUtils.isNotBlank(bo.getUrl()), EcDownload::getUrl, bo.getUrl())
               .set(EcDownload::getUpdateTime, LocalDateTime.now())
               .eq(EcDownload::getId, bo.getId())
               .eq(EcDownload::getUserId, userId);
        return baseMapper.update(null, wrapper) > 0;
    }

    @Override
    public boolean delete(Long id) {
        if (id == null) {
            return false;
        }
        Long userId = LoginHelper.getUserId();
        return baseMapper.delete(new LambdaQueryWrapper<EcDownload>()
                .eq(EcDownload::getId, id)
                .eq(EcDownload::getUserId, userId)) > 0;
    }

    @Override
    public boolean clear() {
        Long userId = LoginHelper.getUserId();
        return baseMapper.delete(new LambdaQueryWrapper<EcDownload>()
                .eq(EcDownload::getUserId, userId)) >= 0;
    }

    /** 03 清单 T-P1-03：progress 越界（0-100 之外）返回错误 */
    private void checkProgress(Integer progress) {
        if (progress != null && (progress < 0 || progress > 100)) {
            throw new org.flowengine.common.core.exception.ServiceException(
                    "进度值非法，只允许 0-100");
        }
    }

    private List<EcDownloadVo> convertToVoList(List<EcDownload> list) {
        List<EcDownloadVo> vos = new ArrayList<>();
        for (EcDownload e : list) {
            EcDownloadVo vo = new EcDownloadVo();
            vo.setId(e.getId());
            vo.setUserId(e.getUserId());
            vo.setName(e.getName());
            vo.setUrl(e.getUrl());
            vo.setStatus(e.getStatus());
            vo.setProgress(e.getProgress());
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

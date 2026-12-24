package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysFileRecycle;
import org.flowengine.system.domain.SysOss;
import org.flowengine.system.domain.SysOssVersion;
import org.flowengine.system.domain.vo.SysFileRecycleVo;
import org.flowengine.system.domain.vo.SysOssUploadVo;
import org.flowengine.system.domain.vo.SysOssVersionVo;
import org.flowengine.system.domain.vo.SysOssVo;
import org.flowengine.system.mapper.SysFileRecycleMapper;
import org.flowengine.system.mapper.SysOssMapper;
import org.flowengine.system.mapper.SysOssVersionMapper;
import org.flowengine.system.service.FileGovernanceActionPort;
import org.flowengine.system.service.ISysOssService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

/** 文件对象版本、权限与回收站治理实现，传统上传/删除与 AI 共用。 */
@Service
@RequiredArgsConstructor
public class FileGovernanceActionService implements FileGovernanceActionPort {

    private final ISysOssService ossService;
    private final SysOssVersionMapper versionMapper;
    private final SysFileRecycleMapper recycleMapper;
    private final SysOssMapper ossMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysOssUploadVo upload(MultipartFile file, String module) {
        requirePermission("system:oss:upload");
        SysOssVo oss = ossService.upload(file, module == null ? "common" : module);
        recordVersion(oss, "UPLOAD");
        SysOssUploadVo vo = new SysOssUploadVo();
        vo.setUrl(oss.getUrl());
        vo.setFileName(oss.getOriginalName());
        vo.setOssId(oss.getOssId() == null ? null : oss.getOssId().toString());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recycle(Long[] ossIds) {
        requirePermission("system:oss:remove");
        if (ossIds == null) {
            return;
        }
        for (Long id : ossIds) {
            SysOssVo oss = ossService.getById(id);
            if (oss == null) {
                continue;
            }
            recordVersion(oss, "RECYCLE");
            SysFileRecycle r = new SysFileRecycle();
            r.setTenantId(TenantIsolationGuard.requireTenantId());
            r.setOssId(id);
            r.setOriginalName(oss.getOriginalName());
            r.setUrl(oss.getUrl());
            r.setStatus("RECYCLED");
            r.setDeletedBy(safeUserId());
            r.setDeletedAt(LocalDateTime.now());
            recycleMapper.insert(r);
            SysOss update = new SysOss();
            update.setOssId(id);
            update.setExt1("RECYCLED");
            ossMapper.updateById(update);
        }
    }

    @Override
    public List<SysFileRecycleVo> listRecycle() {
        requirePermission("system:oss:list");
        return recycleMapper.selectList(new LambdaQueryWrapper<SysFileRecycle>()
                .eq(SysFileRecycle::getStatus, "RECYCLED")
                .orderByDesc(SysFileRecycle::getDeletedAt))
            .stream().map(r -> {
                SysFileRecycleVo vo = new SysFileRecycleVo();
                BeanUtils.copyProperties(r, vo);
                return vo;
            }).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void restore(Long recycleId) {
        requirePermission("system:oss:remove");
        SysFileRecycle r = recycleMapper.selectById(recycleId);
        if (r == null || !"RECYCLED".equals(r.getStatus())) {
            throw new ServiceException("回收站文件不存在或已处理");
        }
        r.setStatus("RESTORED");
        r.setRestoredAt(LocalDateTime.now());
        recycleMapper.updateById(r);
        SysOss update = new SysOss();
        update.setOssId(r.getOssId());
        update.setExt1(null);
        ossMapper.updateById(update);
        recordVersion(ossService.getById(r.getOssId()), "RESTORE");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void purge(Long recycleId) {
        requirePermission("system:oss:remove");
        SysFileRecycle r = recycleMapper.selectById(recycleId);
        if (r == null || !"RECYCLED".equals(r.getStatus())) {
            throw new ServiceException("回收站文件不存在或已处理");
        }
        ossService.deleteWithValidByIds(List.of(r.getOssId()), true);
        r.setStatus("PURGED");
        r.setPurgedAt(LocalDateTime.now());
        recycleMapper.updateById(r);
    }

    @Override
    public List<SysOssVersionVo> listVersions(Long ossId) {
        requirePermission("system:oss:query");
        return versionMapper.selectList(new LambdaQueryWrapper<SysOssVersion>()
                .eq(SysOssVersion::getOssId, ossId)
                .orderByDesc(SysOssVersion::getVersionNo))
            .stream().map(v -> {
                SysOssVersionVo vo = new SysOssVersionVo();
                BeanUtils.copyProperties(v, vo);
                return vo;
            }).toList();
    }

    private void recordVersion(SysOssVo oss, String changeType) {
        if (oss == null || oss.getOssId() == null) {
            return;
        }
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysOssVersion latest = versionMapper.selectOne(new LambdaQueryWrapper<SysOssVersion>()
            .eq(SysOssVersion::getTenantId, tenantId)
            .eq(SysOssVersion::getOssId, oss.getOssId())
            .orderByDesc(SysOssVersion::getVersionNo)
            .last("limit 1"));
        int next = latest == null || latest.getVersionNo() == null ? 1 : latest.getVersionNo() + 1;
        SysOssVersion v = new SysOssVersion();
        v.setTenantId(tenantId);
        v.setOssId(oss.getOssId());
        v.setFileName(oss.getFileName());
        v.setOriginalName(oss.getOriginalName());
        v.setFileSuffix(oss.getFileSuffix());
        v.setUrl(oss.getUrl());
        v.setService(oss.getService());
        v.setModule(oss.getModule());
        v.setFileSize(oss.getFileSize());
        v.setContentType(oss.getContentType());
        v.setVersionNo(next);
        v.setChangeType(changeType);
        v.setCreatedBy(safeUserId());
        v.setCreatedAt(LocalDateTime.now());
        versionMapper.insert(v);
    }

    private void requirePermission(String permission) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("未登录用户不能操作文件");
        }
        if (!LoginHelper.isSuperAdmin(user.getUserId())) {
            if (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission)) {
                throw new ServiceException("[FILE_FORBIDDEN] 缺少权限: " + permission);
            }
        }
        TenantIsolationGuard.requireTenantId();
    }

    private Long safeUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception ignored) {
            return 0L;
        }
    }
}
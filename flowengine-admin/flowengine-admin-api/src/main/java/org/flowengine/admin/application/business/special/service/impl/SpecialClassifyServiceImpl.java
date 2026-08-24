package org.flowengine.admin.application.business.special.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.special.dto.SpecialClassifySaveDTO;
import org.flowengine.admin.application.business.special.service.SpecialClassifyService;
import org.flowengine.admin.domain.model.business.special.entity.SpecialClassifyPO;
import org.flowengine.admin.infrastructure.business.special.mapper.SpecialClassifyMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 专题分类 Service 实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SpecialClassifyServiceImpl implements SpecialClassifyService {

    private final SpecialClassifyMapper classifyMapper;

    private static final String DEL_FLAG_NORMAL = "0";
    private static final String DEL_FLAG_DELETED = "1";

    @Override
    public List<SpecialClassifyPO> listEnabled() {
        LambdaQueryWrapper<SpecialClassifyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SpecialClassifyPO::getDelFlag, DEL_FLAG_NORMAL)
                .eq(SpecialClassifyPO::getStatus, SpecialClassifyPO.STATUS_ENABLED)
                .orderByAsc(SpecialClassifyPO::getSortOrder)
                .orderByDesc(SpecialClassifyPO::getCreateTime);
        return classifyMapper.selectList(wrapper);
    }

    @Override
    public List<SpecialClassifyPO> listAll() {
        LambdaQueryWrapper<SpecialClassifyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SpecialClassifyPO::getDelFlag, DEL_FLAG_NORMAL)
                .orderByAsc(SpecialClassifyPO::getSortOrder)
                .orderByDesc(SpecialClassifyPO::getCreateTime);
        return classifyMapper.selectList(wrapper);
    }

    @Override
    public List<SpecialClassifyPO> listBySpecialType(String specialType) {
        LambdaQueryWrapper<SpecialClassifyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SpecialClassifyPO::getDelFlag, DEL_FLAG_NORMAL)
                .eq(SpecialClassifyPO::getSpecialType, specialType)
                .orderByAsc(SpecialClassifyPO::getSortOrder);
        return classifyMapper.selectList(wrapper);
    }

    @Override
    public SpecialClassifyPO getById(String id) {
        LambdaQueryWrapper<SpecialClassifyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SpecialClassifyPO::getId, id)
                .eq(SpecialClassifyPO::getDelFlag, DEL_FLAG_NORMAL);
        return classifyMapper.selectOne(wrapper);
    }

    @Override
    public SpecialClassifyPO getByCode(String code) {
        LambdaQueryWrapper<SpecialClassifyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SpecialClassifyPO::getCode, code)
                .eq(SpecialClassifyPO::getDelFlag, DEL_FLAG_NORMAL);
        return classifyMapper.selectOne(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(SpecialClassifySaveDTO dto) {
        String nowUser = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        if (dto.getId() == null || dto.getId().isBlank()) {
            // 新增
            SpecialClassifyPO entity = new SpecialClassifyPO();
            entity.setId(IdWorker.getIdStr());
            entity.setName(dto.getName());
            entity.setCode(dto.getCode());
            entity.setIcon(dto.getIcon());
            entity.setDescription(dto.getDescription());
            entity.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
            entity.setStatus(dto.getStatus() != null ? dto.getStatus() : SpecialClassifyPO.STATUS_ENABLED);
            entity.setSpecialType(dto.getSpecialType());
            entity.setDelFlag(DEL_FLAG_NORMAL);
            entity.setCreateBy(nowUser);
            entity.setCreateTime(nowTime);
            entity.setUpdateBy(nowUser);
            entity.setUpdateTime(nowTime);

            int rows = classifyMapper.insert(entity);
            log.info("新增专题分类成功, id={}, name={}", entity.getId(), entity.getName());
            return rows > 0;
        } else {
            // 更新
            SpecialClassifyPO entity = getById(dto.getId());
            if (entity == null) {
                log.warn("专题分类不存在, id={}", dto.getId());
                return false;
            }

            entity.setName(dto.getName());
            entity.setCode(dto.getCode());
            entity.setIcon(dto.getIcon());
            entity.setDescription(dto.getDescription());
            if (dto.getSortOrder() != null) {
                entity.setSortOrder(dto.getSortOrder());
            }
            if (dto.getStatus() != null) {
                entity.setStatus(dto.getStatus());
            }
            if (dto.getSpecialType() != null) {
                entity.setSpecialType(dto.getSpecialType());
            }
            entity.setUpdateBy(nowUser);
            entity.setUpdateTime(nowTime);

            int rows = classifyMapper.updateById(entity);
            log.info("更新专题分类成功, id={}, name={}", entity.getId(), entity.getName());
            return rows > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        String nowUser = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        SpecialClassifyPO entity = getById(id);
        if (entity == null) {
            log.warn("专题分类不存在, id={}", id);
            return false;
        }

        entity.setDelFlag(DEL_FLAG_DELETED);
        entity.setUpdateBy(nowUser);
        entity.setUpdateTime(nowTime);

        int rows = classifyMapper.updateById(entity);
        log.info("删除专题分类, id={}, rows={}", id, rows);
        return rows > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteBatch(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return true;
        }

        String nowUser = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        for (String id : ids) {
            delete(id);
        }

        log.info("批量删除专题分类, count={}", ids.size());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateStatus(String id, String status) {
        String nowUser = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        SpecialClassifyPO entity = getById(id);
        if (entity == null) {
            log.warn("专题分类不存在, id={}", id);
            return false;
        }

        entity.setStatus(status);
        entity.setUpdateBy(nowUser);
        entity.setUpdateTime(nowTime);

        int rows = classifyMapper.updateById(entity);
        log.info("更新专题分类状态, id={}, status={}, rows={}", id, status, rows);
        return rows > 0;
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

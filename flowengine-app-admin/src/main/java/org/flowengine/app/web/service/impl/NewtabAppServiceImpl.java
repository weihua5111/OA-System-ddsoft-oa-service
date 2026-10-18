package org.flowengine.app.web.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.NewtabAppBo;
import org.flowengine.app.web.domain.entity.NewtabApp;
import org.flowengine.app.web.domain.vo.NewtabAppVo;
import org.flowengine.app.web.mapper.NewtabAppMapper;
import org.flowengine.app.web.service.INewtabAppService;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

/**
 * 新标签页应用Service实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NewtabAppServiceImpl extends ServiceImpl<NewtabAppMapper, NewtabApp>
        implements INewtabAppService {

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createApp(NewtabAppBo bo) {
        NewtabApp entity = new NewtabApp();
        convertBoToEntity(bo, entity);
        if (entity.getStatus() == null) {
            entity.setStatus(1);
        }
        if (StringUtils.isEmpty(entity.getIconType())) {
            entity.setIconType("emoji");
        }
        if (StringUtils.isEmpty(entity.getDownloads())) {
            entity.setDownloads("0");
        }
        if (entity.getRating() == null) {
            entity.setRating(java.math.BigDecimal.ZERO);
        }
        convertListsToJson(bo, entity);

        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateApp(NewtabAppBo bo) {
        if (bo.getId() == null) {
            return false;
        }
        NewtabApp entity = new NewtabApp();
        entity.setId(bo.getId());
        convertBoToEntity(bo, entity);
        convertListsToJson(bo, entity);

        LambdaUpdateWrapper<NewtabApp> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(!StringUtils.isEmpty(bo.getName()), NewtabApp::getName, entity.getName())
                .set(!StringUtils.isEmpty(bo.getUrl()), NewtabApp::getUrl, entity.getUrl())
                .set(!StringUtils.isEmpty(bo.getIcon()), NewtabApp::getIcon, entity.getIcon())
                .set(!StringUtils.isEmpty(bo.getIconType()), NewtabApp::getIconType, entity.getIconType())
                .set(!StringUtils.isEmpty(bo.getVersion()), NewtabApp::getVersion, entity.getVersion())
                .set(bo.getRating() != null, NewtabApp::getRating, entity.getRating())
                .set(!StringUtils.isEmpty(bo.getDownloads()), NewtabApp::getDownloads, entity.getDownloads())
                .set(CollUtil.isNotEmpty(bo.getTags()), NewtabApp::getTags, entity.getTags())
                .set(bo.getTopicId() != null, NewtabApp::getTopicId, entity.getTopicId())
                .set(bo.getCategoryId() != null, NewtabApp::getCategoryId, entity.getCategoryId())
                .set(!StringUtils.isEmpty(bo.getDescription()), NewtabApp::getDescription, entity.getDescription())
                .set(CollUtil.isNotEmpty(bo.getScreenshots()), NewtabApp::getScreenshots, entity.getScreenshots())
                .set(CollUtil.isNotEmpty(bo.getEffectiveUser()), NewtabApp::getEffectiveUser, entity.getEffectiveUser())
                .set(CollUtil.isNotEmpty(bo.getEffectiveDept()), NewtabApp::getEffectiveDept, entity.getEffectiveDept())
                .set(CollUtil.isNotEmpty(bo.getEffectiveRole()), NewtabApp::getEffectiveRole, entity.getEffectiveRole())
                .set(bo.getStatus() != null, NewtabApp::getStatus, entity.getStatus())
                .set(!StringUtils.isEmpty(bo.getRemark()), NewtabApp::getRemark, entity.getRemark())
                .eq(NewtabApp::getId, bo.getId());

        return baseMapper.update(null, wrapper) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteApp(Long id) {
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public NewtabAppVo getAppById(Long id) {
        NewtabApp app = baseMapper.selectById(id);
        if (app == null) {
            return null;
        }
        return convertEntityToVo(app);
    }

    @Override
    public List<NewtabAppVo> queryPage(NewtabAppBo bo) {
        LambdaQueryWrapper<NewtabApp> wrapper = buildQueryWrapper(bo);
        wrapper.orderByDesc(NewtabApp::getCreateTime);

        if (bo.getPageNum() != null && bo.getPageSize() != null) {
            // R3-031：pageNum/pageSize 夹紧到 [1,100]，避免负值 SQL 错误或超大值拉大结果集
            int pageNum = Math.max(1, bo.getPageNum());
            int pageSize = Math.min(Math.max(bo.getPageSize(), 1), 100);
            int offset = (pageNum - 1) * pageSize;
            wrapper.last("LIMIT " + pageSize + " OFFSET " + offset);
        } else {
            wrapper.last("LIMIT 20 OFFSET 0");
        }

        List<NewtabApp> list = baseMapper.selectList(wrapper);
        return list.stream().map(this::convertEntityToVo).toList();
    }

    @Override
    public List<NewtabAppVo> queryList(String keyword, Integer status) {
        LambdaQueryWrapper<NewtabApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(status != null, NewtabApp::getStatus, status)
                .like(StrUtil.isNotBlank(keyword), NewtabApp::getName, keyword)
                .orderByDesc(NewtabApp::getCreateTime);

        List<NewtabApp> list = baseMapper.selectList(wrapper);
        return list.stream().map(this::convertEntityToVo).toList();
    }

    @Override
    public boolean toggleStatus(Long id, Integer status) {
        LambdaUpdateWrapper<NewtabApp> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(NewtabApp::getId, id)
                .set(NewtabApp::getStatus, status);
        return baseMapper.update(null, wrapper) > 0;
    }

    private LambdaQueryWrapper<NewtabApp> buildQueryWrapper(NewtabAppBo bo) {
        LambdaQueryWrapper<NewtabApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(bo.getId() != null, NewtabApp::getId, bo.getId())
                .like(StrUtil.isNotBlank(bo.getName()), NewtabApp::getName, bo.getName())
                .eq(bo.getStatus() != null, NewtabApp::getStatus, bo.getStatus())
                .eq(bo.getTopicId() != null, NewtabApp::getTopicId, bo.getTopicId())
                .eq(bo.getCategoryId() != null, NewtabApp::getCategoryId, bo.getCategoryId());

        if (CollUtil.isNotEmpty(bo.getTags())) {
            for (String tag : bo.getTags()) {
                wrapper.like(NewtabApp::getTags, tag);
            }
        }

        return wrapper;
    }

    private void convertBoToEntity(NewtabAppBo bo, NewtabApp entity) {
        entity.setName(bo.getName());
        entity.setUrl(bo.getUrl());
        entity.setIcon(bo.getIcon());
        entity.setIconType(bo.getIconType());
        entity.setVersion(bo.getVersion());
        entity.setRating(bo.getRating());
        entity.setDownloads(bo.getDownloads());
        entity.setTopicId(bo.getTopicId());
        entity.setCategoryId(bo.getCategoryId());
        entity.setDescription(bo.getDescription());
        entity.setStatus(bo.getStatus());
        entity.setRemark(bo.getRemark());
    }

    private void convertListsToJson(NewtabAppBo bo, NewtabApp entity) {
        if (CollUtil.isNotEmpty(bo.getTags())) {
            entity.setTags(JSON.toJSONString(bo.getTags()));
        }
        if (CollUtil.isNotEmpty(bo.getScreenshots())) {
            entity.setScreenshots(JSON.toJSONString(bo.getScreenshots()));
        }
        if (CollUtil.isNotEmpty(bo.getEffectiveUser())) {
            entity.setEffectiveUser(JSON.toJSONString(bo.getEffectiveUser()));
        }
        if (CollUtil.isNotEmpty(bo.getEffectiveDept())) {
            entity.setEffectiveDept(JSON.toJSONString(bo.getEffectiveDept()));
        }
        if (CollUtil.isNotEmpty(bo.getEffectiveRole())) {
            entity.setEffectiveRole(JSON.toJSONString(bo.getEffectiveRole()));
        }
    }

    private NewtabAppVo convertEntityToVo(NewtabApp entity) {
        NewtabAppVo vo = BeanUtil.copyProperties(entity, NewtabAppVo.class);

        if (StrUtil.isNotBlank(entity.getTags())) {
            try {
                vo.setTags(JSON.parseArray(entity.getTags(), String.class));
            } catch (Exception e) {
                vo.setTags(Collections.emptyList());
            }
        }
        if (StrUtil.isNotBlank(entity.getScreenshots())) {
            try {
                vo.setScreenshots(JSON.parseArray(entity.getScreenshots(), String.class));
            } catch (Exception e) {
                vo.setScreenshots(Collections.emptyList());
            }
        }
        if (StrUtil.isNotBlank(entity.getEffectiveUser())) {
            try {
                vo.setEffectiveUser(JSON.parseArray(entity.getEffectiveUser(), String.class));
            } catch (Exception e) {
                vo.setEffectiveUser(Collections.emptyList());
            }
        }
        if (StrUtil.isNotBlank(entity.getEffectiveDept())) {
            try {
                vo.setEffectiveDept(JSON.parseArray(entity.getEffectiveDept(), String.class));
            } catch (Exception e) {
                vo.setEffectiveDept(Collections.emptyList());
            }
        }
        if (StrUtil.isNotBlank(entity.getEffectiveRole())) {
            try {
                vo.setEffectiveRole(JSON.parseArray(entity.getEffectiveRole(), String.class));
            } catch (Exception e) {
                vo.setEffectiveRole(Collections.emptyList());
            }
        }

        return vo;
    }
}

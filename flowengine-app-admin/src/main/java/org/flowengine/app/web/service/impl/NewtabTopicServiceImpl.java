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
import org.flowengine.app.web.domain.bo.NewtabTopicBo;
import org.flowengine.app.web.domain.entity.NewtabTopic;
import org.flowengine.app.web.domain.vo.NewtabTopicVo;
import org.flowengine.app.web.mapper.NewtabTopicMapper;
import org.flowengine.app.web.service.INewtabTopicService;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

/**
 * 新标签页专题Service实现
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class NewtabTopicServiceImpl extends ServiceImpl<NewtabTopicMapper, NewtabTopic>
        implements INewtabTopicService {

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTopic(NewtabTopicBo bo) {
        NewtabTopic entity = new NewtabTopic();
        convertBoToEntity(bo, entity);
        if (entity.getSort() == null) {
            entity.setSort(0);
        }
        convertListsToJson(bo, entity);
        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTopic(NewtabTopicBo bo) {
        if (bo.getId() == null) return false;
        NewtabTopic entity = new NewtabTopic();
        entity.setId(bo.getId());
        convertBoToEntity(bo, entity);
        convertListsToJson(bo, entity);

        LambdaUpdateWrapper<NewtabTopic> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(!StringUtils.isEmpty(bo.getName()), NewtabTopic::getName, entity.getName())
                .set(!StringUtils.isEmpty(bo.getCover()), NewtabTopic::getCover, entity.getCover())
                .set(!StringUtils.isEmpty(bo.getDescription()), NewtabTopic::getDescription, entity.getDescription())
                .set(bo.getSort() != null, NewtabTopic::getSort, entity.getSort())
                .set(CollUtil.isNotEmpty(bo.getEffectiveUser()), NewtabTopic::getEffectiveUser, entity.getEffectiveUser())
                .set(CollUtil.isNotEmpty(bo.getEffectiveDept()), NewtabTopic::getEffectiveDept, entity.getEffectiveDept())
                .set(CollUtil.isNotEmpty(bo.getEffectiveRole()), NewtabTopic::getEffectiveRole, entity.getEffectiveRole())
                .set(!StringUtils.isEmpty(bo.getRemark()), NewtabTopic::getRemark, entity.getRemark())
                .eq(NewtabTopic::getId, bo.getId());
        return baseMapper.update(null, wrapper) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTopic(Long id) {
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public NewtabTopicVo getTopicById(Long id) {
        NewtabTopic entity = baseMapper.selectById(id);
        if (entity == null) return null;
        return convertEntityToVo(entity);
    }

    @Override
    public List<NewtabTopicVo> queryPage(NewtabTopicBo bo) {
        LambdaQueryWrapper<NewtabTopic> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StrUtil.isNotBlank(bo.getName()), NewtabTopic::getName, bo.getName())
                .orderByDesc(NewtabTopic::getSort, NewtabTopic::getCreateTime);

        if (bo.getPageNum() != null && bo.getPageSize() != null) {
            // R3-032：pageNum/pageSize 夹紧到 [1,100]，避免负值 SQL 错误或超大值拉大结果集
            int pageNum = Math.max(1, bo.getPageNum());
            int pageSize = Math.min(Math.max(bo.getPageSize(), 1), 100);
            int offset = (pageNum - 1) * pageSize;
            wrapper.last("LIMIT " + pageSize + " OFFSET " + offset);
        }

        List<NewtabTopic> list = baseMapper.selectList(wrapper);
        return list.stream().map(this::convertEntityToVo).toList();
    }

    @Override
    public List<NewtabTopicVo> queryList(String keyword) {
        LambdaQueryWrapper<NewtabTopic> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StrUtil.isNotBlank(keyword), NewtabTopic::getName, keyword)
                .eq(NewtabTopic::getDelFlag, 0)
                .orderByDesc(NewtabTopic::getSort, NewtabTopic::getCreateTime);
        List<NewtabTopic> list = baseMapper.selectList(wrapper);
        return list.stream().map(this::convertEntityToVo).toList();
    }

    private void convertBoToEntity(NewtabTopicBo bo, NewtabTopic entity) {
        entity.setName(bo.getName());
        entity.setCover(bo.getCover());
        entity.setDescription(bo.getDescription());
        entity.setSort(bo.getSort());
        entity.setRemark(bo.getRemark());
    }

    private void convertListsToJson(NewtabTopicBo bo, NewtabTopic entity) {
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

    private NewtabTopicVo convertEntityToVo(NewtabTopic entity) {
        NewtabTopicVo vo = BeanUtil.copyProperties(entity, NewtabTopicVo.class);

        if (StrUtil.isNotBlank(entity.getEffectiveUser())) {
            try {
                vo.setEffectiveUser(JSON.parseArray(entity.getEffectiveUser(), Long.class));
            } catch (Exception e) {
                vo.setEffectiveUser(Collections.emptyList());
            }
        }
        if (StrUtil.isNotBlank(entity.getEffectiveDept())) {
            try {
                vo.setEffectiveDept(JSON.parseArray(entity.getEffectiveDept(), Long.class));
            } catch (Exception e) {
                vo.setEffectiveDept(Collections.emptyList());
            }
        }
        if (StrUtil.isNotBlank(entity.getEffectiveRole())) {
            try {
                vo.setEffectiveRole(JSON.parseArray(entity.getEffectiveRole(), Long.class));
            } catch (Exception e) {
                vo.setEffectiveRole(Collections.emptyList());
            }
        }
        return vo;
    }
}

package org.flowengine.community.infrastructure.oa.repository.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.TaskAttachmentRepository;
import org.flowengine.community.infrastructure.oa.mapper.OaTaskAttachmentMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskAttachmentPO;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 任务附件仓储实现
 */
@Repository
@RequiredArgsConstructor
public class TaskAttachmentRepositoryImpl implements TaskAttachmentRepository {

    private final OaTaskAttachmentMapper mapper;

    @Override
    public IPage<Map<String, Object>> selectPageByTask(Page<?> page, String taskId) {
        IPage<OaTaskAttachmentPO> result = mapper.selectTaskAttachmentPage(
                new Page<>(page.getCurrent(), page.getSize()), taskId);
        return result.convert(BeanUtil::beanToMap);
    }

    @Override
    public List<Map<String, Object>> selectListByTask(String taskId) {
        return mapper.selectTaskAttachmentList(taskId).stream()
                .map(BeanUtil::beanToMap).collect(Collectors.toList());
    }

    @Override
    public Optional<Map<String, Object>> findById(String id) {
        OaTaskAttachmentPO po = mapper.selectById(id);
        return po == null ? Optional.empty() : Optional.of(BeanUtil.beanToMap(po));
    }

    @Override
    public void insert(Map<String, Object> data) {
        OaTaskAttachmentPO po = BeanUtil.mapToBean(data, OaTaskAttachmentPO.class, false);
        mapper.insert(po);
    }

    @Override
    public void updateById(Map<String, Object> data) {
        OaTaskAttachmentPO po = BeanUtil.mapToBean(data, OaTaskAttachmentPO.class, false);
        mapper.updateById(po);
    }

    @Override
    public void deleteById(String id) {
        mapper.deleteById(id);
    }

    @Override
    public int countByTask(String taskId) {
        return mapper.countAttachments(taskId);
    }
}
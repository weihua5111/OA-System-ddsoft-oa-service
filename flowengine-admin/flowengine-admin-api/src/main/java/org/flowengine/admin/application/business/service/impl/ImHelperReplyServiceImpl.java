package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.ImHelperReplyService;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.ImHelperReply;
import org.flowengine.admin.infrastructure.business.mapper.ImHelperReplyMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * IM 聊天回复服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImHelperReplyServiceImpl implements ImHelperReplyService {

    private final ImHelperReplyMapper mapper;

    @Override
    public PageVO<ImHelperReply> page(int pageNum, int pageSize) {
        Page<ImHelperReply> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<ImHelperReply> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImHelperReply::getIsDefault, "0")
               .orderByDesc(ImHelperReply::getCreateTime);
        Page<ImHelperReply> result = mapper.selectPage(page, wrapper);
        return PageVO.of(result.getRecords(), result.getTotal(), (long) pageNum, (long) pageSize);
    }

    @Override
    public ImHelperReply getById(Long id) {
        return mapper.selectById(id);
    }

    @Override
    public ImHelperReply getDefaultReply() {
        return mapper.selectDefaultReply();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(ImHelperReply entity) {
        entity.setIsDefault("0");
        if (entity.getId() == null) {
            return mapper.insert(entity) > 0;
        }
        return mapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveDefaultReply(ImHelperReply entity) {
        // 不匹配回复：保证唯一
        ImHelperReply exist = mapper.selectDefaultReply();
        entity.setIsDefault("1");
        if (exist == null) {
            return mapper.insert(entity) > 0;
        }
        entity.setId(exist.getId());
        return mapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return mapper.deleteById(id) > 0;
    }
}
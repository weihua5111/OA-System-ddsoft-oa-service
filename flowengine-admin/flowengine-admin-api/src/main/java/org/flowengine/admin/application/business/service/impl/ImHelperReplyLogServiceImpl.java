package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.ImHelperReplyLogService;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.ImHelperReplyLog;
import org.flowengine.admin.infrastructure.business.mapper.ImHelperReplyLogMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * IM 提示词日志服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImHelperReplyLogServiceImpl implements ImHelperReplyLogService {

    private final ImHelperReplyLogMapper mapper;

    @Override
    public PageVO<ImHelperReplyLog> page(int pageNum, int pageSize, Long settingId) {
        Page<ImHelperReplyLog> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<ImHelperReplyLog> wrapper = new LambdaQueryWrapper<>();
        if (settingId != null) {
            wrapper.eq(ImHelperReplyLog::getImAutoReplyExpandSettingId, settingId);
        }
        wrapper.orderByDesc(ImHelperReplyLog::getCreateTime);
        Page<ImHelperReplyLog> result = mapper.selectPage(page, wrapper);
        return PageVO.of(result.getRecords(), result.getTotal(), (long) pageNum, (long) pageSize);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(ImHelperReplyLog entity) {
        return mapper.insert(entity) > 0;
    }
}
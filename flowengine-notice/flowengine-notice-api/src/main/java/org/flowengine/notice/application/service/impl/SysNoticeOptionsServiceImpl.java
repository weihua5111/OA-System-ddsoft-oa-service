package org.flowengine.notice.application.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.notice.application.service.SysNoticeOptionsService;
import org.flowengine.notice.domain.model.entity.SysNoticeOptions;
import org.flowengine.infrastructure.notice.mapper.SysNoticeOptionsMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SysNoticeOptionsServiceImpl implements SysNoticeOptionsService {

    private static final Logger log = LoggerFactory.getLogger(SysNoticeOptionsServiceImpl.class);

    private final SysNoticeOptionsMapper optionsMapper;

    @Override
    public List<SysNoticeOptions> listByUserId(String userId, String optionType) {
        return optionsMapper.findList(userId, optionType);
    }

    @Override
    public List<SysNoticeOptions> listAll() {
        return optionsMapper.selectList(null);
    }

    @Override
    public SysNoticeOptions getById(String id) {
        return optionsMapper.selectById(id);
    }

    @Override
    @Transactional
    public boolean save(SysNoticeOptions options) {
        if (options.getId() == null || options.getId().isEmpty()) {
            return optionsMapper.insert(options) > 0;
        }
        return optionsMapper.updateById(options) > 0;
    }

    /**
     * 批量保存：遍历列表逐条 insert/update，在同一事务内执行
     */
    @Override
    @Transactional
    public int batchSave(List<SysNoticeOptions> optionsList) {
        int count = 0;
        for (SysNoticeOptions options : optionsList) {
            if (save(options)) {
                count++;
            }
        }
        return count;
    }

    @Override
    @Transactional
    public boolean delete(String id) {
        return optionsMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional
    public boolean initUserOptions(String userId, String optionType, String createBy) {
        optionsMapper.deleteByUserId(userId, optionType);
        optionsMapper.initFromModule(userId, optionType, createBy);
        return true;
    }
}

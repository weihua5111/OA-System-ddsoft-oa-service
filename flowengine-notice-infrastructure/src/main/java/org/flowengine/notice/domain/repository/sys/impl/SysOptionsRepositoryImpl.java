package org.flowengine.notice.domain.repository.sys.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.notice.mapper.SysNoticeOptionsMapper;
import org.flowengine.notice.domain.model.entity.SysNoticeOptions;
import org.flowengine.notice.domain.repository.sys.SysOptionsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 用户消息选项仓储实现（DDD Infrastructure 层）
 * <p>
 * 实现 {@link SysOptionsRepository} 端口，委托 {@link SysNoticeOptionsMapper} 操作数据库。
 *
 * @author 陈伟华
 * @date 2026-04-13
 * @modified 2026-09-04 陈伟华 新增 selectList/selectById 实现；insert/updateById/deleteById 返回 boolean（rowsAffected > 0）
 */
@Repository
@RequiredArgsConstructor
public class SysOptionsRepositoryImpl implements SysOptionsRepository {

    private static final Logger log = LoggerFactory.getLogger(SysOptionsRepositoryImpl.class);

    private final SysNoticeOptionsMapper optionsMapper;

    @Override
    public List<SysNoticeOptions> findList(String userId, String optionType) {
        return optionsMapper.findList(userId, optionType);
    }

    @Override
    public void deleteByUserId(String userId, String optionType) {
        optionsMapper.deleteByUserId(userId, optionType);
        log.debug("用户消息选项已删除: userId={}, optionType={}", userId, optionType);
    }

    @Override
    public void initFromModule(String userId, String optionType, String user) {
        optionsMapper.initFromModule(userId, optionType, user);
        log.debug("用户消息选项已从模块初始化: userId={}, optionType={}", userId, optionType);
    }

    @Override
    public boolean insert(SysNoticeOptions options) {
        int rows = optionsMapper.insert(options);
        log.debug("用户消息选项已保存: id={}, userId={}, rows={}", options.getId(), options.getUserId(), rows);
        return rows > 0;
    }

    @Override
    public boolean updateById(SysNoticeOptions options) {
        int rows = optionsMapper.updateById(options);
        log.debug("用户消息选项已更新: id={}, rows={}", options.getId(), rows);
        return rows > 0;
    }

    @Override
    public boolean deleteById(String id) {
        int rows = optionsMapper.deleteById(id);
        log.debug("用户消息选项已删除: id={}, rows={}", id, rows);
        return rows > 0;
    }

    @Override
    public List<SysNoticeOptions> selectList() {
        return optionsMapper.selectList(null);
    }

    @Override
    public SysNoticeOptions selectById(String id) {
        return optionsMapper.selectById(id);
    }
}
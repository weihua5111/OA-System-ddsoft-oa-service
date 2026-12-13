package org.flowengine.notice.domain.repository.sys.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.notice.mapper.SysNoticeOptionsMapper;
import org.flowengine.infrastructure.notice.persistence.SysNoticeOptionsPO;
import org.flowengine.infrastructure.notice.persistence.converter.SysNoticeOptionsConverter;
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
        SysNoticeOptionsPO po = SysNoticeOptionsConverter.toPO(options);
        int rows = optionsMapper.insert(po);
        // 主键回填与审计填充原先直接作用于实体实例，重挂钩 PO 后逐字段回填保持「insert 后即读」语义
        SysNoticeOptionsConverter.copyBackToDomain(po, options);
        log.debug("用户消息选项已保存: id={}, userId={}, rows={}", options.getId(), options.getUserId(), rows);
        return rows > 0;
    }

    @Override
    public boolean updateById(SysNoticeOptions options) {
        SysNoticeOptionsPO po = SysNoticeOptionsConverter.toPO(options);
        int rows = optionsMapper.updateById(po);
        SysNoticeOptionsConverter.copyBackToDomain(po, options);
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
        return SysNoticeOptionsConverter.toDomainList(optionsMapper.selectList(null));
    }

    @Override
    public SysNoticeOptions selectById(String id) {
        return SysNoticeOptionsConverter.toDomain(optionsMapper.selectById(id));
    }
}
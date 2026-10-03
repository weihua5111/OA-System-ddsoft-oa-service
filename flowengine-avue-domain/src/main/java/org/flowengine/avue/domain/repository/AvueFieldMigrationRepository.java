package org.flowengine.avue.domain.repository;

import org.flowengine.avue.domain.model.entity.AvueFieldMigration;

import java.util.List;

/**
 * 20261003-chenweihua：G1 迁移执行记录仓储
 */
public interface AvueFieldMigrationRepository {

    int insert(AvueFieldMigration entity);

    int updateById(AvueFieldMigration entity);

    AvueFieldMigration selectById(Long id);

    /** 某表单的迁移历史，最新在前 */
    List<AvueFieldMigration> selectByFormKey(String formKey);

    /**
     * 逻辑删除该表单全部 pending 记录——重新检测即重新出计划，
     * 已执行（done）与已回滚（rolled_back）的历史永久保留，审计要能追溯。
     */
    int deletePendingByFormKey(String formKey);

    /**
     * 状态 CAS：from 不匹配则 0 行——回滚与执行并发时以先落库者为准
     */
    boolean transition(Long id, String from, String to, String actor, java.time.LocalDateTime at);
}

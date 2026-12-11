package org.flowengine.infrastructure.form.persistence;

import lombok.RequiredArgsConstructor;
import org.flowengine.domain.model.form.repository.FormTablePermissionRepository;
import org.flowengine.infrastructure.form.mapper.FormTablePermissionMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 表格设计使用权限仓储适配器。
 *
 * <p>2026-12-12 M3 存量债务解除：FormTablePermissionController 原直连
 * FormTablePermissionMapper，现经领域端口 {@link FormTablePermissionRepository}
 * 收口到本适配器。纯委托、零加工：参数、返回口径、异常传播与直连时代逐字一致，
 * SQL 语义（排序 / 软删 / ON CONFLICT 恢复）全部留在 FormTablePermissionMapper.xml。
 */
@Repository
@RequiredArgsConstructor
public class FormTablePermissionRepositoryImpl implements FormTablePermissionRepository {

    private final FormTablePermissionMapper formTablePermissionMapper;

    @Override
    public List<Map<String, Object>> getTableUserList(Integer formId) {
        return formTablePermissionMapper.getTableUserList(formId);
    }

    @Override
    public int saveTableUser(Integer formId, String userId) {
        return formTablePermissionMapper.saveTableUser(formId, userId);
    }

    @Override
    public int batchSaveTableUser(Integer formId, List<String> userIds) {
        return formTablePermissionMapper.batchSaveTableUser(formId, userIds);
    }

    @Override
    public int deleteTableUser(Integer formId, String userId) {
        return formTablePermissionMapper.deleteTableUser(formId, userId);
    }

    @Override
    public int deleteAllTableUser(Integer formId) {
        return formTablePermissionMapper.deleteAllTableUser(formId);
    }

    @Override
    public Integer existsTableUser(Integer formId, String userId) {
        return formTablePermissionMapper.existsTableUser(formId, userId);
    }
}
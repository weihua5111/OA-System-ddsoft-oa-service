package org.flowengine.crm.infrastructure.persistence.converter;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import org.flowengine.crm.domain.entity.FeCrmReimbursement;
import org.flowengine.crm.infrastructure.persistence.FeCrmReimbursementPO;

import java.util.ArrayList;
import java.util.List;

/**
 * 20261026-chenweihua
 * FeCrmReimbursement 领域实体 ↔ 持久化对象转换器（映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 *
 * <p>expense_ids 在库里是 jsonb、领域层是 List&lt;String&gt;，转换在 infrastructure 收口：
 * 领域层不该知道 jsonb 的存在，基础设施层也不该把 JSON 文本泄漏给上层。
 */
public final class FeCrmReimbursementConverter {

    private FeCrmReimbursementConverter() {
    }

    public static FeCrmReimbursement toDomain(FeCrmReimbursementPO po) {
        if (po == null) {
            return null;
        }
        FeCrmReimbursement entity = new FeCrmReimbursement();
        entity.setId(po.getId());
        entity.setReimbursementNo(po.getReimbursementNo());
        entity.setApplicantId(po.getApplicantId());
        entity.setApplicantName(po.getApplicantName());
        entity.setDeptId(po.getDeptId());
        entity.setAmount(po.getAmount());
        entity.setStatus(po.getStatus());
        entity.setApplyTime(po.getApplyTime());
        entity.setApproveTime(po.getApproveTime());
        entity.setApprovalId(po.getApprovalId());
        entity.setExpenseIds(parseExpenseIds(po.getExpenseIds()));
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmReimbursementPO toPO(FeCrmReimbursement entity) {
        if (entity == null) {
            return null;
        }
        FeCrmReimbursementPO po = new FeCrmReimbursementPO();
        po.setId(entity.getId());
        po.setReimbursementNo(entity.getReimbursementNo());
        po.setApplicantId(entity.getApplicantId());
        po.setApplicantName(entity.getApplicantName());
        po.setDeptId(entity.getDeptId());
        po.setAmount(entity.getAmount());
        po.setStatus(entity.getStatus());
        po.setApplyTime(entity.getApplyTime());
        po.setApproveTime(entity.getApproveTime());
        po.setApprovalId(entity.getApprovalId());
        po.setExpenseIds(entity.getExpenseIds() == null ? "[]" : JSONUtil.toJsonStr(entity.getExpenseIds()));
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    /**
     * jsonb 文本 → id 列表。
     * 20261026-chenweihua：库里存的是历史写入的文本，脏数据不能拖垮整次查询，
     * 解析失败按空列表处理并由调用方看到「没有关联费用」，而不是抛异常让列表页 500。
     */
    private static List<String> parseExpenseIds(String json) {
        List<String> ids = new ArrayList<>();
        if (StrUtil.isBlank(json)) {
            return ids;
        }
        try {
            JSONArray array = JSONUtil.parseArray(json);
            for (Object item : array) {
                if (item != null) {
                    ids.add(String.valueOf(item));
                }
            }
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
        return ids;
    }
}

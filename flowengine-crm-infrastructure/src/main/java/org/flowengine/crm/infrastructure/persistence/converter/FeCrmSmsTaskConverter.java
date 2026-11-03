package org.flowengine.crm.infrastructure.persistence.converter;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import org.flowengine.crm.domain.entity.FeCrmSmsTask;
import org.flowengine.crm.infrastructure.persistence.FeCrmSmsTaskPO;

import java.util.ArrayList;
import java.util.List;

/**
 * 20261026-chenweihua
 * FeCrmSmsTask 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 *
 * <p>target_ids 在库里是 jsonb、领域层是 List&lt;String&gt;，转换在基础设施收口：
 * 领域层不该知道 jsonb 的存在，基础设施层也不该把 JSON 文本泄漏给上层。
 */
public final class FeCrmSmsTaskConverter {

    private FeCrmSmsTaskConverter() {
    }

    public static FeCrmSmsTask toDomain(FeCrmSmsTaskPO po) {
        if (po == null) {
            return null;
        }
        FeCrmSmsTask entity = new FeCrmSmsTask();
        entity.setId(po.getId());
        entity.setTaskNo(po.getTaskNo());
        entity.setTaskName(po.getTaskName());
        entity.setContent(po.getContent());
        entity.setTemplateId(po.getTemplateId());
        entity.setTargetType(po.getTargetType());
        entity.setTargetIds(parseTargetIds(po.getTargetIds()));
        entity.setTargetCount(po.getTargetCount());
        entity.setStatus(po.getStatus());
        entity.setAuditUserId(po.getAuditUserId());
        entity.setAuditUserName(po.getAuditUserName());
        entity.setAuditTime(po.getAuditTime());
        entity.setAuditRemark(po.getAuditRemark());
        entity.setSendTime(po.getSendTime());
        entity.setSentCount(po.getSentCount());
        entity.setArriveCount(po.getArriveCount());
        entity.setCreatorId(po.getCreatorId());
        entity.setCreatorName(po.getCreatorName());
        entity.setDeptId(po.getDeptId());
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

    public static FeCrmSmsTaskPO toPO(FeCrmSmsTask entity) {
        if (entity == null) {
            return null;
        }
        FeCrmSmsTaskPO po = new FeCrmSmsTaskPO();
        po.setId(entity.getId());
        po.setTaskNo(entity.getTaskNo());
        po.setTaskName(entity.getTaskName());
        po.setContent(entity.getContent());
        po.setTemplateId(entity.getTemplateId());
        po.setTargetType(entity.getTargetType());
        po.setTargetIds(entity.getTargetIds() == null ? "[]" : JSONUtil.toJsonStr(entity.getTargetIds()));
        po.setTargetCount(entity.getTargetCount());
        po.setStatus(entity.getStatus());
        po.setAuditUserId(entity.getAuditUserId());
        po.setAuditUserName(entity.getAuditUserName());
        po.setAuditTime(entity.getAuditTime());
        po.setAuditRemark(entity.getAuditRemark());
        po.setSendTime(entity.getSendTime());
        po.setSentCount(entity.getSentCount());
        po.setArriveCount(entity.getArriveCount());
        po.setCreatorId(entity.getCreatorId());
        po.setCreatorName(entity.getCreatorName());
        po.setDeptId(entity.getDeptId());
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
     * 解析失败按空列表处理并由调用方看到「没有目标名单」，而不是抛异常让列表页 500。
     */
    private static List<String> parseTargetIds(String json) {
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

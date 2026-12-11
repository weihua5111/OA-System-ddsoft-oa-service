package org.flowengine.indicator.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.indicator.application.support.IndAuditWriter;
import org.flowengine.indicator.application.support.IndCacheSupport;
import org.flowengine.indicator.domain.model.IndCaliber;
import org.flowengine.indicator.domain.model.IndCaliberPayload;
import org.flowengine.indicator.domain.model.IndCaliberVersion;
import org.flowengine.indicator.domain.model.IndIndicator;
import org.flowengine.indicator.domain.model.IndIndicatorDraft;
import org.flowengine.indicator.domain.model.IndIndicatorPatch;
import org.flowengine.indicator.domain.model.IndRelation;
import org.flowengine.indicator.domain.repository.IndCaliberRepository;
import org.flowengine.indicator.domain.repository.IndIndicatorRepository;
import org.flowengine.indicator.domain.repository.IndRelationRepository;
import org.flowengine.indicator.domain.repository.IndSeriesRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 指标域写应用服务（B4：新建/更新/删除/启停/提示语/目标/口径/关系，8 端点）。
 * 只注入 Repository 端口（规范 §5.4）；校验手写 if＋ServiceException（禁 @Valid）；
 * 事务只放应用层 public 写方法；每个写操作事务内审计留痕＋写后缓存失效（任务书 §7.1/§7.4）。
 *
 * <p>默认值与校验口径逐行移植演示层 demoWriters（buildIndicator/createIndicator/...），
 * 差异处按任务书收紧：编码重复 409（DB 部分唯一索引兜底）、删除引用 409、target&gt;0。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IndicatorWriteService {

    private final IndIndicatorRepository indicatorRepository;
    private final IndCaliberRepository caliberRepository;
    private final IndRelationRepository relationRepository;
    private final IndSeriesRepository seriesRepository;
    private final IndCacheSupport cacheSupport;
    private final IndAuditWriter auditWriter;

    /** 1. 新建指标（契约 indicatorCreate → {id}） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(IndIndicatorDraft draft) {
        if (draft == null) {
            throw new ServiceException("新建内容不能为空", 400);
        }
        if (StringUtils.isBlank(draft.getName())) {
            throw new ServiceException("指标名称不能为空", 400);
        }
        if (StringUtils.isBlank(draft.getCode())) {
            throw new ServiceException("指标编码不能为空", 400);
        }
        if (StringUtils.isBlank(draft.getUnit())) {
            throw new ServiceException("计量单位不能为空", 400);
        }
        if (StringUtils.isBlank(draft.getKind())) {
            throw new ServiceException("指标类型不能为空", 400);
        }
        if (draft.getTarget() != null && draft.getTarget() <= 0) {
            throw new ServiceException("目标值必须大于 0", 400);
        }
        if (indicatorRepository.existsByCode(draft.getCode(), null)) {
            throw new ServiceException("指标编码已存在：" + draft.getCode(), 409);
        }
        IndIndicator ind = new IndIndicator();
        ind.setId(IdWorker.getIdStr());
        ind.initForCreate(draft);
        try {
            indicatorRepository.insert(ind);
        } catch (DuplicateKeyException e) {
            // 应用层先查后插有并发窗口，DB 唯一索引兜底（任务书 §7.2）
            throw new ServiceException("指标编码已存在：" + draft.getCode(), 409);
        }
        // 新建口径从 v1.0 起并留初始版本记录，后续保存经 nextVersion 递增（任务书 §4.2「改口径需留版本记录」）
        for (IndCaliber c : ind.getCalibers()) {
            c.setVersion("v1.0");
        }
        caliberRepository.replaceAll(ind.getId(), ind.getCalibers());
        for (IndCaliber c : ind.getCalibers()) {
            IndCaliberVersion record = new IndCaliberVersion();
            record.setVersion("v1.0");
            record.setEffectiveFrom(c.getEffectiveFrom() != null ? c.getEffectiveFrom() : LocalDate.now().toString());
            record.setEffectiveTo(c.getEffectiveTo() != null ? c.getEffectiveTo() : "");
            record.setNote(c.getNote() != null ? c.getNote() : "");
            record.setOperator(operatorName());
            caliberRepository.appendVersion(ind.getId(), c.getName(), record);
        }
        auditWriter.write("新建指标", "indicator", ind.getId(), null, ind);
        cacheSupport.evictIndicatorCaches(ind.getId());
        return Map.of("id", ind.getId());
    }

    /** 2. 更新指标（契约 indicatorUpdate → {id}）：只应用补丁非 null 字段 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> update(String id, IndIndicatorPatch patch) {
        IndIndicator ind = mustIndicator(id);
        if (patch == null) {
            throw new ServiceException("更新内容不能为空", 400);
        }
        if (patch.getCode() != null && !patch.getCode().equals(ind.getCode())
            && indicatorRepository.existsByCode(patch.getCode(), id)) {
            throw new ServiceException("指标编码已存在：" + patch.getCode(), 409);
        }
        if (patch.getTarget() != null && patch.getTarget() <= 0) {
            throw new ServiceException("目标值必须大于 0", 400);
        }
        String before = auditWriter.snapshot(ind);
        ind.applyPatch(patch);
        try {
            indicatorRepository.update(ind);
        } catch (DuplicateKeyException e) {
            throw new ServiceException("指标编码已存在：" + patch.getCode(), 409);
        }
        // 口径整体覆盖是独立存储；relations 不在补丁里应用（有独立保存端点，避免双写入口）
        if (patch.getCalibers() != null) {
            caliberRepository.replaceAll(id, patch.getCalibers());
        }
        auditWriter.write("更新指标", "indicator", id, before, auditWriter.snapshot(ind));
        cacheSupport.evictIndicatorCaches(id);
        return Map.of("id", id);
    }

    /** 3. 删除指标（契约 indicatorDelete → {id}）：被规则/场景引用时 409（FR-DICT-05） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> delete(String id) {
        IndIndicator ind = mustIndicator(id);
        List<String> refs = indicatorRepository.findDeleteRefs(id);
        if (!refs.isEmpty()) {
            throw new ServiceException("该指标被【" + String.join("、", refs) + "】引用，不允许物理删除，请改用停用。", 409);
        }
        String before = auditWriter.snapshot(ind);
        indicatorRepository.softDelete(id);
        auditWriter.write("删除指标", "indicator", id, before, Map.of("deleted", true));
        cacheSupport.evictIndicatorCaches(id);
        return Map.of("id", id);
    }

    /** 4. 启停切换（契约 indicatorToggle → {status}） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleStatus(String id) {
        IndIndicator ind = mustIndicator(id);
        String before = auditWriter.snapshot(ind);
        String status = ind.toggleStatus();
        indicatorRepository.updateStatus(id, status);
        auditWriter.write("启停指标", "indicator", id, before, auditWriter.snapshot(ind));
        cacheSupport.evictIndicatorCaches(id);
        return Map.of("status", status);
    }

    /** 5. 保存手工提示语（契约 hintSave → {ok:true}） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveHint(String id, String text) {
        mustIndicator(id);
        if (text == null) {
            throw new ServiceException("提示语内容不能为空", 400);
        }
        indicatorRepository.saveHint(id, text, LoginHelper.getUserId());
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("text", text);
        auditWriter.write("保存提示语", "hint", id, null, after);
        return Map.of("ok", true);
    }

    /** 6. 保存目标与月度计划（契约 targetSave → {id}） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveTarget(String id, Double target, List<Double> plan) {
        IndIndicator ind = mustIndicator(id);
        if (target == null || target <= 0) {
            throw new ServiceException("目标值必须大于 0", 400);
        }
        if (plan != null && plan.size() != 12) {
            throw new ServiceException("月度计划必须恰好 12 项", 400);
        }
        String before = auditWriter.snapshot(ind);
        indicatorRepository.updateTarget(id, target);
        if (plan != null) {
            seriesRepository.savePlan(id, plan);
        }
        ind.setTarget(target);
        auditWriter.write("保存目标", "indicator", id, before, auditWriter.snapshot(ind));
        cacheSupport.evictIndicatorCaches(id);
        return Map.of("id", id);
    }

    /**
     * 7. 保存口径（契约 caliberSave → {id}，返回指标 id）。
     * 同名口径视为更新（合并非 null 字段）；新增口径强制 isDefault=false/enabled=true/ingested=false
     * （演示层 spread 顺序）。每次保存追加一条口径版本记录（只增不改，任务书 §4.2-15）。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveCaliber(String id, IndCaliberPayload payload) {
        mustIndicator(id);
        if (payload == null || StringUtils.isBlank(payload.getName())) {
            throw new ServiceException("口径名称不能为空", 400);
        }
        List<IndCaliber> list = new ArrayList<>(caliberRepository.findByIndicatorId(id));
        String before = auditWriter.snapshot(list);
        IndCaliber target = null;
        for (IndCaliber c : list) {
            if (payload.getName().equals(c.getName())) {
                target = c;
                break;
            }
        }
        if (target != null) {
            target.mergeFrom(payload);
        } else {
            target = new IndCaliber();
            target.initAsNew(payload);
            list.add(target);
        }
        // 版本号自增：v1.N → v1.(N+1)，无历史则 v1.0；同时回写口径当前态的 version
        String version = IndCaliberVersion.nextVersion(caliberRepository.findLatestVersion(id, payload.getName()));
        target.setVersion(version);
        caliberRepository.replaceAll(id, list);

        IndCaliberVersion record = new IndCaliberVersion();
        record.setVersion(version);
        record.setEffectiveFrom(target.getEffectiveFrom() != null ? target.getEffectiveFrom() : LocalDate.now().toString());
        record.setEffectiveTo(target.getEffectiveTo() != null ? target.getEffectiveTo() : "");
        record.setNote(target.getNote() != null ? target.getNote() : "");
        record.setOperator(operatorName());
        caliberRepository.appendVersion(id, payload.getName(), record);

        auditWriter.write("保存口径", "caliber", id + "/" + payload.getName(), before, auditWriter.snapshot(list));
        cacheSupport.evictIndicatorCaches(id);
        return Map.of("id", id);
    }

    /** 8. 保存/删除指标关系（契约 relationSave → {id}，返回指标 id） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveRelation(String id, IndRelation relation, Boolean remove) {
        mustIndicator(id);
        if (relation == null) {
            throw new ServiceException("关系内容不能为空", 400);
        }
        String before = auditWriter.snapshot(relationRepository.findByIndicatorId(id));
        String relationId;
        if (Boolean.TRUE.equals(remove)) {
            if (StringUtils.isBlank(relation.getId())) {
                throw new ServiceException("删除关系必须携带关系 id", 400);
            }
            relationRepository.removeById(id, relation.getId());
            relationId = relation.getId();
        } else {
            if (StringUtils.isBlank(relation.getId())) {
                relation.setId(IdWorker.getIdStr());
            }
            relationRepository.save(id, relation);
            relationId = relation.getId();
        }
        String after = auditWriter.snapshot(relationRepository.findByIndicatorId(id));
        auditWriter.write("保存关系", "relation", relationId, before, after);
        cacheSupport.evictIndicatorCaches(id);
        return Map.of("id", id);
    }

    /* ==================== 内部装配 ==================== */

    private IndIndicator mustIndicator(String id) {
        IndIndicator ind = indicatorRepository.findById(id);
        if (ind == null) {
            throw new ServiceException("指标不存在：" + (id != null ? id : ""), 404);
        }
        return ind;
    }

    /** 操作人显示名：昵称优先，兜底用户名 */
    private static String operatorName() {
        String nickName = LoginHelper.getNickName();
        return nickName != null && !nickName.isBlank() ? nickName : LoginHelper.getUsername();
    }
}
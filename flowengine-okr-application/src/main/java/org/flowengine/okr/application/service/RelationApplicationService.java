package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrRelation;
import org.flowengine.okr.domain.enums.RelationSourceTypeEnum;
import org.flowengine.okr.domain.enums.RelationTargetTypeEnum;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.FeOkrRelationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * OKR 通用关联应用服务：目标/关键结果 ↔ 任务、项目、日程、流程实例、合同、客户、其它目标/KR。
 *
 * <p>与老的任务关联（TaskLinkApplicationService，走 fe_okr_task_link）并存且互不改写：
 * 老表语义是「KR 的任务清单」，带 link_type、排序、进度上卷规则；本服务只是「一条关系记录」，
 * 不参与任何进度计算。把新语义塞进老表等于让两套规则共用一张表，改哪边都会崩另一边。
 *
 * <p>校验口径：读路径（列表）与写路径（新增、删除）都对源对象做可见性断言，
 * 存在性校验只是它的前置——只看存在性的话，「知道 id」就等于「能改别人的目标」。
 *
 * <p>成环拦截刻意只做到一层：只拦「直接互指」和「对齐树上的直接父子」两种一眼就是环的形态。
 * 更长的链（A→B→C→A）不拦 —— 判长环要对关联表做递归闭包查询，而这张表本来就是自由多对多、
 * 允许任意指向，为极低频的误操作引入一套递归 SQL 不值当；且列表按 source 只查直接邻居，
 * 真出现长环也不会导致无限展开。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RelationApplicationService {

    private final FeOkrRelationRepository relationRepository;
    private final FeOkrObjectiveRepository objectiveRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final OkrDataScopeResolver dataScopeResolver;

    /** 某源对象（目标 / 关键结果）已挂的全部关联（未删除的）。 */
    public List<FeOkrRelation> listBySource(String sourceType, Long sourceId) {
        String type = requireSourceType(sourceType);
        if (sourceId == null) {
            throw new ServiceException("关联对象 id 不能为空");
        }
        // 源不可见则其关联一律不外泄：关联行本身没有内容，但 id 集合会暴露「谁在跟谁合作」
        assertSourceReadable(type, sourceId);
        return relationRepository.selectBySource(type, sourceId);
    }

    /** 新增一条关联，返回主键 id。 */
    @Transactional(rollbackFor = Exception.class)
    public Long add(FeOkrRelation relation) {
        if (relation == null) {
            throw new ServiceException("关联信息不能为空");
        }
        String sourceType = requireSourceType(relation.getSourceType());
        String targetType = requireTargetType(relation.getTargetType());
        Long sourceId = relation.getSourceId();
        Long targetId = relation.getTargetId();
        if (sourceId == null || targetId == null) {
            throw new ServiceException("关联的源对象与目标对象 id 不能为空");
        }
        // 自关联：同类型同 id 就是「自己指向自己」，不拦的话详情页会出现目标挂自己的荒谬条目
        if (sourceType.equals(targetType) && sourceId.equals(targetId)) {
            throw new ServiceException("不能与自身建立关联");
        }

        // 源侧恒为 OKR 对象，必须存在；目标侧只有 objective / key_result 才落到 OKR 表校验，
        // 项目/日程/流程实例/合同/客户在 OKR 域没有读网关（跨域直查违反规范 §5.4），故只认类型不校验存在性
        Long sourceParentId = requireStructureParent(sourceType, sourceId);
        // 20261110-chenweihua：写路径同样要过可见性断言。原先只校验存在性，等于「知道 id 就能往
        // 别人私有目标上挂关联」——关联行本身没有内容，但挂上去这件事改的是别人的目标。
        // 放在存在性校验之后：不存在要说成「不存在」，不能因为顺带取不到权限就说成「无权」。
        assertSourceReadable(sourceType, sourceId);
        boolean okrTarget = isOkrTarget(targetType);
        Long targetParentId = okrTarget ? requireStructureParent(targetType, targetId) : null;

        if (relationRepository.existsByPair(sourceType, sourceId, targetType, targetId)) {
            throw new ServiceException("该关联已存在，请勿重复添加");
        }
        if (okrTarget) {
            assertNoCycle(sourceType, sourceId, sourceParentId, targetType, targetId, targetParentId);
        }

        FeOkrRelation entity = new FeOkrRelation()
                .setSourceType(sourceType)
                .setSourceId(sourceId)
                .setTargetType(targetType)
                .setTargetId(targetId)
                // del_flag 手工置 '0'：本模块 PO 没有 @TableField(fill=...)，公共填充只对 BaseEntity 生效，
                // 不写这一句就依赖库默认值，一旦换库/建表漏默认值就会写出 del_flag=null 的行（软删条件永远不命中）
                .setDelFlag("0")
                .setCreateBy(LoginHelper.getUserId())
                .setCreateTime(LocalDateTime.now());
        Long id = relationRepository.insert(entity);
        log.info("OKR 关联新增 id={} [{}#{} -> {}#{}] by user {}", id,
                sourceType, sourceId, targetType, targetId, entity.getCreateBy());
        return id;
    }

    /**
     * 批量新增，返回主键列表（前端一次勾选多条业务对象，省掉 N 次往返）。
     * <p>逐条复用 add 的全部校验，任一条非法整批失败回滚：关联的语义是「这一组一起挂上」，
     * 静默丢几条比整批失败更难排查（与 TaskLinkApplicationService#linkBatch 同一口径）。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<Long> addBatch(List<FeOkrRelation> relations) {
        if (relations == null || relations.isEmpty()) {
            throw new ServiceException("请至少选择一条关联");
        }
        List<Long> ids = new ArrayList<>(relations.size());
        for (FeOkrRelation relation : relations) {
            ids.add(add(relation));
        }
        return ids;
    }

    /** 按 id 软删一条关联。 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeOkrRelation existing = relationRepository.selectById(id);
        if (existing == null) {
            throw new ServiceException("关联不存在或已删除");
        }
        // 20261110-chenweihua：先确认源对象可读再删。只按关联 id 删除的话，任何人拿到一个 id
        // 就能摘掉别人私有目标上的关联，而删掉的关联在别人的列表里直接消失，事后无从察觉。
        assertSourceReadable(existing.getSourceType(), existing.getSourceId());
        relationRepository.deleteById(id);
        log.info("OKR 关联删除 id={} [{}#{} -> {}#{}] by user {}", id,
                existing.getSourceType(), existing.getSourceId(),
                existing.getTargetType(), existing.getTargetId(), LoginHelper.getUserId());
    }

    // ==================== 入参校验 ====================

    /**
     * 源类型白名单校验，并归一化成枚举里的小写 code。
     * <p>归一化不是可选：唯一索引建在字符串列上，前端传 "Objective" 与 "objective"
     * 会被索引视为两条不同记录，重复关联就拦不住了。
     */
    private String requireSourceType(String raw) {
        if (!RelationSourceTypeEnum.contains(raw)) {
            throw new ServiceException("关联源类型不支持：" + raw + "，仅支持 objective(目标) / key_result(关键结果)");
        }
        return RelationSourceTypeEnum.ofCode(raw).getCode();
    }

    /** 目标类型白名单校验 + 归一化，理由同 requireSourceType。 */
    private String requireTargetType(String raw) {
        if (!RelationTargetTypeEnum.contains(raw)) {
            throw new ServiceException("关联目标类型不支持：" + raw
                    + "，仅支持 task / project / schedule / flow_instance / contract / customer / objective / key_result");
        }
        return RelationTargetTypeEnum.ofCode(raw).getCode();
    }

    private boolean isOkrTarget(String targetType) {
        return RelationTargetTypeEnum.OBJECTIVE.getCode().equals(targetType)
                || RelationTargetTypeEnum.KEY_RESULT.getCode().equals(targetType);
    }

    /**
     * 校验 OKR 对象存在，并带回它在对齐树上的直接父 id（目标取 parentId，KR 取 objectiveId）。
     * <p>父 id 顺手带出而不是让成环判断再查一次：这里本来就必须 selectById 确认对象存在。
     */
    private Long requireStructureParent(String okrType, Long id) {
        if (RelationSourceTypeEnum.OBJECTIVE.getCode().equals(okrType)) {
            FeOkrObjective objective = objectiveRepository.selectById(id);
            if (objective == null) {
                throw new ServiceException("目标不存在或已删除：" + id);
            }
            // 顶层目标 parentId 为 0，归一成 null：0 不是合法主键，留着会让「父 id == 对方 id」少比一层
            Long parentId = objective.getParentId();
            return parentId == null || parentId == 0L ? null : parentId;
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(id);
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除：" + id);
        }
        return kr.getObjectiveId();
    }

    /**
     * 读路径的可见性断言，判定规则与各自主服务的 detail 同构（三处任一放宽就等于给关联开后门）：
     * 目标 = 公开墙 || 范围命中部门（无部门回退负责人）|| 范围命中负责人；
     * KR = 范围命中部门（无部门回退父目标部门）|| 范围命中负责人，公开墙目标下的 KR 全员可见。
     */
    private void assertSourceReadable(String okrType, Long id) {
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (RelationSourceTypeEnum.OBJECTIVE.getCode().equals(okrType)) {
            FeOkrObjective objective = objectiveRepository.selectById(id);
            if (objective == null) {
                throw new ServiceException("目标不存在或已删除：" + id);
            }
            Long effectiveDept = objective.getDeptId() != null ? objective.getDeptId() : objective.getOwnerId();
            if (!"1".equals(objective.getIsPublic())
                    && !scope.allowsDept(effectiveDept)
                    && !scope.allowsOwner(objective.getOwnerId())) {
                throw new ServiceException("无权访问该目标的关联：超出你的数据可见范围");
            }
            return;
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(id);
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除：" + id);
        }
        Long effectiveDept = kr.getDeptId();
        if (effectiveDept == null && kr.getObjectiveId() != null) {
            FeOkrObjective parent = objectiveRepository.selectById(kr.getObjectiveId());
            // 公开墙目标下的 KR 对全公司可见（与 TaskLinkApplicationService#isKeyResultReadable 同一口径）
            if (parent != null && "1".equals(parent.getIsPublic())) {
                return;
            }
            effectiveDept = parent == null ? null : parent.getDeptId();
        }
        if (!scope.allowsDept(effectiveDept) && !scope.allowsOwner(kr.getOwnerId())) {
            throw new ServiceException("无权访问该关键结果的关联：超出你的数据可见范围");
        }
    }

    /**
     * 成环拦截，两种形态：
     * ① 反向行已存在：A→B 之上再加 B→A，两条箭头互为指向，任一侧展开都会跳回来；
     * ② 对齐树直接父子：源与目标已是 parent_id / objective_id 表达的同一条边，反向再存一份就是把树变成环。
     * <p>非 OKR 目标（项目/合同等）不参与判断：它们不在树上，指过去不可能回到源。
     */
    private void assertNoCycle(String sourceType, Long sourceId, Long sourceParentId,
                               String targetType, Long targetId, Long targetParentId) {
        if (relationRepository.existsByPair(targetType, targetId, sourceType, sourceId)) {
            throw new ServiceException("两个对象之间已存在反向关联，再加会形成环");
        }
        if (Objects.equals(sourceParentId, targetId) || Objects.equals(targetParentId, sourceId)) {
            throw new ServiceException("两个对象已是 OKR 对齐树上的上下级关系，无需再建关联（会形成环）");
        }
    }
}

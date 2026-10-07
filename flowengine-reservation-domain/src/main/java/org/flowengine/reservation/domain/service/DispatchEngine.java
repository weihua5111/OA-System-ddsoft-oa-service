package org.flowengine.reservation.domain.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.reservation.domain.enums.DispatchStrategyEnum;
import org.flowengine.reservation.domain.valueobject.DispatchRuleProfile;
import org.flowengine.reservation.domain.valueobject.ResourceCandidate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 自动派单引擎（领域服务）。
 * 20261007-chenweihua：依据功能方案 §4.5 的规则链实现，把「这批候选里该派给谁」算清楚。
 *
 * <p><b>为什么不做成可插拔策略类</b>：方案里提到「各级规则为独立策略类（可插拔）」，
 * 但实际五种策略的差异只在于<b>排序键不同</b>，各写一个类会得到五个结构相同的类，
 * 唯一的区别是一行 Comparator。这里用一个枚举 + 一个排序表，新增策略只加一个 case，
 * 反而更不容易漏改（漏改一个策略类不会报错，只会派错人）。
 *
 * <p><b>不注入任何仓储</b>：候选集与在途量由应用层查好传入，
 * 引擎只做纯计算。这样规则链可以被单测穷举，而派单是「算错了也没人发现」的典型场景——
 * 单可能被派给不合适的人，但流程照样跑完，只有用户投诉才会暴露。
 */
@Slf4j
public class DispatchEngine {

    /**
     * 选出本次派单的受约人。
     *
     * @param rule       派单规则
     * @param candidates 候选受约人（应用层已补齐标签与在途量）
     * @param cursor     轮询游标当前值，仅 round_robin 策略使用，可为 null
     * @return 选中的候选；无人可派时返回空，由调用方进抢单池或转人工
     */
    public Optional<ResourceCandidate> pick(DispatchRuleProfile rule, List<ResourceCandidate> candidates,
                                            Long cursor) {
        if (rule == null || candidates == null || candidates.isEmpty()) {
            return Optional.empty();
        }
        List<ResourceCandidate> pool = filterByDailyLimit(rule, candidates);
        if (pool.isEmpty()) {
            log.info("派单规则 {} 下候选全部达到每日承接上限，转入兜底", rule.getStrategy());
            return Optional.empty();
        }
        DispatchStrategyEnum strategy = parseStrategy(rule.getStrategy());
        return switch (strategy) {
            case FIXED -> pickFixed(rule, pool);
            case SKILL_MATCH -> pickSkillMatch(rule, pool);
            case LEAST_LOAD -> pickLeastLoad(pool);
            case ROUND_ROBIN -> pickRoundRobin(pool, cursor);
            // 池化抢单不是「选一个人」，而是「不选人」：把单交给池子让受约人自己抢。
            // 返回空会让调用方走兜底分支，正是期望行为
            case POOL_CLAIM -> Optional.empty();
        };
    }

    /**
     * 计算轮询游标的下一个值。
     * 20261007-chenweihua：游标只在真正派单成功后才推进，且必须落库（条件更新），
     * 否则重启后所有人又从第一个人开始，长期压在同一人身上——而负载均衡正是要避免这件事。
     *
     * @param cursor 当前游标，可为 null
     * @return 下一个游标值
     */
    public long nextCursor(Long cursor) {
        return (cursor == null ? 0L : cursor) + 1;
    }

    /** 过滤掉当日承接已达上限的候选 */
    private List<ResourceCandidate> filterByDailyLimit(DispatchRuleProfile rule,
                                                       List<ResourceCandidate> candidates) {
        if (rule.getMaxDailyPerResource() <= 0) {
            return candidates;
        }
        List<ResourceCandidate> result = new ArrayList<>(candidates.size());
        for (ResourceCandidate candidate : candidates) {
            if (candidate.getInFlightCount() < rule.getMaxDailyPerResource()) {
                result.add(candidate);
            }
        }
        return result;
    }

    /** 指定人策略：直接找 fixed_resource_id，找不到就交兜底 */
    private Optional<ResourceCandidate> pickFixed(DispatchRuleProfile rule,
                                                  List<ResourceCandidate> pool) {
        if (rule.getFixedResourceId() == null) {
            log.warn("派单规则为 fixed 策略但未配置指定资源，转兜底");
            return Optional.empty();
        }
        for (ResourceCandidate candidate : pool) {
            if (rule.getFixedResourceId().equals(candidate.getResourceId())) {
                candidate.describe("指定资源");
                return Optional.of(candidate);
            }
        }
        log.warn("指定资源 {} 不在候选集中（可能已停用或正在排休），转兜底", rule.getFixedResourceId());
        return Optional.empty();
    }

    /**
     * 能力匹配：先按要求的标签过滤，再按「命中数多 → 在途少 → 评分高」排序。
     * 20261007-chenweihua：标签要求取「全部命中」而不是「命中任一」——
     * 派单是硬性资质（心内科医生才能接心内科的单），
     * 允许部分命中会把单派给没有资质的人，这在医疗与维修场景是不可接受的。
     */
    private Optional<ResourceCandidate> pickSkillMatch(DispatchRuleProfile rule,
                                                       List<ResourceCandidate> pool) {
        List<String> required = rule.getMatchTags();
        if (required == null || required.isEmpty()) {
            // 未配置标签要求时退化为「负载最低」，而不是随机选人
            return pickLeastLoad(pool);
        }
        List<ResourceCandidate> matched = new ArrayList<>();
        for (ResourceCandidate candidate : pool) {
            List<String> tags = candidate.getTags() == null ? List.of() : candidate.getTags();
            if (!tags.containsAll(required)) {
                continue;
            }
            candidate.countMatchedTags(required.size());
            matched.add(candidate);
        }
        if (matched.isEmpty()) {
            log.info("能力匹配无命中候选，转兜底");
            return Optional.empty();
        }
        matched.sort(Comparator.comparingInt(ResourceCandidate::getMatchedTagCount).reversed()
            .thenComparingInt(ResourceCandidate::getInFlightCount)
            .thenComparing(Comparator.comparingDouble(ResourceCandidate::getScore).reversed()));
        ResourceCandidate best = matched.get(0);
        best.describe("能力匹配（命中 " + required.size() + " 项）");
        return Optional.of(best);
    }

    /** 负载最低：在途少者优先，同负载比评分 */
    private Optional<ResourceCandidate> pickLeastLoad(List<ResourceCandidate> pool) {
        List<ResourceCandidate> sorted = new ArrayList<>(pool);
        sorted.sort(Comparator.comparingInt(ResourceCandidate::getInFlightCount)
            .thenComparing(Comparator.comparingDouble(ResourceCandidate::getScore).reversed()));
        ResourceCandidate best = sorted.get(0);
        best.describe("负载最低（在途 " + best.getInFlightCount() + " 单）");
        return Optional.of(best);
    }

    /** 轮询：按游标取模选人，保证长期看单量均摊 */
    private Optional<ResourceCandidate> pickRoundRobin(List<ResourceCandidate> pool, Long cursor) {
        List<ResourceCandidate> sorted = new ArrayList<>(pool);
        // 先按资源 ID 排序再取模：候选集来自数据库，顺序不保证稳定，
        // 不排序会让同一个游标在不同次请求里指向不同的人，轮询就退化成随机派单
        sorted.sort(Comparator.comparing(ResourceCandidate::getResourceId));
        int index = Math.floorMod(cursor == null ? 0L : cursor, sorted.size());
        ResourceCandidate best = sorted.get(index);
        best.describe("轮流派单（第 " + (index + 1) + " 位）");
        return Optional.of(best);
    }

    /** 策略码解析，未知值按最保守的「负载最低」处理 */
    private DispatchStrategyEnum parseStrategy(String code) {
        if (code == null || code.isBlank()) {
            return DispatchStrategyEnum.LEAST_LOAD;
        }
        for (DispatchStrategyEnum item : DispatchStrategyEnum.values()) {
            if (item.getCode().equals(code)) {
                return item;
            }
        }
        log.warn("未知派单策略 {}，按负载最低处理", code);
        return DispatchStrategyEnum.LEAST_LOAD;
    }
}

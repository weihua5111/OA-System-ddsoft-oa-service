package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.repository.FePartnerRepository;

import java.util.List;

/**
 * owner 档子资源（contact / qualification / follow / changelog / relation）
 *（contractRel 已随「合同主数据唯一权威归 admin」的收敛整体删除）
 * 的列表数据范围收敛工具。
 *
 * <p>：这些子资源表<b>没有 owner_id / dept_id 列</b>，归属落在父伙伴 fe_partner 上。
 * 列表收敛不能直接打子资源表的归属列，必须借父伙伴推导：先按 {@link PartnerDataScopeResolver}
 * 把 scope 解析成 owner_id / dept_id 过滤，再取出当前登录人可访问的伙伴 id 集合，
 * 子资源列表用 {@code partner_id IN (集合)} 收敛。口径与主档列表严格一致（mine / dept / all）。
 *
 * <p>单条操作（detail / create / update / remove）不走这里 —— 它们加载父伙伴后直接
 * {@link PartnerScopeGuard#assertScope}，与主档单条守卫同口径。
 *
 * <p>company 档（category / tag）<b>不</b>使用本工具：公司级基础字典跨部门共享，豁免 owner 收敛。
 */
public final class PartnerSubResourceScope {

    private PartnerSubResourceScope() {
    }

    /**
     * 解析当前登录人在指定 scope 下可访问的伙伴 id 集合。
     *
     * @param scope             前端传入的范围口径（mine / dept / all，空按 mine）
     * @param partnerRepository 主档仓储端口（取可访问伙伴 id）
     * @return {@code null} 表示「不收敛」（仅超管 scope=all）；
     *         空列表表示「无可访问伙伴」（调用方据此直接返回空页，避免拼出非法的 IN ()）；
     *         非空列表表示子资源列表须 {@code partner_id IN (集合)}。
     */
    public static List<Long> accessiblePartnerIds(String scope, FePartnerRepository partnerRepository) {
        // resolve 需要读写归属过滤条件，这里用单元素数组承接（子资源 Query 不暴露 owner_id/dept_id 入参）
        Long[] owner = new Long[1];
        Long[] dept = new Long[1];
        PartnerDataScopeResolver.resolve(scope,
                () -> owner[0], v -> owner[0] = v,
                () -> dept[0], v -> dept[0] = v);
        if (owner[0] == null && dept[0] == null) {
            // 超管 scope=all：resolve 不写任何归属条件 ⇒ 不收敛
            return null;
        }
        return partnerRepository.selectIdsForScope(owner[0], dept[0]);
    }
}
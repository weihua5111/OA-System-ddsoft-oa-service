package org.flowengine.okr.domain.enums;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 目标可见性档位（需求 8：新建目标时作者可以设定「谁能看」，事后还能改）。
 *
 * <p>：<b>它与 {@link OkrDataScopeEnum} 是两件不同的事，别混</b>。
 * <ul>
 *   <li>{@code OkrDataScopeEnum} 表达的是<b>我的管辖范围</b>——切换「我的 / 本团队 / 全公司」
 *       视角时，查询要按 sys_dept 树切多少刀，由登录身份决定，作者管不着；</li>
 *   <li>本枚举表达的是<b>作者主动共享到哪一层</b>，写在数据上，跟着目标走。</li>
 * </ul>
 * 两者在 {@code ObjectiveApplicationService#readableBy} 里合成一个判定，规则只有一条：
 * {@link #PRIVATE} 与 {@link #SPECIFIED} 是<b>收窄</b>（能盖掉部门/协作人的既有放行），
 * 其余四档是<b>叠加</b>（在既有放行之外再多放一些人和部门进来）。
 * 为什么这样分：见 {@link #isNarrowing()} 的注释。
 *
 * <p><b>为什么把 6 档做成枚举而不是「部门 id 列表 + 布尔位」</b>：
 * 界面是一张单选（见需求配图），语义是一维的「共享范围从窄到宽」，
 * 用多个布尔位表达一个单选必然出现「既是 private 又是 company」这种非法组合；
 * 而 {@link #SPECIFIED} 需要一份名单，名单不落在本列，
 * 复用 fe_okr_objective_collaborator（见 {@link #SPECIFIED} 注释）。
 */
public enum ObjectiveVisibilityEnum {

    /**
     * 仅自己可见：只有负责人（owner_id）与创建人（create_by）读得到。
     *
     * <p>收窄档。存在的意义是「草稿期/敏感目标先不公开」——没有这一档，
     * 任何人新建目标在保存的那一瞬间就对本部门及下级可见，只能靠「晚点再建」绕过。
     */
    PRIVATE("private", "仅自己可见", true),

    /**
     * 指定成员可见：负责人、创建人 + fe_okr_objective_collaborator 名单里的人。
     *
     * <p>：收窄档，<b>名单刻意复用协作人表，不新建可见性名单表</b>。
     * 理由：协作人的语义本来就是「只读参与、不承担 owner 责任」，与本档要的受众完全一致；
     * 再建一张 fe_okr_objective_visibility_member 会让同一份名单有两个真源，
     * 改一处忘一处时，界面上显示的人与实际能看的人对不上——这类 bug 用户只能靠互相转发截图发现。
     * 代价是本档下「加协作人」与「加可见成员」是同一个动作，界面上直接合并成一个选择器。
     */
    SPECIFIED("specified", "指定成员可见", true),

    /** 仅本部门可见：目标所属部门的人可见（叠加档，见类注释） */
    DEPT("dept", "仅本部门可见", false),

    /**
     * 本部门及下级可见：<b>默认档</b>，与既有 sys_dept 数据权限口径同形。
     *
     * <p>注意方向：本档说的是「目标所在部门 + 该部门的下级」能看，
     * 即<b>上级部门的目标对下级可见</b>，与数据权限的「我能看我的下级」正好互补。
     * 上级目标对下级可见是 OKR 的基本要求——下级要看得见自己对齐到哪条上级目标上，
     * 否则对齐树会呈现成一片点不进去的空白。
     */
    DEPT_SUB("dept_sub", "本部门及下级可见", false),

    /** 全公司可见：任何登录用户可读（但不进公开墙） */
    COMPANY("company", "全公司可见", false),

    /**
     * 全公司可见并上公开墙：与 {@link #COMPANY} 同一受众，差别只在是否出现在公开墙。
     *
     * <p>本档是 is_public 的<b>唯一入口</b>：服务层按档位反推 is_public
     * （本档→'1'，其余→'0'），不让「档位」与「is_public」两个真源并存，
     * 否则会出现档位是 company 却一直挂在墙上的数据。
     */
    PUBLIC_WALL("public_wall", "全公司可见并上公开墙", false);

    /**
     * 新建目标的默认档：与既有数据权限口径一致，加列不改变存量可见人群。
     * 建表列上的 DEFAULT 写的是 {@code DEPT_SUB.getCode()}，两处必须同步改。
     */
    public static final ObjectiveVisibilityEnum DEFAULT = DEPT_SUB;

    private final String code;
    private final String label;
    /** 是否为「收窄」档：收窄档可以盖掉部门/协作人的既有放行 */
    private final boolean narrowing;

    ObjectiveVisibilityEnum(String code, String label, boolean narrowing) {
        this.code = code;
        this.label = label;
        this.narrowing = narrowing;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 是否收窄档（能否盖掉既有放行）。
     *
     * <p>：<b>为什么只有 private / specified 允许收窄</b>——
     * 这两档表达的是「我不想让别人看」，是作者的明确意愿，盖掉部门放行是它的本意。
     * 而 dept / dept_sub / company / public_wall 表达的是「我愿意共享到这一层」，
     * 把它们当成上限会顺手关掉<b>管辖关系</b>：部门经理本来就能看下属部门的目标，
     * 若因为下属把目标设成「仅本部门」就看不见，等于让被管理者用一条设置屏蔽掉管理者，
     * 这在任何带层级的组织系统里都是不成立的。
     * 因此这四档只做叠加，部门维度的既有放行一律保留。
     */
    public boolean isNarrowing() {
        return narrowing;
    }

    /** 是否公开墙档（is_public 由它反推） */
    public boolean isPublicWall() {
        return this == PUBLIC_WALL;
    }

    /**
     * 按码值解析。
     *
     * <p><b>null 与未知码都返回 null</b>，含义是「本条数据没有可见性声明」。
     * 这里刻意不 {@code return DEPT_SUB} 兜底（{@link OkrDataScopeEnum#ofCode} 那种写法不适用）：
     * 回落到默认档等于「用一条猜测改写作者意愿」，万一将来加了一档、
     * 老库里存着没见过的码，就会把所有这类目标统一放大到本部门及下级；
     * 返回 null 则由调用方回落到<b>既有数据权限口径</b>——什么都不放大、什么都不收窄，
     * 最坏情况是「这条新档还没生效」，而不是「悄悄多放了一批人」。
     */
    public static ObjectiveVisibilityEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (ObjectiveVisibilityEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    /**
     * 写入侧档位校验：未知码直接拒绝。
     * 写入侧必须严（拼错的码落库后会变成「未声明」，悄悄按既有口径放行，
     * 作者以为设成了「仅自己」）；读取侧必须宽（ofCode 返回 null 按未声明处理）。
     */
    public static ObjectiveVisibilityEnum requireValid(String code) {
        ObjectiveVisibilityEnum parsed = ofCode(code);
        if (parsed == null) {
            throw new ServiceException("可见性档位不合法：" + code);
        }
        return parsed;
    }
}

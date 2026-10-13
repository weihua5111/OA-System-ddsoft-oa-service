package org.flowengine.form.domain.model.formdata;

/**
 * 20261013-chenweihua: 表单字段生命周期
 *
 * <p>设计原则（方案 §6.3）：物理列<b>永不 DROP</b>，组件删除只改元数据状态。
 * 这样做的目的是历史数据不丢 —— 组件删了但列还在，重新拖入同名组件即可复活。</p>
 *
 * <p><b>为什么不 DROP 列</b>：DROP 看似干净，实则是不可逆的数据销毁。
 * 设计器里「误删一个组件」是高频操作，若删组件即删列，用户只能去翻备份。
 * 而保留一列废弃数据的成本极低（PG 不扫描不统计的列不占空间），
 * 两害相权，保留列是明显更划算的一边。</p>
 *
 * @author chenweihua
 */
public enum FieldLifecycle {

    /**
     * 生效中：组件在设计器里存在，正常读写
     */
    ACTIVE,

    /**
     * 组件已从设计器删除，但物理列保留、数据保留。重新拖入同名字段可复活
     */
    RETIRED,

    /**
     * 人工停用：不参与前端展示与必填校验，数据仍保留
     */
    DISABLED;

    /**
     * 从数据库字符串解析，非法值一律降级为 {@link #ACTIVE}（不得抛异常导致整个建表失败）
     *
     * <p><b>为什么必须降级而不是抛 IllegalArgumentException</b>：
     * lifecycle 是「观测设施」，它坏了不该让建表/保存流程失败。
     * 若这里抛异常，异步建表线程会被打断，用户看到「保存失败」
     * 而表单其实已保存成功 —— 比不给这个字段更糟。
     * 降级为 ACTIVE 的风险方向是安全的：最坏情况是一个已退役字段被当成生效字段展示，
     * 而它的物理列和数据都还在，不会丢任何东西。</p>
     *
     * <p>大小写不敏感 + 去空格：DB 里是 varchar(16)，历史数据与人工填值
     * 带空格/小写是很常见的（DB 里的枚举字段不该假设写入方一定守规矩）。</p>
     *
     * @param code 数据库中的 lifecycle 值，可为 null / 空 / 非法
     * @return 对应枚举；无法识别时返回 {@link #ACTIVE}
     */
    public static FieldLifecycle fromCode(String code) {
        if (code == null || code.isBlank()) {
            return ACTIVE;
        }
        String trimmed = code.trim();
        for (FieldLifecycle v : values()) {
            if (v.name().equalsIgnoreCase(trimmed)) {
                return v;
            }
        }
        return ACTIVE;
    }
}

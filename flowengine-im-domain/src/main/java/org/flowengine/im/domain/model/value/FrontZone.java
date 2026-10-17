package org.flowengine.im.domain.model.value;

import java.util.List;
import java.util.Objects;

/**
 * IM 应用面板的前端分区值对象
 * <p>
 * DDD constraints:
 * - Value object is immutable
 * - Use record implementation
 * - Static factory methods provide centralized construction
 *
 * <p><b>20261017-chenweihua-新增</b>：本值对象存在的原因是分区口径此前无处落脚。
 * {@code ImAppController.getImAppList} 建好 top/rightTop/rightCenter/rightBottom 四个空分组后
 * 从不填充，而唯一能决定"某个应用属于哪个分区"的数据 {@code im_top_left_corner.corner_position}
 * 取值是 TOP_LEFT/TOP_RIGHT/BOTTOM_LEFT/BOTTOM_RIGHT —— 两套词表既不同名也不同数量
 * （前端 4 个 vs 后端 4 个但无对应关系），任何映射都是猜测。
 * <p>
 * 现在的做法是<b>数据驱动</b>：{@code im_top_left_corner.front_zone} 直接存本值对象的 code，
 * 由配置方按前端契约填写，代码不做任何 corner_position → 分区的推断。
 * {@code corner_position} 保留原有语义（角标在屏幕上的几何位置），两者互不覆盖。
 *
 * <p><b>前端契约位置</b>：{@code oa-web/src/store/modules/systemDesign.ts} 的 setImAppList，
 * 该函数硬编码了下列 4 个 key 并按 top → rightTop → rightCenter → rightBottom 顺序消费。
 * 前端若新增分区，需同步本类与 {@code ck_im_top_left_corner_front_zone} 约束。
 *
 * @author 陈伟华
 */
public record FrontZone(
    String code,
    String description
) {
    /** 顶部区域 */
    public static final FrontZone TOP = new FrontZone("top", "顶部");
    /** 右侧面板顶部 */
    public static final FrontZone RIGHT_TOP = new FrontZone("rightTop", "右侧顶部");
    /** 右侧面板中部 */
    public static final FrontZone RIGHT_CENTER = new FrontZone("rightCenter", "右侧中部");
    /** 右侧面板底部 */
    public static final FrontZone RIGHT_BOTTOM = new FrontZone("rightBottom", "右侧底部");

    /**
     * 前端契约中的完整分区列表，顺序即前端渲染顺序。
     * <p>
     * 分区集合只在这里定义一次：Controller 遍历它建空分组，迁移脚本的 CHECK 约束与之保持一致。
     */
    public static List<FrontZone> values() {
        return List.of(TOP, RIGHT_TOP, RIGHT_CENTER, RIGHT_BOTTOM);
    }

    /**
     * 解析分区代码；空值与未知值一律回落到 {@link #TOP}。
     * <p>
     * <b>为什么未知值不报错而是回落</b>：分区字段可被历史数据、手工 SQL 或前端灰度写入
     * 词表外的值。让一个展示型接口因单行脏数据整体失败（前端整个面板白屏）代价过大，
     * 归入默认分区至少保证配置可见、可被用户自己改回。
     * <p>
     * <b>为什么默认是 {@code top} 而不是丢弃</b>：表名 im_top_left_corner 与领域默认位置
     * （{@link CornerPosition#TOP_LEFT}）都指向顶部，未指定分区的配置显式落在 top 语义最一致。
     * <p>
     * 词表本身由数据库 CHECK 约束 {@code ck_im_top_left_corner_front_zone} 兜底，
     * 此处的 default 分支只服务于约束上线前写入的历史数据。
     */
    public static FrontZone fromCode(String code) {
        if (code == null) {
            return TOP;
        }
        return switch (code) {
            case "top" -> TOP;
            case "rightTop" -> RIGHT_TOP;
            case "rightCenter" -> RIGHT_CENTER;
            case "rightBottom" -> RIGHT_BOTTOM;
            default -> TOP;
        };
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FrontZone that = (FrontZone) o;
        return Objects.equals(code, that.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}

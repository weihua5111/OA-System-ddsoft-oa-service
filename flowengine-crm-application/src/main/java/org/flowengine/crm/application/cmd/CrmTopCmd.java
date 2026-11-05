package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 置顶 / 取消置顶入参（BP-14）。
 *
 * <p>20261105-chenweihua：一次可以置顶多条 —— 原型底栏「更多操作 → 置顶记录」
 * 的 Axure 注释写明「至少需选择1条数据」，所以入参是 id 集合而不是单个 id；
 * 行内动作传单元素集合即可，同一个端点两种场景都用得上。</p>
 *
 * <p>置顶是全局标记（与 is_key 重点客户同性质），
 * 不是「个人置顶」—— 口径写在迁移 V20261105_01__crm_top_flag.sql 的注释里。</p>
 */
@Data
public class CrmTopCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 待置顶的记录主键集合 */
    private List<Long> ids;

    /** true 置顶 / false 取消置顶 */
    private Boolean top;
}

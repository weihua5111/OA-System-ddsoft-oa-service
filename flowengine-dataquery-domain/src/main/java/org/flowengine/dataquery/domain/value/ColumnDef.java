package org.flowengine.dataquery.domain.value;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 列定义：列在表格中的下标 + 表头文本 + 列字母。
 *
 * <p>：内部一律用 idx 定位列，name 只用于展示。
 * 原因是 Excel 表头允许重名（两列都叫「姓名」），按名称存取会串列；
 * idx 是 0 起的物理列序号，与表格结构一致，重名也不冲突。
 * letter 供前端下拉展示「姓名(A)」，让人能分清重名列。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ColumnDef implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 列下标（0 起） */
    private int idx;

    /** 表头文本（已 trim） */
    private String name;

    /** 列字母：A/B/.../Z/AA/AB */
    private String letter;

    public static ColumnDef of(int idx, String name) {
        return new ColumnDef(idx, name, columnLetter(idx));
    }

    /** 0→A、25→Z、26→AA（Excel 列名规则） */
    public static String columnLetter(int idx) {
        if (idx < 0) {
            return "?";
        }
        StringBuilder sb = new StringBuilder();
        int current = idx;
        while (current >= 0) {
            sb.append((char) ('A' + current % 26));
            current = current / 26 - 1;
        }
        return sb.reverse().toString();
    }

    /**
     * 两套列是否「同序」：只比列下标顺序，列名不参与（表头允许重名，名称不是身份）。
     * 任一方为 null 或长度不同即视为不同。
     */
    public static boolean sameOrder(List<ColumnDef> left, List<ColumnDef> right) {
        if (left == null || right == null || left.size() != right.size()) {
            return false;
        }
        for (int i = 0; i < left.size(); i++) {
            if (left.get(i).getIdx() != right.get(i).getIdx()) {
                return false;
            }
        }
        return true;
    }
}

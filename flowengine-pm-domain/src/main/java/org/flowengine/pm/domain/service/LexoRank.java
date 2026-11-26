package org.flowengine.pm.domain.service;

/**
 * 字典序排序值（20261127-chenweihua）
 * <p>
 * 拖拽排序只改单条 rank，不重排全表。字符集 a-z；between(a,b) 生成严格介于两者之间的字符串，
 * a/b 可为 null（表示首/尾）。相邻无空间时追加字符扩展。
 */
public class LexoRank {

    private static final char MIN = 'a';
    private static final char MAX = 'z';

    public static String between(String a, String b) {
        if (a != null && b != null && a.compareTo(b) >= 0) {
            throw new IllegalArgumentException("rank 顺序错误：" + a + " >= " + b);
        }
        String left = a == null ? "" : a;
        String right = b == null ? "" : b;
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (true) {
            char lc = i < left.length() ? left.charAt(i) : MIN;
            char rc = i < right.length() ? right.charAt(i) : (char) (MAX + 1);
            if (rc - lc > 1) {
                out.append((char) ((lc + rc) / 2));
                return checked(out.toString(), a, b);
            }
            out.append(lc);
            if (rc - lc == 1 && i + 1 >= right.length()) {
                // right 在此结束：前缀 lc 已小于 rc，后续只需大于 left 的剩余部分
                char lnext = i + 1 < left.length() ? left.charAt(i + 1) : MIN;
                if (lnext < MAX) {
                    out.append((char) ((lnext + MAX + 1) / 2));
                    return checked(out.toString(), a, b);
                }
                // lnext==MAX 无中值空间：进位扩展，下一轮 lc=MIN rc=MAX+1 必有空间
                out.append(MAX);
                i += 2;
                continue;
            }
            i++;
        }
    }

    private static String checked(String result, String a, String b) {
        if ((a != null && result.compareTo(a) <= 0) || (b != null && result.compareTo(b) >= 0)) {
            throw new IllegalArgumentException("相邻 rank 无中值空间：" + a + " / " + b);
        }
        return result;
    }

    /** 初始 rank：按序号均匀散布 */
    public static String initial(int index) {
        return String.valueOf((char) ('a' + index % 26)) + String.valueOf((char) ('a' + (index / 26) % 26)) + "n";
    }
}
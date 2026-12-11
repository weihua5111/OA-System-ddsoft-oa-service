package org.flowengine.partner.domain.common;

/**
 * 名称相似度（契约收敛口径：归一化编辑距离）。
 *
 * <p>无状态纯算法，原为伙伴主档应用服务的私有静态方法（查重 duplicateCheck 用），
 * 搬进 domain 供查重及后续档案合并等场景复用；算法与边界行为与搬迁前逐字一致。
 */
public final class NameSimilarity {

    private NameSimilarity() {
    }

    /** 名称相似度 = 1 − levenshtein/maxLen（归一化编辑距离，契约收敛口径）；两串均空视为全同 */
    public static double similarity(String a, String b) {
        int maxLen = Math.max(a.length(), b.length());
        if (maxLen == 0) {
            return 1.0;
        }
        return 1.0 - (double) levenshtein(a, b) / maxLen;
    }

    /** 标准编辑距离 DP（名称长度有限，全矩阵即可） */
    public static int levenshtein(String a, String b) {
        int[][] dp = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= b.length(); j++) {
            dp[0][j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                dp[i][j] = Math.min(Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost);
            }
        }
        return dp[a.length()][b.length()];
    }
}
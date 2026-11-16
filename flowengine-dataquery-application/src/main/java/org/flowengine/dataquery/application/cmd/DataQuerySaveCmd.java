package org.flowengine.dataquery.application.cmd;

import java.io.Serializable;
import java.util.List;

/**
 * 新增 / 编辑配置的提交体（multipart 的 config 部分，JSON）。
 *
 * <p>20261116-chenweihua：
 * <ul>
 *   <<li>resultColumns / queryColumns 只传**列下标**，名称与列字母由后端按已解析的
 *       列回填 —— 不信任客户端传来的列名。</li>
 *   <li>deadline 用字符串而非 LocalDateTime：前端日期选择器的输出格式与全局
 *       Jackson 配置不保证一致，字符串在这里显式解析，失败就给明确提示，
 *       不会变成「绑定失败 400 但看不出哪一步错」。</li>
 *   <li>version 用于乐观锁：编辑时必带，避免两人同时改配置互相覆盖。</li>
 * </ul>
 */
public record DataQuerySaveCmd(String id,
                               String sysName,
                               String logoUrl,
                               String promptText,
                               Integer headerRow,
                               Integer startRow,
                               List<Integer> resultColumns,
                               List<Integer> queryColumns,
                               Integer queryLimit,
                               String deadline,
                               Boolean anonymous,
                               Integer version) implements Serializable {
}

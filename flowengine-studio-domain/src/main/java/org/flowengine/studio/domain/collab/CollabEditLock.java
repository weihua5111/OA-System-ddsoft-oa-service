package org.flowengine.studio.domain.collab;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 页面级编辑独占：同一页同一时刻只允许一个会话写。
 *
 * <p>意图：多人实时协同不是本产品的重点能力，带来的却是最大的复杂度与最差的表现 ——
 * 两个人同时改一页时，后写的会静默覆盖先写的（没有 CRDT/OT，只有序号+服务端权威），
 * 用户丢了改动却完全没有提示。改为「一次只让一个人改，另一个人只读并去刷新」，
 * 用确定性换掉不确定性。
 *
 * <p>粒度选页而非项目：一个连接是项目级的（一个 WS 收全部消息），但用户会逐页浏览。
 * 按页锁定后，A 在第一页编辑不会妨碍 B 看第二页，只有真正撞上同一页才降级。
 *
 * <p>释放时机只有断连：不做租约超时。超时释放会出现「A 以为自己还在编辑，其实锁已被
 * 别人拿走」的窗口，那时 A 的写操作会被静默丢弃 —— 正是这次要消灭的问题。
 * 断连由容器保证一定发生（即使异常断线），所以锁不会泄漏。
 *
 * <p>本类只做「谁持有」的判定，不碰消息、不碰数据库：消息帧的拦截在接口层，
 * 持久化在应用层。20261006-chenweihua
 */
@Slf4j
@Component
public class CollabEditLock {

    /**
     * projectId → (pageId → 持有者会话 id)。
     *
     * <p>用会话 id 而不是 userId：同一用户开两个标签页也算两个人。
     *
     * <p>做成两级 Map 而不是把 projectId 与 pageId 拼成一个字符串键：拼接要么依赖分隔符
     * （用空格会与页 id 里出现的字符打架，用 NUL 又会让整个源文件含控制字符 ——
     * git 会把它当二进制文件，diff 与 review 全废），要么得再拆回来才能拿到 pageId。
     * 两级 Map 让「释放后要通知哪些页」直接就是一组键，不需要字符串手术。20261006-chenweihua
     */
    private final Map<String, Map<String, String>> pageOwners = new ConcurrentHashMap<>();

    /** 取（并按需创建）某项目的页锁表。 */
    private Map<String, String> ownersOf(String projectId) {
        return pageOwners.computeIfAbsent(projectId, key -> new ConcurrentHashMap<>());
    }

    /**
     * 判定本会话当前是否可写某页。
     *
     * <p>不占位——占用由 {@link #acquire} 单独完成。读写分离是为了让「只想知道能不能写」
     * 的调用（如只读用户的每一条帧）不会顺带把锁抢过来。
     *
     * <p>返回记录而不是 boolean：清理陈旧锁是一次「对房间可见的状态变更」，接口层要据此
     * 广播解除帧，否则那些已经转只读的会话永远等不到解除通知（断开时的释放走
     * {@link #releaseAll} 的返回值，同一个道理）。20261006-chenweihua
     *
     * @param isOwnerAlive 判定持有者会话是否仍然在线，由接口层传入（它才知道 socket 状态）
     */
    public Verdict canWrite(String projectId, String pageId, String sessionId, java.util.function.Predicate<String> isOwnerAlive) {
        String owner = ownerOf(projectId, pageId);
        if (owner == null || owner.equals(sessionId)) {
            return Verdict.ALLOWED;
        }
        // 持有者已离线但没走到 releaseAll（如进程崩溃前的连接残留）：清掉陈旧条目并放行，
        // 否则这一页会被永久锁死。除锁不放行 —— 宁可让人多等一次，也不能出现两个写入方。
        if (!isOwnerAlive.test(owner)) {
            if (ownersOf(projectId).remove(pageId, owner)) {
                return new Verdict(true, List.of(pageId));
            }
        }
        return Verdict.DENIED;
    }

    /**
     * canWrite 的判定结果。
     *
     * <p>工厂方法用 ALLOWED / DENIED 两个常量而不是 writable() / blocked()：
     * record 会自动生成同名访问器，静态方法与它同名将使其不可用。20261006-chenweihua
     *
     * @param writable 本会话能否写这一页
     * @param releasedPages 判定过程中被清掉的陈旧锁所属页；接口层要向房间广播解除帧，
     *                     否则已转只读的会话收不到任何解除信号，会一直卡在只读。20261006-chenweihua
     */
    public record Verdict(boolean writable, List<String> releasedPages) {

        /** 可写，且没有释放任何陈旧锁 */
        public static final Verdict ALLOWED = new Verdict(true, List.of());

        /** 不可写：持有者仍在线 */
        public static final Verdict DENIED = new Verdict(false, List.of());
    }

    /**
     * 取得某页编辑权。调用方须先通过 {@link #canWrite} 判定。
     *
     * @return true 表示取到（原先无人占用，或本来就是自己）
     */
    public boolean acquire(String projectId, String pageId, String sessionId) {
        if (pageId == null || pageId.isEmpty()) {
            // 没有页号的帧（如 flush）不参与独占判定，交给角色权限管
            return true;
        }
        // putIfAbsent 是原子的：并发两个会话同时抢，只有一个人拿到 null 并成为持有者
        String owner = ownersOf(projectId).putIfAbsent(pageId, sessionId);
        return owner == null || owner.equals(sessionId);
    }

    /**
     * 强制取得某页编辑权（抢占）：不管这一页现在归谁，直接换主。
     *
     * <p>与 {@link #acquire} 的区别就是这一句语义：acquire 是「先到先得、后到吃闭门羹」，
     * 抢占是「后来者把前任顶下去」。前者用 putIfAbsent 保证并发下只有一人成功，
     * 后者必须用 put —— ConcurrentHashMap 的 put 本身是原子的，并发两个抢占同时落地时，
     * 写入顺序就是胜负顺序，而败者的 sessionId 会作为胜者的 {@code previous} 返回，
     * 于是接口层仍能把「你已被顶掉」通知到败者，通知链不会因为并发而断掉。
     *
     * <p>返回被顶掉的会话而不是 boolean：接口层要据此做两件只有它知道的事 ——
     * 向那一个会话定向下发只读帧，以及撤销它在本页的提权记录。漏掉通知，
     * 被顶的人会继续以为自己还在编辑，写进来的 op 全部被拒，症状是「改了没反应」。
     *
     * <p>本类仍不做任何权限判定：谁能抢（口径是「房间成员皆可」）由接口层把关。
     *
     * @return 被顶掉的原持有者会话 id；原本无人占用、或持有者本来就是自己时返回 null
     */
    public String forceAcquire(String projectId, String pageId, String sessionId) {
        if (pageId == null || pageId.isEmpty()) {
            // 与 acquire 同口径：没有页号的帧不参与独占，也不能当键（空串键会留下永久占位）
            return null;
        }
        String previous = ownersOf(projectId).put(pageId, sessionId);
        // 本来就是自己：没有「被顶掉的人」要通知
        return previous == null || previous.equals(sessionId) ? null : previous;
    }

    /**
     * 当前持有者。无人占用时返回 null。
     *
     * <p>放行判定一律走 {@link #canWrite}，不要拿本方法的返回值直接判 —— 两次调用之间
     * 持有者可能已易主，单看 owner 是否等于自己会漏掉「自己刚好不再持有」的情况。
     */
    public String ownerOf(String projectId, String pageId) {
        if (pageId == null || pageId.isEmpty()) {
            return null;
        }
        Map<String, String> owners = pageOwners.get(projectId);
        return owners == null ? null : owners.get(pageId);
    }

    /**
     * 释放某会话占用的全部页。会话断开时调用。
     *
     * <p>用 remove(key, value) 而不是 remove(key)：同一页的持有者可能已经易主，
     * 按 key 删会把新持有者的锁误删掉，那会让两个人同时以为自己是持有者。
     *
     * <p>返回真正释放掉的页 id：接口层要拿它广播解除帧。不返回的话调用方无从知道该通知谁，
     * 而漏通知的直接后果是那些会话永久卡在只读 —— 它们只能等自己写入被受理才会解除。
     * 20261006-chenweihua
     */
    public List<String> releaseAll(String projectId, String sessionId) {
        Map<String, String> owners = pageOwners.get(projectId);
        if (owners == null || owners.isEmpty()) {
            return List.of();
        }
        List<String> released = new ArrayList<>();
        // 只有 remove 返回 true 才算真的释放了；并发下可能已被别人清掉，
        // 那种情况不能再广播解除 —— 那时这一页已经有新的持有者了
        for (Map.Entry<String, String> entry : owners.entrySet()) {
            if (entry.getValue().equals(sessionId) && owners.remove(entry.getKey(), entry.getValue())) {
                released.add(entry.getKey());
            }
        }
        return released;
    }

    /**
     * 房间彻底空了时清掉该项目的全部锁，防止长期运行累积无用条目。
     *
     * <p>此时房间已无成员，没人需要被通知，所以不需要返回页 id。20261006-chenweihua
     */
    public void releaseProject(String projectId) {
        pageOwners.remove(projectId);
    }
}
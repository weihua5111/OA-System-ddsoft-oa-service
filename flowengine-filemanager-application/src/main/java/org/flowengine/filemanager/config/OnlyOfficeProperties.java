package org.flowengine.filemanager.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 20260405-OnlyOffice 配置类
 * 用于配置 OnlyOffice Document Server 连接信息
 *
 * <p><b>20261017-修复启动失败</b>：本类原先同时标注了 {@code @Component}，
 * 而 {@link OnlyOfficeConfig} 上又有 {@code @EnableConfigurationProperties(OnlyOfficeProperties.class)}，
 * 导致同一个类型被注册成<b>两个</b> Bean，应用启动直接失败：
 * <pre>
 * Parameter 0 of constructor in org.flowengine.filemanager.config.OnlyOfficeConfig
 * required a single bean, but 2 were found:
 *   - onlyOfficeProperties: defined in file [.../OnlyOfficeProperties.class]
 *   - flowengine.onlyoffice-org.flowengine.filemanager.config.OnlyOfficeProperties: defined in unknown location
 * </pre>
 * 两个 Bean 名的来源正好对应两条注册路径：组件扫描用「首字母小写的类名」，
 * 而 {@code @EnableConfigurationProperties} 用「配置前缀 + "-" + 类全名」，
 * 所以报错里第二个名字是 {@code flowengine.onlyoffice-} 开头。
 *
 * <p><b>修法</b>：去掉 {@code @Component}，只保留 {@code @ConfigurationProperties}，
 * 由 {@link OnlyOfficeConfig} 的 {@code @EnableConfigurationProperties} 统一注册。
 * 这是 Spring Boot 对配置类的标准写法——<b>{@code @ConfigurationProperties} 类
 * 绝不能同时加 {@code @Component}</b>，否则一旦有人再加 {@code @EnableConfigurationProperties}
 * 就会翻车。同类问题在本仓还有几处，已一并排查（见 {@code OnlyOfficeConfig} 注释）。
 */
@Data
@ConfigurationProperties(prefix = "flowengine.onlyoffice")
public class OnlyOfficeProperties {

    /**
     * 是否启用 OnlyOffice
     */
    private boolean enabled = true;

    /**
     * OnlyOffice Document Server API 地址
     * 示例: http://192.168.1.100:8080
     */
    private String apiUrl;

    /**
     * JWT 密钥，用于 OnlyOffice 安全认证
     */
    private String jwtSecret;

    /**
     * 20261018-chenweihua-新增：入站回调是否强制校验 JWT。
     *
     * <p>与 {@link #jwtSecret} 分开控制，是因为两件事的成立条件不同：
     * <ul>
     *   <li><b>出站签名</b>：后端连 DS 时签发 {@code config.token}，只要本端有密钥就能做，
     *       不依赖 DS 配置。</li>
     *   <li><b>入站校验</b>：DS 回调时是否回传 token，取决于 <b>DS 侧自己的 token 开关</b>。
     *       DS 没开的话回调体里根本没有 token 字段，后端无从校验。</li>
     * </ul>
     *
     * <p>因此这里默认 {@code false}：此时回调不做签名校验，集成照常工作。
     * 风险是回调可被已登录用户伪造（{@code status=2} + 任意 {@code url} →
     * 服务端回源下载落盘，即 SSRF → 任意文件写）。该回调路径不在安全白名单内，
     * 匿名用户打不到，登录用户可以。
     *
     * <p>要把这一条关掉，需要 Document Server 与本服务用同一个密钥并在 DS 侧打开 token，
     * 再把本项置为 {@code true}。只改一端会导致验签失败或全部回调被拒。
     */
    private boolean requireCallbackToken = false;

    /**
     * OnlyOffice 版本: community(社区版) / enterprise(企业版)
     */
    private String edition = "community";

    /**
     * 回调地址，回调地址
     * 示例: http://192.168.1.100:8080/fe/file/office/callback
     */
    private String callbackUrl;

    /**
     * 文件下载地址基础URL
     */
    private String fileDownloadUrl;

    /**
     * 20261025-chenweihua：协同模式。
     *
     * <p>取值 {@code strict} / {@code fast}，直接对应 DS 的 {@code editorConfig.coEditing.mode}：</p>
     * <ul>
     *   <li>{@code fast}（<b>本项目默认</b>）：快速协同。多人可同时进入同一段落编辑，
     *       光标互相可见，DS 内部用 CRDT 合并改动 —— 这是 <b>DS 官方默认行为</b>。</li>
     *   <li>{@code strict}：严谨模式。同一文档只允许一个人真正编辑，第二个人进来是只读。
     *       适合"一人一份"的独占场景，但需要额外配服务端编辑锁兜底。</li>
     * </ul>
     *
     * <p><b>20261025 变更说明</b>：本项原默认 {@code strict}（独占编辑），
     * 现按需求改为 {@code fast} —— 即「用官方默认的协同编辑就好」。</p>
     */
    private String coEditingMode = "fast";

    /**
     * 20261025-chenweihua：是否允许用户在编辑器内自行切换协同模式。
     *
     * <p>{@code false} 时用户在「文件 → 高级设置 → 协作」里看不到切换入口。</p>
     *
     * <p><b>20261025 变更说明</b>：原默认 {@code false}（锁死独占语义），
     * 现改为 {@code true} —— 跟官方默认一致，让用户自己决定要不要切。</p>
     */
    private boolean coEditingChange = true;

    /**
     * 20261025-chenweihua：是否强制以「审阅（修订）」模式打开可编辑文档。
     *
     * <p>对应 DS 的 {@code editorConfig.customization.review.trackChanges = true}。</p>
     *
     * <p><b>为什么默认开</b>：OA 里编辑的是公文，改动需要留痕、可追溯。
     * 审阅模式下所有改动都记录为修订而不是直接改写正文，事后能看清"谁改了什么"。</p>
     *
     * <p><b>写法说明</b>：DS 10.0 已移除废弃的 {@code customization.trackChanges}，
     * 只能用 {@code customization.review.trackChanges}（见 DS 10.0 CHANGELOG）。</p>
     */
    private boolean forceReviewMode = true;

    /**
     * 20261025-chenweihua：是否隐藏编辑器里的「审阅模式」切换按钮。
     *
     * <p>对应 DS 的 {@code editorConfig.customization.review.hideReviewDisplay = true}。</p>
     *
     * <p><b>为什么默认开</b>：只设 {@code trackChanges=true} 的话，审阅模式只是"默认打开"，
     * 用户随手一点就能关掉 —— 那就不叫强制了。隐藏切换入口后，审阅模式就是固定的。</p>
     */
    private boolean hideReviewModeSwitch = true;

    /**
     * 20261025-chenweihua：是否允许用户接受/拒绝（删除）他人的审阅修订。
     *
     * <p>对应 DS 的 {@code document.permissions.review}：</p>
     * <ul>
     *   <li>{@code false}（本项目默认）：用户能改、能产生修订，但<b>不能接受/拒绝修订</b>
     *       —— 也就是"修订不可删除"，改动只能由走审批流程的人处置。</li>
     *   <li>{@code true}：用户可以接受/拒绝任何人的修订。</li>
     * </ul>
     *
     * <p>官方口径（DS 审阅文档）：{@code permissions.edit=true} 且
     * {@code permissions.review=false} 时，用户可以编辑文档、产生跟踪的更改，
     * 但不能接受或拒绝这些更改。</p>
     */
    private boolean allowAcceptReviewChanges = false;

    /**
     * 20261025-chenweihua：审阅的显示方式。
     *
     * <p>对应 DS 的 {@code editorConfig.customization.review.reviewDisplay}：
     * {@code markup} = 显示修订标记（编辑时用），{@code original} = 显示原文。</p>
     */
    private String reviewDisplay = "markup";

    /**
     * 20261025-chenweihua：回源下载签名的有效期（秒）。
     *
     * <p>取值依据：DS 拉文档发生在用户打开编辑器的那一刻，签名过期后重新打开会重新签发；
     * 但也不能太短——DS 内部排队转换文档时可能已经超过这个时长，
     * 会出现「文档打不开」的偶发故障。默认 5 分钟是「够用又不留长尾凭据」的折中。</p>
     */
    private long downloadSignExpireSeconds = 300;

    /**
     * 20261025-chenweihua：DS 健康检查路径。
     *
     * <p>DS 8.x 的 {@code /healthcheck} 返回纯文本 {@code true}（就绪）或 {@code false}（未就绪），
     * HTTP 状态码两种情况都是 200 —— 所以判活不能只看状态码，必须看响应体。</p>
     */
    private String healthCheckPath = "/healthcheck";

    /**
     * 20261025-chenweihua：健康检查超时（毫秒）。
     *
     * <p>DS 不可达时不能让前端一直等：前端拿到状态才知道要不要回退到原来的预览通道。</p>
     *
     * <p>20261025-chenweihua-调大到 5 秒：原先 2 秒太紧。
     * DS 的 {@code /healthcheck} 不是静态页 —— 它会真去查 postgres / redis / 转换器，
     * 文档正在转换（用户刚打开过一个 Office 文件）时这一步会明显变慢，
     * 2 秒一过就被判成「超时 → 引擎不可用」→ 整个系统静默回落到旧预览链。
     * 实测本机 DS 在空闲时探活只要 20~200ms，只有转换期间会顶到秒级，
     * 所以 5 秒既能覆盖忙时，也不会让「DS 真挂了」的场景多等太久。</p>
     */
    private int healthCheckTimeoutMs = 5000;

    /**
     * 20261025-chenweihua：连续多少次探活失败才把引擎判为不可用。
     *
     * <p><b>为什么需要它</b>：探活是一次网络往返，DS 忙时的偶发超时是常态。
     * 只要有一次超时就全局翻脸，表现为「用户点文件有时进 OnlyOffice、有时进旧预览」，
     * 而且完全看不出原因 —— 这类间歇性故障最难排查。</p>
     *
     * <p>改成「连续失败 N 次才判死」之后：单次抖动沿用上一次结论（用户照常用 OnlyOffice），
     * 真挂了则最多多挨 N-1 次探测才回落；恢复时一次成功就立刻切回。</p>
     */
    private int healthCheckFailureThreshold = 2;

    /**
     * 20261110-chenweihua：探活交叉验证用的 SDK 脚本路径（置空 = 关闭交叉验证）。
     *
     * <p><b>为什么需要它</b>：{@code /healthcheck} 会真去查 postgres / redis / 转换器，
     * 它超时并不等于 Document Server 挂了。本机实测：数据库连接池被耗尽的那三分钟里
     * {@code /healthcheck} 连续 18 轮超时，日志据此判定「DS 真故障，建议重启容器」，
     * 而 nginx 与 docservice 一直活着、编辑器完全打得开 —— 误报不仅吵，方向还是错的
     * （会把人引去重启一个没坏的容器），同时用户被静默踢回旧预览链。</p>
     *
     * <p><b>为什么偏偏选这个路径</b>：它就是浏览器打开编辑器时<b>必须加载</b>的那份脚本
     * （前端 {@code office-sdk.ts#getOnlyOfficeSdkUrl} 拼的是同一个地址）。
     * 它能返回 2xx，等价于「用户此刻点文件，SDK 下载得下来」，
     * 比任何间接指标都贴近「引擎可用」这个真实目标；
     * 容器真挂了（或端口没映射、网关 502）时它同样失败，判死不受影响。</p>
     *
     * <p>只在「网络层失败」（超时、拒绝连接、IO 异常）时用它做交叉验证 ——
     * DS 自己答了 {@code healthcheck=false} 或非 200 时不做：那是 DS 明确说「我没就绪」，
     * 网关活着恰恰证明 docservice 未就绪，必须照 DS 的答复判不可用。</p>
     */
    private String sdkCheckPath = "/web-apps/apps/api/documents/api.js";

    /**
     * 20261025-chenweihua：可用性探测结果的缓存时长（秒）。
     *
     * <p>照抄 kkFileView 的做法：可用时缓存久一点，不可用时短一点，
     * 避免 DS 挂了以后每次打开文件都去打一次探活（探活超时本身就要 2 秒）。</p>
     */
    private int statusCacheSeconds = 30;

    /**
     * 20261025-chenweihua：后台探活间隔（秒）。
     *
     * <p><b>为什么需要后台主动探活</b>：只靠「用户打开文件时顺便探一次」的话，
     * DS 在服务启动时不可用、之后才被拉起来的场景下，
     * 用户要么一直命中「不可用」的旧结论，要么等很久才看到它恢复。</p>
     *
     * <p>有了这个间隔，后端自己按节奏探活，<b>一旦状态发生变化就记日志并通知前端</b>，
     * 于是「DS 修好了」这件事不需要用户去猜。</p>
     *
     * <p>取 10 秒是权衡：再短纯属浪费（探活本身是一次网络往返），
     * 再长则用户会明显感到「修好了但还没生效」。</p>
     */
    private int monitorIntervalSeconds = 10;

    /**
     * 20261025-chenweihua-提速开关：是否在编辑器里启用聊天。
     *
     * <p><b>为什么默认关</b>：本项目是<b>独占编辑</b>（同一时刻只有一个人能改），
     * 多人聊天没有意义；而聊天模块会让 DS 额外加载插件包、拉起聊天面板的初始化请求，
     * 直接吃掉打开文档的前几秒。</p>
     *
     * <p>需要多人共编讨论时置 true 即可，不用改代码。</p>
     */
    private boolean customizationChat = false;

    /**
     * 20261025-chenweihua-提速开关：是否在编辑器里启用评论。
     *
     * <p><b>为什么默认关</b>：评论是 DS 里最重的一个插件（要加载独立插件包、
     * 初始化批注面板、还要拉一份空评论列表）。而独占编辑场景下，
     * 批注既没人写也没人看，白白拖慢打开速度。</p>
     */
    private boolean customizationComments = false;

    /**
     * 20261025-chenweihua-提速开关：是否显示「最近文件」。
     *
     * <p><b>为什么默认关</b>：打开「最近文件」会让编辑器额外向 DS 发一次列表请求，
     * 并渲染一块与当前文档无关的区域。OA 里文件都从文件库进，没有「最近文件」的使用场景。</p>
     */
    private boolean customizationRecent = false;

    /**
     * 20261025-chenweihua-提速开关：是否显示「反馈」入口。
     *
     * <p>反馈按钮会让编辑器多挂一套表单资源，内网系统用不上。</p>
     */
    private boolean customizationFeedback = false;

    /**
     * 20261025-chenweihua：是否强制保存。
     *
     * <p><b>为什么默认必须为 true</b>：强制保存是「用户点保存 / DS 自动保存时，
     * 把文档内容推给后端回调」的开关。它关掉的话，编辑的内容永远回不到 OA 的文件上 ——
     * 表现是「编辑器里能改，关掉就没了」。这是正确性开关，不是体验开关。</p>
     */
    private boolean customizationForcesave = true;

    /**
     * 20261025-chenweihua-提速开关：是否开启编辑器的自动保存。
     *
     * <p><b>为什么默认保持 true</b>：自动保存是「用户改完直接关页面会不会丢」的保障。
     * 关掉它能减少回源频率，但会改变用户预期，属于需要显式选择的行为，
     * 所以做成配置项、默认沿用 DS 的原行为。</p>
     *
     * <p>要提速且接受「必须点保存才落盘」时，置 false。</p>
     */
    private boolean customizationAutosave = true;

    /**
     * 支持编辑的文件扩展名
     *
     * <p>20261025-chenweihua-补全：原先只有 {@code docx|xlsx|pptx|doc|xls|ppt|rtf|txt|csv} 9 种，
     * 大量 DS 明明支持编辑的格式被漏在外面 —— 宏文档（docm/xlsm/pptm）、
     * 各类模板（dot/xlt/pps）、OpenDocument 家族（odt/ods/odp）、电子表格格式（fods）等等，
     * 这些文件到了前端会「不认识」→ 不走 OnlyOffice → 落回旧的预览链，
     * 表现就是「同样是 Office 文件，有的能协同编辑，有的只能看」。</p>
     *
     * <p>现按 DS 官方支持的可编辑格式给全（不含 pdf/djvu/xps/oxps 那几个只读格式）。
     * 仍然是配置项，要增减改 {@code flowengine.onlyoffice.edited-docs} 即可。</p>
     */
    private String editedDocs = "docx|doc|docm|docxf|dot|dotm|dotx|rtf|txt|csv|"
            + "xlsx|xls|xlsm|xlsb|xlt|xltm|xltx|"
            + "pptx|ppt|pptm|pps|ppsx|"
            + "odt|ott|fodt|ods|ots|fods|odp|otp|fodp|"
            + "epub|html|htm|mht|fb2|xml|oform|"
            + "vsd|vsdx|wv|wps|wpt|"
            + "sxw|stw|str|sxc|sxi";

    /**
     * 支持查看的文件扩展名
     *
     * <p>20261025-chenweihua：保持 pdf 等只读格式在这里。
     * 它们不在 {@link #editedDocs} 里，所以只会以只读方式打开 ——
     * 对 pdf 来说这正是想要的（能看不能改）。</p>
     */
    private String viewedDocs = "pdf|djvu|xps|oxps";

    /**
     * 支持转换的文件扩展名
     */
    private String convertDocs = "doc|docm|dot|dotm|dotx|epub|xls|xlsm|xlsx|xlt|xltm|xltx|csv|ods|fods|fodp|fods|fodt|odp|ods|odt|ppt|pptm|pptx|vsd|vsdx|wv";

    /**
     * 文件最大上传大小(字节)
     * 默认 50MB
     */
    private long maxFileSize = 50 * 1024 * 1024;

    /**
     * JWT 存储有效期(秒)
     * 默认 1小时
     */
    private long tokenExpireSeconds = 3600;

    /**
     * 编辑锁有效期(秒)
     * 默认 10分钟
     */
    private long editLockExpireSeconds = 600;

    // ==================== 预览服务配置 ====================

    /**
     * 预览服务是否启用
     */
    private boolean previewEnabled = true;

    /**
     * 预览模式: conversion(转换) / embed(嵌入) / pdf(PDF预览)
     */
    private String previewMode = "conversion";

    /**
     * 转换API超时时间(毫秒)
     * 默认 60秒
     */
    private long conversionTimeoutMs = 60000;

    /**
     * PDF预览缓存目录
     */
    private String pdfCachePath = "/tmp/office-preview/pdf";

    /**
     * PDF预览缓存有效期(秒)
     * 默认 24小时
     */
    private long pdfCacheExpireSeconds = 86400;

    /**
     * 缩略图宽度
     * 默认 200px
     */
    private int thumbnailWidth = 200;

    /**
     * 缩略图高度
     * 默认 280px
     */
    private int thumbnailHeight = 280;

    /**
     * 是否启用PDF水印
     */
    private boolean pdfWatermarkEnabled = false;

    /**
     * PDF水印文字
     */
    private String pdfWatermarkText = "CONFIDENTIAL";

    /**
     * 转换队列最大长度
     * 默认 100
     */
    private int conversionQueueMaxSize = 100;

    /**
     * 异步转换线程池大小
     * 默认 4
     */
    private int conversionThreadPoolSize = 4;

    /**
     * 支持转换的输出格式
     */
    private String supportedOutputFormats = "pdf|html|png|jpg";

    /**
     * 获取编辑文件扩展名列表
     */
    public String[] getEditedDocsArray() {
        return editedDocs.split("\\|");
    }

    /**
     * 获取查看文件扩展名列表
     */
    public String[] getViewedDocsArray() {
        return viewedDocs.split("\\|");
    }

    /**
     * 获取转换文件扩展名列表
     */
    public String[] getConvertDocsArray() {
        return convertDocs.split("\\|");
    }

    /**
     * 判断扩展名是否支持编辑
     *
     * <p>20261025-chenweihua-修复：原先用 {@code editedDocs.contains(ext)} 做判断，
     * 那是<b>子串匹配</b>，不是精确匹配。后果是：
     * {@code "p"} 会被判成可编辑（因为清单里有 "ppt"）、
     * {@code "doc"} 之外的 {@code "oc"} 之类也说不准。
     * 扩展名来自文件名或数据库，脏数据一进来就会得到「本该只读的文件被判成可编辑」的结果 ——
     * 而判成可编辑意味着 DS 会以编辑模式打开它。</p>
     *
     * <p>改为按 {@code |} 拆分后精确匹配。</p>
     */
    public boolean isEditable(String extension) {
        if (extension == null) return false;
        String ext = extension.startsWith(".") ? extension.substring(1) : extension;
        return matchesExactly(editedDocs, ext);
    }

    /**
     * 判断扩展名是否支持查看
     *
     * <p>20261025-chenweihua-修复：同样由子串匹配改为精确匹配（理由见 {@link #isEditable}）。</p>
     */
    public boolean isViewable(String extension) {
        if (extension == null) return false;
        String ext = extension.startsWith(".") ? extension.substring(1) : extension;
        return matchesExactly(viewedDocs, ext) || matchesExactly(editedDocs, ext);
    }

    /**
     * 20261025-chenweihua：按 {@code |} 分隔的清单做精确匹配。
     *
     * <p>清单是配置项，可能写成 {@code "docx|xlsx"}，也可能有空格（{@code "docx | xlsx"}），
     * 所以比较前统一去空格并转小写。</p>
     */
    private boolean matchesExactly(String pipeSeparated, String ext) {
        if (pipeSeparated == null || pipeSeparated.isBlank()) return false;
        String target = ext.trim().toLowerCase();
        if (target.isEmpty()) return false;
        for (String item : pipeSeparated.split("\\|")) {
            String candidate = item.trim().toLowerCase();
            if (candidate.startsWith(".")) {
                candidate = candidate.substring(1);
            }
            if (candidate.equals(target)) {
                return true;
            }
        }
        return false;
    }

    // Lombok @Data 手动生成的 getter/setter
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    
    public String getApiUrl() { return apiUrl; }
    public void setApiUrl(String apiUrl) { this.apiUrl = apiUrl; }
    
    public String getJwtSecret() { return jwtSecret; }
    public void setJwtSecret(String jwtSecret) { this.jwtSecret = jwtSecret; }
    
    public String getEdition() { return edition; }
    public void setEdition(String edition) { this.edition = edition; }
    
    public String getCallbackUrl() { return callbackUrl; }
    public void setCallbackUrl(String callbackUrl) { this.callbackUrl = callbackUrl; }
    
    public String getFileDownloadUrl() { return fileDownloadUrl; }
    public void setFileDownloadUrl(String fileDownloadUrl) { this.fileDownloadUrl = fileDownloadUrl; }
    
    public String getEditedDocs() { return editedDocs; }
    public void setEditedDocs(String editedDocs) { this.editedDocs = editedDocs; }
    
    public String getViewedDocs() { return viewedDocs; }
    public void setViewedDocs(String viewedDocs) { this.viewedDocs = viewedDocs; }
    
    public String getConvertDocs() { return convertDocs; }
    public void setConvertDocs(String convertDocs) { this.convertDocs = convertDocs; }
    
    public long getMaxFileSize() { return maxFileSize; }
    public void setMaxFileSize(long maxFileSize) { this.maxFileSize = maxFileSize; }
    
    public long getTokenExpireSeconds() { return tokenExpireSeconds; }
    public void setTokenExpireSeconds(long tokenExpireSeconds) { this.tokenExpireSeconds = tokenExpireSeconds; }
    
    public long getEditLockExpireSeconds() { return editLockExpireSeconds; }
    public void setEditLockExpireSeconds(long editLockExpireSeconds) { this.editLockExpireSeconds = editLockExpireSeconds; }
    
    public boolean isPreviewEnabled() { return previewEnabled; }
    public void setPreviewEnabled(boolean previewEnabled) { this.previewEnabled = previewEnabled; }
    
    public String getPreviewMode() { return previewMode; }
    public void setPreviewMode(String previewMode) { this.previewMode = previewMode; }
    
    public long getConversionTimeoutMs() { return conversionTimeoutMs; }
    public void setConversionTimeoutMs(long conversionTimeoutMs) { this.conversionTimeoutMs = conversionTimeoutMs; }
    
    public String getPdfCachePath() { return pdfCachePath; }
    public void setPdfCachePath(String pdfCachePath) { this.pdfCachePath = pdfCachePath; }
    
    public long getPdfCacheExpireSeconds() { return pdfCacheExpireSeconds; }
    public void setPdfCacheExpireSeconds(long pdfCacheExpireSeconds) { this.pdfCacheExpireSeconds = pdfCacheExpireSeconds; }
    
    public int getThumbnailWidth() { return thumbnailWidth; }
    public void setThumbnailWidth(int thumbnailWidth) { this.thumbnailWidth = thumbnailWidth; }
    
    public int getThumbnailHeight() { return thumbnailHeight; }
    public void setThumbnailHeight(int thumbnailHeight) { this.thumbnailHeight = thumbnailHeight; }
    
    public boolean isPdfWatermarkEnabled() { return pdfWatermarkEnabled; }
    public void setPdfWatermarkEnabled(boolean pdfWatermarkEnabled) { this.pdfWatermarkEnabled = pdfWatermarkEnabled; }
    
    public String getPdfWatermarkText() { return pdfWatermarkText; }
    public void setPdfWatermarkText(String pdfWatermarkText) { this.pdfWatermarkText = pdfWatermarkText; }
    
    public int getConversionQueueMaxSize() { return conversionQueueMaxSize; }
    public void setConversionQueueMaxSize(int conversionQueueMaxSize) { this.conversionQueueMaxSize = conversionQueueMaxSize; }
    
    public int getConversionThreadPoolSize() { return conversionThreadPoolSize; }
    public void setConversionThreadPoolSize(int conversionThreadPoolSize) { this.conversionThreadPoolSize = conversionThreadPoolSize; }
    
    public String getSupportedOutputFormats() { return supportedOutputFormats; }
    public void setSupportedOutputFormats(String supportedOutputFormats) { this.supportedOutputFormats = supportedOutputFormats; }
}
